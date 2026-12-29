package no.entur.logging.cloud.rr.grpc.filter;

import no.entur.logging.cloud.rr.grpc.mapper.ConverterGrpcPayloadJsonMapper;
import no.entur.logging.cloud.rr.grpc.mapper.GrpcPayloadJsonConverter;
import no.entur.logging.cloud.rr.grpc.mapper.GrpcPayloadJsonMapper;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Log filters, payload converters and body filter definitions per service and per method, for the server and client logging filters builders.
 * <br><br>
 * These are resolved independently, the most specific first: method, service, then default. The filtering in the resolved
 * definition is then performed by the payload converter if it supports it, otherwise by the body filter of the log filter.
 */

class GrpcServiceMethodLogFilters {

    private static class Values<T> {

        private final Map<String, T> services = new HashMap<>();
        private final Map<String, Map<String, T>> methods = new HashMap<>();
        private T defaultValue;

        void put(String serviceName, Set<String> methodNames, T value) {
            if (methodNames == null || methodNames.isEmpty()) {
                services.put(serviceName, value);
            } else {
                Map<String, T> map = methods.computeIfAbsent(serviceName, k -> new HashMap<>());
                for (String methodName : methodNames) {
                    map.put(methodName, value);
                }
            }
        }

        T get(String serviceName, String methodName) {
            if (methodName != null) {
                Map<String, T> map = methods.get(serviceName);
                if (map != null) {
                    T value = map.get(methodName);
                    if (value != null) {
                        return value;
                    }
                }
            }
            if (serviceName != null) {
                T value = services.get(serviceName);
                if (value != null) {
                    return value;
                }
            }
            return defaultValue;
        }

        void addNames(Map<String, Set<String>> names) {
            for (String serviceName : services.keySet()) {
                names.computeIfAbsent(serviceName, k -> new HashSet<>());
            }
            for (Map.Entry<String, Map<String, T>> entry : methods.entrySet()) {
                names.computeIfAbsent(entry.getKey(), k -> new HashSet<>()).addAll(entry.getValue().keySet());
            }
        }
    }

    private final Values<GrpcLogFilter> logFilters = new Values<>();
    private final Values<GrpcBodyFilterDefinition> requestBodyFilters = new Values<>();
    private final Values<GrpcBodyFilterDefinition> responseBodyFilters = new Values<>();
    private final Values<GrpcPayloadJsonConverter> payloadConverters = new Values<>();

    private record MapperKey(GrpcPayloadJsonConverter converter, GrpcBodyFilterDefinition definition) {
    }

    // share mappers between services and methods
    private final Map<MapperKey, GrpcPayloadJsonMapper> mappers = new HashMap<>();

    void setDefaultLogFilter(GrpcLogFilter filter) {
        logFilters.defaultValue = filter;
    }

    GrpcLogFilter getDefaultLogFilter() {
        return logFilters.defaultValue;
    }

    void setDefaultRequestBodyFilter(GrpcBodyFilterDefinition filter) {
        requestBodyFilters.defaultValue = filter;
    }

    void setDefaultResponseBodyFilter(GrpcBodyFilterDefinition filter) {
        responseBodyFilters.defaultValue = filter;
    }

    void setDefaultPayloadConverter(GrpcPayloadJsonConverter converter) {
        payloadConverters.defaultValue = converter;
    }

    /**
     * @param serviceName service name
     * @param methodNames method names, or empty for the whole service
     * @param converter   payload converter
     */

    void putPayloadConverter(String serviceName, Set<String> methodNames, GrpcPayloadJsonConverter converter) {
        payloadConverters.put(serviceName, methodNames, converter);
    }

    void putLogFilter(String serviceName, Set<String> methodNames, GrpcLogFilter filter) {
        logFilters.put(serviceName, methodNames, filter);
    }

    /**
     * @param serviceName service name
     * @param methodNames method names, or empty for the whole service
     * @param filter      request body filter
     */

    void putRequestBodyFilter(String serviceName, Set<String> methodNames, GrpcBodyFilterDefinition filter) {
        requestBodyFilters.put(serviceName, methodNames, filter);
    }

    /**
     * @param serviceName service name
     * @param methodNames method names, or empty for the whole service
     * @param filter      response body filter
     */

    void putResponseBodyFilter(String serviceName, Set<String> methodNames, GrpcBodyFilterDefinition filter) {
        responseBodyFilters.put(serviceName, methodNames, filter);
    }

    /**
     * @param serviceName service name, or null for the default
     * @param methodName  method name, or null for the service
     * @return the log filter, with the configured payload converter and body filter definitions
     * @throws IllegalStateException if filtering is defined for logged bodies, but not performed by the payload converter or body filter
     */

    GrpcLogFilter resolve(String serviceName, String methodName) {
        GrpcLogFilter logFilter = logFilters.get(serviceName, methodName);
        GrpcPayloadJsonConverter converter = payloadConverters.get(serviceName, methodName);

        // bodies which are not logged do not have to be filtered
        GrpcBodyFilterDefinition requestDefinition = logFilter.isRequest() ? requestBodyFilters.get(serviceName, methodName) : null;
        GrpcBodyFilterDefinition responseDefinition = logFilter.isResponse() ? responseBodyFilters.get(serviceName, methodName) : null;

        if (converter == null && !isFiltering(requestDefinition) && !isFiltering(responseDefinition)) {
            return logFilter;
        }

        Body request = resolveBody(converter, logFilter.getRequestBodyFilter(), requestDefinition, "request", serviceName, methodName);
        Body response = resolveBody(converter, logFilter.getResponseBodyFilter(), responseDefinition, "response", serviceName, methodName);

        return logFilter
                .withPayloadJsonMappers(request.mapper(), response.mapper())
                .withBodyFilters(request.filter(), response.filter());
    }

    /**
     * How to map and filter a body.
     *
     * @param mapper mapper, or null for the mapper of the logging interceptor
     * @param filter body filter, applied by the mapper
     */

    private record Body(GrpcPayloadJsonMapper mapper, GrpcBodyFilter filter) {
    }

    private Body resolveBody(GrpcPayloadJsonConverter converter, GrpcBodyFilter bodyFilter, GrpcBodyFilterDefinition definition, String type, String serviceName, String methodName) {
        if (!isFiltering(definition)) {
            return new Body(createMapper(converter, GrpcBodyFilterDefinition.NONE), bodyFilter);
        }
        Set<GrpcBodyFilterCapability> capabilities = definition.getCapabilities();
        if (converter != null && capabilities.stream().allMatch(converter::supports)) {
            return new Body(createMapper(converter, definition), bodyFilter);
        }
        if (capabilities.stream().allMatch(bodyFilter::supports)) {
            return new Body(createMapper(converter, GrpcBodyFilterDefinition.NONE), Objects.requireNonNull(bodyFilter.withDefinition(definition)));
        }

        String target;
        if (serviceName == null) {
            target = "default logging";
        } else if (methodName == null) {
            target = "service " + serviceName;
        } else {
            target = "method " + serviceName + "/" + methodName;
        }
        String performers = "body filter " + bodyFilter.getClass().getName();
        if (converter != null) {
            performers = "payload converter " + converter.getClass().getName() + " or " + performers;
        }
        throw new IllegalStateException("Cannot filter " + type + " bodies for " + target + ": " + capabilities + " not supported by " + performers);
    }

    private static boolean isFiltering(GrpcBodyFilterDefinition definition) {
        return definition != null && !definition.isNone();
    }

    private GrpcPayloadJsonMapper createMapper(GrpcPayloadJsonConverter converter, GrpcBodyFilterDefinition definition) {
        if (converter == null) {
            return null;
        }
        return mappers.computeIfAbsent(new MapperKey(converter, definition), key ->
                new ConverterGrpcPayloadJsonMapper(definition.isNone() ? converter : Objects.requireNonNull(converter.withDefinition(definition))));
    }

    /**
     * @return the configured service names, with their configured method names
     */

    Map<String, Set<String>> getNames() {
        Map<String, Set<String>> names = new HashMap<>();
        logFilters.addNames(names);
        requestBodyFilters.addNames(names);
        responseBodyFilters.addNames(names);
        payloadConverters.addNames(names);
        return names;
    }
}
