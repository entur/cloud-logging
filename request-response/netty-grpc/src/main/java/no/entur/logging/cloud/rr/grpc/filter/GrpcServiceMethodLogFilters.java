package no.entur.logging.cloud.rr.grpc.filter;

import no.entur.logging.cloud.rr.grpc.mapper.GrpcPayloadFilterDefinition;
import no.entur.logging.cloud.rr.grpc.mapper.GrpcPayloadJsonConverter;
import no.entur.logging.cloud.rr.grpc.mapper.GrpcPayloadJsonConverterFactory;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Log filters, payload filter definitions and payload converter factories per service and per method, for the server and client logging filters builders.
 * These are resolved independently, the most specific first: method, service, then default.
 * The payload converters are then created from the resolved filter definitions and factories.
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
    private final Values<GrpcPayloadFilterDefinition> requestPayloadFilters = new Values<>();
    private final Values<GrpcPayloadFilterDefinition> responsePayloadFilters = new Values<>();
    private final Values<GrpcPayloadJsonConverterFactory> requestPayloadConverterFactories = new Values<>();
    private final Values<GrpcPayloadJsonConverterFactory> responsePayloadConverterFactories = new Values<>();

    private record ConverterKey(GrpcPayloadJsonConverterFactory factory, GrpcPayloadFilterDefinition definition) {
    }

    // max length of converted bodies, filters can only decrease it. The default leaves room for headers, MDC etc. within the GCP log entry limit (256 KiB)
    private int maxBodySize = 200 * 1024;

    // share converters between services and methods
    private final Map<ConverterKey, GrpcPayloadJsonConverter> converters = new HashMap<>();

    void setMaxBodySize(int maxBodySize) {
        if (maxBodySize < 0) {
            throw new IllegalArgumentException("Expected non-negative max body size, got " + maxBodySize);
        }
        this.maxBodySize = maxBodySize;
    }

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

    void setDefaultRequestPayloadFilter(GrpcPayloadFilterDefinition definition) {
        requestPayloadFilters.defaultValue = definition;
    }

    void setDefaultResponsePayloadFilter(GrpcPayloadFilterDefinition definition) {
        responsePayloadFilters.defaultValue = definition;
    }

    void putRequestPayloadFilter(String serviceName, Set<String> methodNames, GrpcPayloadFilterDefinition definition) {
        requestPayloadFilters.put(serviceName, methodNames, definition);
    }

    void putResponsePayloadFilter(String serviceName, Set<String> methodNames, GrpcPayloadFilterDefinition definition) {
        responsePayloadFilters.put(serviceName, methodNames, definition);
    }

    // factories might be responsible for filtering sensitive data, so never silently fall back to another one for null

    void setDefaultRequestPayloadConverterFactory(GrpcPayloadJsonConverterFactory factory) {
        requestPayloadConverterFactories.defaultValue = Objects.requireNonNull(factory, "Expected factory");
    }

    void setDefaultResponsePayloadConverterFactory(GrpcPayloadJsonConverterFactory factory) {
        responsePayloadConverterFactories.defaultValue = Objects.requireNonNull(factory, "Expected factory");
    }

    void putRequestPayloadConverterFactory(String serviceName, Set<String> methodNames, GrpcPayloadJsonConverterFactory factory) {
        requestPayloadConverterFactories.put(serviceName, methodNames, Objects.requireNonNull(factory, "Expected factory"));
    }

    void putResponsePayloadConverterFactory(String serviceName, Set<String> methodNames, GrpcPayloadJsonConverterFactory factory) {
        responsePayloadConverterFactories.put(serviceName, methodNames, Objects.requireNonNull(factory, "Expected factory"));
    }

    /**
     * @param serviceName service name, or null for the default
     * @param methodName  method name, or null for the service
     * @return the log filter, with payload converters for the configured filtering
     * @throws IllegalStateException if filtering is defined for logged bodies, but not supported by any available implementation
     */

    GrpcLogFilter resolve(String serviceName, String methodName) {
        GrpcLogFilter logFilter = logFilters.get(serviceName, methodName);

        // bodies which are not logged do not need a converter
        GrpcPayloadJsonConverter requestConverter = logFilter.isRequest() ? createConverter(requestPayloadConverterFactories.get(serviceName, methodName), requestPayloadFilters.get(serviceName, methodName)) : null;
        GrpcPayloadJsonConverter responseConverter = logFilter.isResponse() ? createConverter(responsePayloadConverterFactories.get(serviceName, methodName), responsePayloadFilters.get(serviceName, methodName)) : null;

        if (requestConverter == null && responseConverter == null) {
            return logFilter;
        }
        return logFilter.withPayloadConverters(requestConverter, responseConverter);
    }

    /**
     * @return converter, or null for the converter of the logging interceptor
     */

    private GrpcPayloadJsonConverter createConverter(GrpcPayloadJsonConverterFactory factory, GrpcPayloadFilterDefinition filter) {
        GrpcPayloadFilterDefinition configured = filter != null ? filter : GrpcPayloadFilterDefinition.NONE;
        if (factory == null && configured.equals(GrpcPayloadFilterDefinition.NONE)) {
            return null;
        }
        int size = configured.getMaxBodySize() != -1 ? Math.min(configured.getMaxBodySize(), maxBodySize) : maxBodySize;
        return converters.computeIfAbsent(new ConverterKey(factory, configured.withMaxBodySize(size)), key -> {
            GrpcPayloadJsonConverterFactory creator = factory != null ? factory : GrpcPayloadJsonConverterProviders.find(key.definition());
            GrpcPayloadJsonConverter converter = Objects.requireNonNull(creator.create(key.definition()), () -> creator.getClass().getName() + " returned null");
            return new MaxBodySizeGrpcPayloadJsonConverter(converter, size);
        });
    }

    /**
     * @return the configured service names, with their configured method names
     */

    Map<String, Set<String>> getNames() {
        Map<String, Set<String>> names = new HashMap<>();
        logFilters.addNames(names);
        requestPayloadFilters.addNames(names);
        responsePayloadFilters.addNames(names);
        requestPayloadConverterFactories.addNames(names);
        responsePayloadConverterFactories.addNames(names);
        return names;
    }
}
