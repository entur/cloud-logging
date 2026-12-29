package no.entur.logging.cloud.rr.grpc.filter;

import no.entur.logging.cloud.rr.grpc.mapper.GrpcPayloadJsonConverter;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Log filters, payload converters, body filters and body filter definitions per service and per method, for the server and client logging filters builders.
 * <br><br>
 * These are resolved independently, the most specific first: method, service, then default. The filtering in the resolved
 * definition is then performed by the payload converter if it supports it, otherwise by the body filter.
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
    private final Values<GrpcBodyFilterDefinition> requestDefinitions = new Values<>();
    private final Values<GrpcBodyFilterDefinition> responseDefinitions = new Values<>();
    private final Values<GrpcBodyFilter> requestBodyFilters = new Values<>();
    private final Values<GrpcBodyFilter> responseBodyFilters = new Values<>();
    private final Values<GrpcPayloadJsonConverter> payloadConverters = new Values<>();

    private record ConverterKey(GrpcPayloadJsonConverter converter, GrpcBodyFilterDefinition definition) {
    }

    // share converters between services and methods
    private final Map<ConverterKey, GrpcPayloadJsonConverter> converters = new HashMap<>();

    void setDefaultLogFilter(GrpcLogFilter filter) {
        logFilters.defaultValue = filter;
    }

    GrpcLogFilter getDefaultLogFilter() {
        return logFilters.defaultValue;
    }

    void setDefaultBodyFilters(GrpcBodyFilter requestFilter, GrpcBodyFilter responseFilter) {
        requestBodyFilters.defaultValue = requestFilter;
        responseBodyFilters.defaultValue = responseFilter;
    }

    /**
     * @param serviceName    service name
     * @param methodNames    method names, or empty for the whole service
     * @param requestFilter  request body filter, or null to fall back to the service (or default) request body filter
     * @param responseFilter response body filter, or null to fall back to the service (or default) response body filter
     */

    void putBodyFilters(String serviceName, Set<String> methodNames, GrpcBodyFilter requestFilter, GrpcBodyFilter responseFilter) {
        if (requestFilter != null) {
            requestBodyFilters.put(serviceName, methodNames, requestFilter);
        }
        if (responseFilter != null) {
            responseBodyFilters.put(serviceName, methodNames, responseFilter);
        }
    }

    void setDefaultRequestDefinition(GrpcBodyFilterDefinition definition) {
        requestDefinitions.defaultValue = definition;
    }

    void setDefaultResponseDefinition(GrpcBodyFilterDefinition definition) {
        responseDefinitions.defaultValue = definition;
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
     * @param definition  request body filtering
     */

    void putRequestDefinition(String serviceName, Set<String> methodNames, GrpcBodyFilterDefinition definition) {
        requestDefinitions.put(serviceName, methodNames, definition);
    }

    /**
     * @param serviceName service name
     * @param methodNames method names, or empty for the whole service
     * @param definition  response body filtering
     */

    void putResponseDefinition(String serviceName, Set<String> methodNames, GrpcBodyFilterDefinition definition) {
        responseDefinitions.put(serviceName, methodNames, definition);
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
        GrpcBodyFilterDefinition requestDefinition = logFilter.isRequest() ? requestDefinitions.get(serviceName, methodName) : null;
        GrpcBodyFilterDefinition responseDefinition = logFilter.isResponse() ? responseDefinitions.get(serviceName, methodName) : null;

        GrpcBodyFilter requestBodyFilter = requestBodyFilters.get(serviceName, methodName);
        GrpcBodyFilter responseBodyFilter = responseBodyFilters.get(serviceName, methodName);

        if (converter == null && requestBodyFilter == null && responseBodyFilter == null && !isFiltering(requestDefinition) && !isFiltering(responseDefinition)) {
            return logFilter;
        }

        Body request = resolveBody(converter, requestBodyFilter, requestDefinition, "request", serviceName, methodName);
        Body response = resolveBody(converter, responseBodyFilter, responseDefinition, "response", serviceName, methodName);

        return logFilter.withBodies(request.converter(), request.filter(), response.converter(), response.filter());
    }

    /**
     * How to convert and filter a body.
     *
     * @param converter converter, or null for the converter of the logging interceptor
     * @param filter    body filter, applied after conversion
     */

    private record Body(GrpcPayloadJsonConverter converter, GrpcBodyFilter filter) {
    }

    private Body resolveBody(GrpcPayloadJsonConverter converter, GrpcBodyFilter bodyFilter, GrpcBodyFilterDefinition definition, String type, String serviceName, String methodName) {
        if (bodyFilter == null) {
            bodyFilter = NoneGrpcBodyFilter.getInstance();
        }
        if (!isFiltering(definition)) {
            return new Body(converter, bodyFilter);
        }
        Set<GrpcBodyFilterCapability> capabilities = definition.getCapabilities();
        if (converter != null && capabilities.stream().allMatch(converter::supports)) {
            return new Body(withDefinition(converter, definition), bodyFilter);
        }
        if (supports(bodyFilter, capabilities)) {
            return new Body(converter, Objects.requireNonNull(bodyFilter.withDefinition(definition)));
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

    private static boolean supports(GrpcBodyFilter bodyFilter, Set<GrpcBodyFilterCapability> capabilities) {
        return capabilities.stream().allMatch(bodyFilter::supports);
    }

    private static boolean isFiltering(GrpcBodyFilterDefinition definition) {
        return definition != null && !definition.isNone();
    }

    private GrpcPayloadJsonConverter withDefinition(GrpcPayloadJsonConverter converter, GrpcBodyFilterDefinition definition) {
        return converters.computeIfAbsent(new ConverterKey(converter, definition), key -> Objects.requireNonNull(converter.withDefinition(definition)));
    }

    /**
     * @return the configured service names, with their configured method names
     */

    Map<String, Set<String>> getNames() {
        Map<String, Set<String>> names = new HashMap<>();
        logFilters.addNames(names);
        requestBodyFilters.addNames(names);
        responseBodyFilters.addNames(names);
        requestDefinitions.addNames(names);
        responseDefinitions.addNames(names);
        payloadConverters.addNames(names);
        return names;
    }
}
