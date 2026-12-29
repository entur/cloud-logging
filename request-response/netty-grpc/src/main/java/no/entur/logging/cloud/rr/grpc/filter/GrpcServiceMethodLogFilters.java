package no.entur.logging.cloud.rr.grpc.filter;

import no.entur.logging.cloud.rr.grpc.mapper.GrpcPayloadJsonMapper;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Log filters, payload filters and payload mappers per service and per method, for the server and client logging filters builders.
 * <br><br>
 * These are resolved independently, the most specific first: method, service, then default.
 * Payload filters and mappers configured here take precedence over those of the log filters.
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
    private final Values<GrpcPayloadJsonMapper> payloadJsonMappers = new Values<>();

    void setDefaultLogFilter(GrpcLogFilter filter) {
        logFilters.defaultValue = filter;
    }

    GrpcLogFilter getDefaultLogFilter() {
        return logFilters.defaultValue;
    }

    /**
     * @param requestFilter  request payload filter, or null for the payload filter of the log filter
     * @param responseFilter response payload filter, or null for the payload filter of the log filter
     */

    void setDefaultPayloadFilters(GrpcPayloadFilter requestFilter, GrpcPayloadFilter responseFilter) {
        requestPayloadFilters.defaultValue = requestFilter;
        responsePayloadFilters.defaultValue = responseFilter;
    }

    void setDefaultPayloadJsonMapper(GrpcPayloadJsonMapper mapper) {
        payloadJsonMappers.defaultValue = mapper;
    }

    /**
     * @param serviceName service name
     * @param methodNames method names, or empty for the whole service
     * @param mapper      message to JSON mapper, or null to fall back to the service (or default) mapper
     */

    void putPayloadJsonMapper(String serviceName, Set<String> methodNames, GrpcPayloadJsonMapper mapper) {
        payloadJsonMappers.put(serviceName, methodNames, mapper);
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
     * @return the log filter, with payload filters and payload mapper
     */

    GrpcLogFilter resolve(String serviceName, String methodName) {
        GrpcLogFilter logFilter = logFilters.get(serviceName, methodName);

        GrpcPayloadFilter requestPayloadFilter = requestPayloadFilters.get(serviceName, methodName);
        if (requestPayloadFilter == null) {
            requestPayloadFilter = logFilter.getRequestPayloadFilter();
        }
        GrpcPayloadFilter responsePayloadFilter = responsePayloadFilters.get(serviceName, methodName);
        if (responsePayloadFilter == null) {
            responsePayloadFilter = logFilter.getResponsePayloadFilter();
        }
        GrpcPayloadJsonMapper payloadJsonMapper = payloadJsonMappers.get(serviceName, methodName);
        if (payloadJsonMapper == null) {
            payloadJsonMapper = logFilter.getPayloadJsonMapper();
        }

        return logFilter
                .withPayloadFilters(requestPayloadFilter, responsePayloadFilter)
                .withPayloadJsonMapper(payloadJsonMapper);

    }

    /**
     * Fail up front, rather than for each logged payload, if payloads are to be filtered but the mapper does not support it.
     *
     * @param filter        resolved log filter
     * @param serviceName   service name, or null for the default
     * @param methodName    method name, or null for the service
     * @param defaultMapper mapper for log filters without a mapper
     * @throws IllegalStateException if the mapper does not support payload filters
     */

    static void validatePayloadFilters(GrpcLogFilter filter, String serviceName, String methodName, GrpcPayloadJsonMapper defaultMapper) {
        boolean filtered = filter.isRequest() && !filter.getRequestPayloadFilter().isNone()
                || filter.isResponse() && !filter.getResponsePayloadFilter().isNone();
        if (!filtered) {
            return;
        }
        GrpcPayloadJsonMapper mapper = filter.getPayloadJsonMapper() != null ? filter.getPayloadJsonMapper() : defaultMapper;
        if (!mapper.isPayloadFilterSupported()) {
            String target;
            if (serviceName == null) {
                target = "default logging";
            } else if (methodName == null) {
                target = "service " + serviceName;
            } else {
                target = "method " + serviceName + "/" + methodName;
            }
            throw new IllegalStateException("Payload filter configured for " + target + ", but " + mapper.getClass().getName()
                    + " does not support payload filters. Configure a payload mapper which does, i.e. ProtobufJsonWriterGrpcPayloadJsonMapper");
        }
    }

    /**
     * @return the configured service names, with their configured method names
     */

    Map<String, Set<String>> getNames() {
        Map<String, Set<String>> names = new HashMap<>();
        logFilters.addNames(names);
        requestPayloadFilters.addNames(names);
        responsePayloadFilters.addNames(names);
        payloadJsonMappers.addNames(names);
        return names;
    }
}
