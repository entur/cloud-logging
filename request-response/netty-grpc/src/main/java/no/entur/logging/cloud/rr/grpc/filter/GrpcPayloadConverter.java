package no.entur.logging.cloud.rr.grpc.filter;

/**
 * Implementation used for converting gRPC payloads from protobuf to JSON.
 * <br><br>
 * Configure per service and/or method using {@linkplain GrpcServerLoggingFilters.Builder} or
 * {@linkplain GrpcClientLoggingFilters.Builder}.
 */

public enum GrpcPayloadConverter {

    /**
     * The standard protobuf converter, {@code com.google.protobuf.util.JsonFormat}. This is the default.
     * Does not support {@linkplain GrpcPayloadFilter}s. Too large payloads are omitted.
     */
    JSON_FORMAT,

    /**
     * <a href="https://github.com/entur/protobuf-to-json">protobuf-to-json</a>. Supports {@linkplain GrpcPayloadFilter}s.
     * Too large payloads are truncated, as valid JSON.
     */
    PROTOBUF_TO_JSON

}
