package no.entur.logging.cloud.rr.grpc.filter;

import no.entur.logging.cloud.rr.grpc.mapper.ConverterGrpcPayloadJsonMapper;
import no.entur.logging.cloud.rr.grpc.mapper.GrpcPayloadJsonConverter;
import no.entur.logging.cloud.rr.grpc.mapper.GrpcPayloadJsonMapper;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Log filters, payload converters and body filters per service and per method, for the server and client logging filters builders.
 * <br><br>
 * These are resolved independently, the most specific first: method, service, then default. The resolved payload converter
 * and body filters are then combined.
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
    private final Values<GrpcPayloadFilter> requestBodyFilters = new Values<>();
    private final Values<GrpcPayloadFilter> responseBodyFilters = new Values<>();
    private final Values<GrpcPayloadJsonConverter> payloadConverters = new Values<>();

    private record MapperKey(GrpcPayloadJsonConverter converter, GrpcPayloadFilter filter) {
    }

    // share mappers between services and methods
    private final Map<MapperKey, GrpcPayloadJsonMapper> mappers = new HashMap<>();

    void setDefaultLogFilter(GrpcLogFilter filter) {
        logFilters.defaultValue = filter;
    }

    GrpcLogFilter getDefaultLogFilter() {
        return logFilters.defaultValue;
    }

    void setDefaultRequestBodyFilter(GrpcPayloadFilter filter) {
        requestBodyFilters.defaultValue = filter;
    }

    void setDefaultResponseBodyFilter(GrpcPayloadFilter filter) {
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

    void putRequestBodyFilter(String serviceName, Set<String> methodNames, GrpcPayloadFilter filter) {
        requestBodyFilters.put(serviceName, methodNames, filter);
    }

    /**
     * @param serviceName service name
     * @param methodNames method names, or empty for the whole service
     * @param filter      response body filter
     */

    void putResponseBodyFilter(String serviceName, Set<String> methodNames, GrpcPayloadFilter filter) {
        responseBodyFilters.put(serviceName, methodNames, filter);
    }

    /**
     * @param serviceName service name, or null for the default
     * @param methodName  method name, or null for the service
     * @return the log filter, with payload mappers if a payload converter is configured
     * @throws IllegalStateException if a body filter applies to logged bodies, but the payload converter does not support filtering
     */

    GrpcLogFilter resolve(String serviceName, String methodName) {
        GrpcLogFilter logFilter = logFilters.get(serviceName, methodName);
        GrpcPayloadJsonConverter converter = payloadConverters.get(serviceName, methodName);

        // bodies which are not logged do not have to be filtered
        GrpcPayloadFilter requestFilter = logFilter.isRequest() ? requestBodyFilters.get(serviceName, methodName) : null;
        GrpcPayloadFilter responseFilter = logFilter.isResponse() ? responseBodyFilters.get(serviceName, methodName) : null;

        validate(converter, requestFilter, "request", serviceName, methodName);
        validate(converter, responseFilter, "response", serviceName, methodName);
        if (converter == null) {
            return logFilter;
        }
        return logFilter.withPayloadJsonMappers(createMapper(converter, requestFilter), createMapper(converter, responseFilter));
    }

    private static boolean isFiltering(GrpcPayloadFilter filter) {
        return filter != null && !filter.isNone();
    }

    private static void validate(GrpcPayloadJsonConverter converter, GrpcPayloadFilter filter, String type, String serviceName, String methodName) {
        if (!isFiltering(filter) || (converter != null && converter.isFilteringSupported())) {
            return;
        }
        String target;
        if (serviceName == null) {
            target = "default logging";
        } else if (methodName == null) {
            target = "service " + serviceName;
        } else {
            target = "method " + serviceName + "/" + methodName;
        }
        String reason;
        if (converter == null) {
            reason = "no payload converter is configured, and the default does not support filtering";
        } else {
            reason = "payload converter " + converter.getClass().getName() + " does not support filtering";
        }
        throw new IllegalStateException("Cannot filter " + type + " bodies for " + target + ": " + reason);
    }

    private GrpcPayloadJsonMapper createMapper(GrpcPayloadJsonConverter converter, GrpcPayloadFilter filter) {
        MapperKey key = new MapperKey(converter, isFiltering(filter) ? filter : GrpcPayloadFilter.NONE);
        return mappers.computeIfAbsent(key, k -> new ConverterGrpcPayloadJsonMapper(k.filter().isNone() ? k.converter() : k.converter().withFilter(k.filter())));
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
