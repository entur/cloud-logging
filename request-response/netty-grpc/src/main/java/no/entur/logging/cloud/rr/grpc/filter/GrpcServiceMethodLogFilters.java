package no.entur.logging.cloud.rr.grpc.filter;

import no.entur.logging.cloud.rr.grpc.mapper.ConverterGrpcPayloadJsonMapper;
import no.entur.logging.cloud.rr.grpc.mapper.GrpcPayloadJsonConverter;
import no.entur.logging.cloud.rr.grpc.mapper.GrpcPayloadJsonMapper;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Log filters, payload converters and payload filters per service and per method, for the server and client logging filters builders.
 * <br><br>
 * These are resolved independently, the most specific first: method, service, then default. The resolved payload converter
 * and payload filters are then combined.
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
    private final Values<GrpcPayloadFilter> requestPayloadFilters = new Values<>();
    private final Values<GrpcPayloadFilter> responsePayloadFilters = new Values<>();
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

    /**
     * @param requestFilter  request payload filter, or null for none
     * @param responseFilter response payload filter, or null for none
     */

    void setDefaultPayloadFilters(GrpcPayloadFilter requestFilter, GrpcPayloadFilter responseFilter) {
        requestPayloadFilters.defaultValue = requestFilter;
        responsePayloadFilters.defaultValue = responseFilter;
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
     * @param serviceName    service name
     * @param methodNames    method names, or empty for the whole service
     * @param requestFilter  request payload filter, or null to fall back to the service (or default) request payload filter
     * @param responseFilter response payload filter, or null to fall back to the service (or default) response payload filter
     */

    void putPayloadFilters(String serviceName, Set<String> methodNames, GrpcPayloadFilter requestFilter, GrpcPayloadFilter responseFilter) {
        if (requestFilter != null) {
            requestPayloadFilters.put(serviceName, methodNames, requestFilter);
        }
        if (responseFilter != null) {
            responsePayloadFilters.put(serviceName, methodNames, responseFilter);
        }
    }

    /**
     * @param serviceName service name, or null for the default
     * @param methodName  method name, or null for the service
     * @return the log filter, with payload mappers if a payload converter is configured
     * @throws IllegalStateException if a payload filter applies to logged payloads, but the payload converter does not support filtering
     */

    GrpcLogFilter resolve(String serviceName, String methodName) {
        GrpcLogFilter logFilter = logFilters.get(serviceName, methodName);
        GrpcPayloadJsonConverter converter = payloadConverters.get(serviceName, methodName);

        // payloads which are not logged do not have to be filtered
        GrpcPayloadFilter requestFilter = logFilter.isRequest() ? requestPayloadFilters.get(serviceName, methodName) : null;
        GrpcPayloadFilter responseFilter = logFilter.isResponse() ? responsePayloadFilters.get(serviceName, methodName) : null;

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
        throw new IllegalStateException("Cannot filter " + type + " payloads for " + target + ": " + reason);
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
        requestPayloadFilters.addNames(names);
        responsePayloadFilters.addNames(names);
        payloadConverters.addNames(names);
        return names;
    }
}
