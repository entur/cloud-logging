package no.entur.logging.cloud.rr.grpc.filter;

import no.entur.logging.cloud.rr.grpc.mapper.GrpcPayloadJsonConverter;
import no.entur.logging.cloud.rr.grpc.mapper.GrpcPayloadJsonConverterFactory;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Predicate;

/**
 * Log filters, payload converters, body filters and body filter definitions per service and per method, for the server and client logging filters builders.
 * <br><br>
 * These are resolved independently, the most specific first: method, service, then default. The filtering in the resolved
 * definition is then performed by the payload converter and/or the body filter.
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
    private final Values<GrpcBodyFilterFactory> requestBodyFilters = new Values<>();
    private final Values<GrpcBodyFilterFactory> responseBodyFilters = new Values<>();
    private final Values<GrpcPayloadJsonConverterFactory> payloadConverters = new Values<>();

    private record Key(Object factory, GrpcBodyFilterDefinition definition) {
    }

    // share converters and body filters between services and methods
    private final Map<Key, GrpcPayloadJsonConverter> createdConverters = new HashMap<>();
    private final Map<Key, GrpcBodyFilter> createdBodyFilters = new HashMap<>();

    void setDefaultLogFilter(GrpcLogFilter filter) {
        logFilters.defaultValue = filter;
    }

    GrpcLogFilter getDefaultLogFilter() {
        return logFilters.defaultValue;
    }

    void setDefaultBodyFilters(GrpcBodyFilterFactory requestFilter, GrpcBodyFilterFactory responseFilter) {
        requestBodyFilters.defaultValue = requestFilter;
        responseBodyFilters.defaultValue = responseFilter;
    }

    /**
     * @param serviceName    service name
     * @param methodNames    method names, or empty for the whole service
     * @param requestFilter  request body filter factory, or null to fall back to the service (or default) request body filter
     * @param responseFilter response body filter factory, or null to fall back to the service (or default) response body filter
     */

    void putBodyFilters(String serviceName, Set<String> methodNames, GrpcBodyFilterFactory requestFilter, GrpcBodyFilterFactory responseFilter) {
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

    void setDefaultPayloadConverter(GrpcPayloadJsonConverterFactory converter) {
        payloadConverters.defaultValue = converter;
    }

    /**
     * @param serviceName service name
     * @param methodNames method names, or empty for the whole service
     * @param converter   payload converter factory
     */

    void putPayloadConverter(String serviceName, Set<String> methodNames, GrpcPayloadJsonConverterFactory converter) {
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

        GrpcPayloadJsonConverterFactory converterFactory = payloadConverters.get(serviceName, methodName);
        GrpcBodyFilterFactory requestFilterFactory = requestBodyFilters.get(serviceName, methodName);
        GrpcBodyFilterFactory responseFilterFactory = responseBodyFilters.get(serviceName, methodName);

        // bodies which are not logged do not have to be filtered
        GrpcBodyFilterDefinition requestDefinition = logFilter.isRequest() ? requestDefinitions.get(serviceName, methodName) : null;
        GrpcBodyFilterDefinition responseDefinition = logFilter.isResponse() ? responseDefinitions.get(serviceName, methodName) : null;

        if (converterFactory == null && requestFilterFactory == null && responseFilterFactory == null && !isFiltering(requestDefinition) && !isFiltering(responseDefinition)) {
            return logFilter;
        }

        Body request = createBody(converterFactory, requestFilterFactory, requestDefinition, "request", serviceName, methodName);
        Body response = createBody(converterFactory, responseFilterFactory, responseDefinition, "response", serviceName, methodName);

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

    private Body createBody(GrpcPayloadJsonConverterFactory converterFactory, GrpcBodyFilterFactory filterFactory, GrpcBodyFilterDefinition definition, String type, String serviceName, String methodName) {
        GrpcBodyFilterDefinition remaining = definition != null ? definition : GrpcBodyFilterDefinition.NONE;

        GrpcPayloadJsonConverter converter = null;
        if (converterFactory != null) {
            converter = createdConverters.computeIfAbsent(new Key(converterFactory, remaining), key ->
                    Objects.requireNonNull(converterFactory.create(key.definition()), "Payload converter factory returned null"));
            remaining = getRemaining(remaining, converter::performs);
        }

        GrpcBodyFilter filter = NoneGrpcBodyFilter.getInstance();
        if (filterFactory != null) {
            // the converter performs the rest of the filtering
            filter = createdBodyFilters.computeIfAbsent(new Key(filterFactory, remaining), key ->
                    Objects.requireNonNull(filterFactory.create(key.definition()), "Body filter factory returned null"));
            remaining = getRemaining(remaining, filter::performs);
        }

        if (!remaining.isNone()) {
            throw createNotPerformedException(remaining, converter, filter, type, serviceName, methodName);
        }
        return new Body(converter, filter);
    }

    private static GrpcBodyFilterDefinition getRemaining(GrpcBodyFilterDefinition definition, Predicate<GrpcBodyFilterCapability> performs) {
        Set<GrpcBodyFilterCapability> performed = definition.getCapabilities();
        performed.removeIf(performs.negate());
        return definition.without(performed);
    }

    private static IllegalStateException createNotPerformedException(GrpcBodyFilterDefinition remaining, GrpcPayloadJsonConverter converter, GrpcBodyFilter filter, String type, String serviceName, String methodName) {
        String target;
        if (serviceName == null) {
            target = "default logging";
        } else if (methodName == null) {
            target = "service " + serviceName;
        } else {
            target = "method " + serviceName + "/" + methodName;
        }
        String performers = "body filter " + filter.getClass().getName();
        if (converter != null) {
            performers = "payload converter " + converter.getClass().getName() + " or " + performers;
        }
        return new IllegalStateException("Cannot filter " + type + " bodies for " + target + ": " + remaining.getCapabilities() + " not performed by " + performers);
    }

    private static boolean isFiltering(GrpcBodyFilterDefinition definition) {
        return definition != null && !definition.isNone();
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
