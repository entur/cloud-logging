package no.entur.logging.cloud.rr.grpc.mapper;

import com.google.protobuf.MessageOrBuilder;
import no.entur.logging.cloud.rr.grpc.filter.GrpcPayloadFilter;

import java.io.IOException;

/**
 * Converts protobuf messages to JSON. Implement this to plug in another converter per service and/or method, see
 * {@code payloadConverterForService(..)} in {@linkplain no.entur.logging.cloud.rr.grpc.filter.GrpcServerLoggingFilters.Builder}
 * and {@linkplain no.entur.logging.cloud.rr.grpc.filter.GrpcClientLoggingFilters.Builder}.
 * <br><br>
 * A converter which can filter payloads implements both {@linkplain #isFilteringSupported()} and
 * {@linkplain #withFilter(GrpcPayloadFilter)}.
 * <br><br>
 * Implementations must be thread-safe. If {@linkplain #isDeferrable(MessageOrBuilder)} returns true, they must also not log,
 * or depend on the state of the calling thread, while converting; see {@linkplain GrpcPayloadJsonMapper}.
 */

@FunctionalInterface
public interface GrpcPayloadJsonConverter {

    /**
     * Convert a message to JSON.
     *
     * @param message message, never null
     * @return raw JSON, or null for no body. The converter is responsible for limiting the size.
     * @throws IOException if the message cannot be converted
     */

    String convert(MessageOrBuilder message) throws IOException;

    /**
     * Check whether this converter supports filtering. If not, configuring a request or response body filter for it fails.
     *
     * @return true if {@linkplain #withFilter(GrpcPayloadFilter)} is supported
     */

    default boolean isFilteringSupported() {
        return false;
    }

    /**
     * Create a converter which also filters the payload. Invoked once per filter, when the logging filters are built.
     *
     * @param filter payload filter
     * @return converter which applies the whole filter
     * @throws IllegalArgumentException if the filter is not valid, i.e. contains an invalid path
     */

    default GrpcPayloadJsonConverter withFilter(GrpcPayloadFilter filter) {
        throw new UnsupportedOperationException(getClass().getName() + " does not support filtering");
    }

    /**
     * Check whether conversion can be deferred until the body is actually logged. A deferred message is retained until then,
     * so only return true for messages of limited size.
     *
     * @param message message
     * @return true if conversion can be deferred
     */

    default boolean isDeferrable(MessageOrBuilder message) {
        return false;
    }

}
