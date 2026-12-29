package no.entur.logging.cloud.rr.grpc.mapper;

import com.google.protobuf.MessageOrBuilder;
import no.entur.logging.cloud.rr.grpc.filter.GrpcBodyFilter;
import no.entur.logging.cloud.rr.grpc.filter.GrpcBodyFilterCapability;
import no.entur.logging.cloud.rr.grpc.filter.GrpcBodyFilterDefinition;

import java.io.IOException;

/**
 * Converts protobuf messages to JSON. Implement this to plug in another converter per service and/or method, see
 * {@code payloadConverterForService(..)} in {@linkplain no.entur.logging.cloud.rr.grpc.filter.GrpcServerLoggingFilters.Builder}
 * and {@linkplain no.entur.logging.cloud.rr.grpc.filter.GrpcClientLoggingFilters.Builder}.
 * <br><br>
 * A converter which can filter bodies while converting implements both {@linkplain #supports(GrpcBodyFilterCapability)} and
 * {@linkplain #withDefinition(GrpcBodyFilterDefinition)}.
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
     * Check whether this converter performs a kind of filtering, if defined for the service or method. Only asked when filtering
     * is defined. If the converter does not perform all of it, it is left to the {@linkplain GrpcBodyFilter}.
     *
     * @param capability kind of filtering
     * @return true if this converter performs it
     */

    default boolean supports(GrpcBodyFilterCapability capability) {
        return false;
    }

    /**
     * Create a converter which also performs the filtering in a definition. Invoked when the logging filters are built.
     *
     * @param definition definition, with supported kinds of filtering only
     * @return converter which performs the whole definition
     * @throws IllegalArgumentException if the definition is not valid, i.e. contains an invalid path
     */

    default GrpcPayloadJsonConverter withDefinition(GrpcBodyFilterDefinition definition) {
        throw new UnsupportedOperationException(getClass().getName() + " does not support filter definitions");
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
