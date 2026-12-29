package no.entur.logging.cloud.rr.grpc.mapper;

import com.google.protobuf.MessageOrBuilder;
import no.entur.logging.cloud.rr.grpc.filter.GrpcBodyFilter;
import no.entur.logging.cloud.rr.grpc.filter.GrpcBodyFilterCapability;
import no.entur.logging.cloud.rr.grpc.filter.GrpcBodyFilterDefinition;

import java.io.IOException;

/**
 * Converts protobuf messages to JSON. The default can be replaced, and other converters can be configured per service and/or method, see
 * {@code payloadConverterForService(..)} in {@linkplain no.entur.logging.cloud.rr.grpc.filter.GrpcServerLoggingFilters.Builder}
 * and {@linkplain no.entur.logging.cloud.rr.grpc.filter.GrpcClientLoggingFilters.Builder}.
 * <br><br>
 * A converter which can filter bodies while converting implements both {@linkplain #supports(GrpcBodyFilterCapability)} and
 * {@linkplain #withDefinition(GrpcBodyFilterDefinition)}.
 * <br><br>
 * Implementations must be thread-safe. If conversion is deferred (with on-demand logging, or with
 * {@code entur.logging.request-response.grpc.defer-body-mapping-to-encoder}), this might run on another thread than the one which
 * handles the call, so it must not depend on that thread's state, such as the MDC, the gRPC {@code Context} or other ThreadLocals.
 * <br><br>
 * <b>Must not log while converting a deferred body</b>:
 * with {@code defer-body-mapping-to-encoder}, this runs on the async appender's worker thread, which is the only thread
 * emptying the log queue, and logging there while the queue is full would block the worker for good.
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
     * Check whether conversion can be deferred until the body is actually logged. A deferred message is retained until then, so
     * return false for messages which are better converted right away, i.e. messages which are too large to be logged: converting
     * them is cheap (the body only describes the message) and releases the message.
     * <br><br>
     * Returns false by default, so that only converters which bound the size of retained messages, like
     * {@linkplain JsonFormatGrpcPayloadJsonConverter}, defer conversion. A converter which wraps another converter should delegate this method too.
     *
     * @param message message
     * @return true if conversion can be deferred
     */

    default boolean isDeferrable(MessageOrBuilder message) {
        return false;
    }

}
