package no.entur.logging.cloud.rr.grpc.filter;

import no.entur.logging.cloud.rr.grpc.mapper.GrpcPayloadJsonConverter;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Log filters and payload converters per service and per method, for the server and client logging filters builders.
 * These are resolved independently, the most specific first: method, service, then default.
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
    private final Values<GrpcPayloadJsonConverter> requestPayloadConverters = new Values<>();
    private final Values<GrpcPayloadJsonConverter> responsePayloadConverters = new Values<>();

    void setDefaultLogFilter(GrpcLogFilter filter) {
        logFilters.defaultValue = filter;
    }

    GrpcLogFilter getDefaultLogFilter() {
        return logFilters.defaultValue;
    }

    /**
     * @param serviceName service name
     * @param methodNames method names, or empty for the whole service
     * @param filter      log filter
     */

    void putLogFilter(String serviceName, Set<String> methodNames, GrpcLogFilter filter) {
        logFilters.put(serviceName, methodNames, filter);
    }

    // converters might filter sensitive data, so never silently fall back to another converter for null

    void setDefaultRequestPayloadConverter(GrpcPayloadJsonConverter converter) {
        requestPayloadConverters.defaultValue = Objects.requireNonNull(converter, "Expected converter");
    }

    void setDefaultResponsePayloadConverter(GrpcPayloadJsonConverter converter) {
        responsePayloadConverters.defaultValue = Objects.requireNonNull(converter, "Expected converter");
    }

    void putRequestPayloadConverter(String serviceName, Set<String> methodNames, GrpcPayloadJsonConverter converter) {
        requestPayloadConverters.put(serviceName, methodNames, Objects.requireNonNull(converter, "Expected converter"));
    }

    void putResponsePayloadConverter(String serviceName, Set<String> methodNames, GrpcPayloadJsonConverter converter) {
        responsePayloadConverters.put(serviceName, methodNames, Objects.requireNonNull(converter, "Expected converter"));
    }

    /**
     * @param serviceName service name, or null for the default
     * @param methodName  method name, or null for the service
     * @return the log filter, with the configured payload converters
     */

    GrpcLogFilter resolve(String serviceName, String methodName) {
        GrpcLogFilter logFilter = logFilters.get(serviceName, methodName);

        GrpcPayloadJsonConverter requestConverter = requestPayloadConverters.get(serviceName, methodName);
        GrpcPayloadJsonConverter responseConverter = responsePayloadConverters.get(serviceName, methodName);
        if (requestConverter == null && responseConverter == null) {
            return logFilter;
        }
        return logFilter.withPayloadConverters(requestConverter, responseConverter);
    }

    /**
     * @return the configured service names, with their configured method names
     */

    Map<String, Set<String>> getNames() {
        Map<String, Set<String>> names = new HashMap<>();
        logFilters.addNames(names);
        requestPayloadConverters.addNames(names);
        responsePayloadConverters.addNames(names);
        return names;
    }
}
