package no.entur.logging.cloud.rr.grpc.mapper;

import com.google.protobuf.InvalidProtocolBufferException;
import com.google.protobuf.MessageOrBuilder;
import no.entur.logging.cloud.rr.grpc.filter.GrpcBodyFilter;
import no.entur.logging.cloud.rr.grpc.filter.GrpcPayloadConverter;
import no.entur.logging.cloud.rr.grpc.filter.GrpcPayloadFilter;

/**
 * Maps gRPC message bodies to JSON.
 * <br><br>
 * If body mapping is deferred (with on-demand logging, or with
 * {@code entur.logging.request-response.grpc.defer-body-mapping-to-encoder}), this might run on another thread than the
 * one which handles the call, so it must not depend on that thread's state, such as the MDC, the gRPC {@code Context}
 * or other ThreadLocals.
 * <br><br>
 * <b>Must not log while mapping a deferred body</b>:
 * with {@code defer-body-mapping-to-encoder}, this runs on the async appender's worker thread, which is the only thread
 * emptying the log queue, and logging there while the queue is full would block the worker for good.
 */

public interface GrpcPayloadJsonMapper {

    /**
     * Map gRPC message to a (JSON-serializable) Object.
     *
     * @param m message
     * @return mapping which can be directly appended to a json writer as a valid field value
     */

    String map(MessageOrBuilder m, GrpcBodyFilter filter) throws InvalidProtocolBufferException;

    /**
     * Map gRPC message to a (JSON-serializable) Object, filtering the payload while writing it.
     * <br><br>
     * The default implementation only supports {@linkplain GrpcPayloadFilter#NONE}, and fails for other payload filters,
     * so that payloads are never logged unfiltered.
     *
     * @param m message
     * @param payloadFilter filter applied while writing the message as JSON
     * @param bodyFilter filter applied to the written JSON
     * @return mapping which can be directly appended to a json writer as a valid field value
     */

    default String map(MessageOrBuilder m, GrpcPayloadFilter payloadFilter, GrpcBodyFilter bodyFilter) throws InvalidProtocolBufferException {
        if (!payloadFilter.isNone()) {
            throw new IllegalStateException(getClass().getName() + " does not support payload filters");
        }
        return map(m, bodyFilter);
    }

    /**
     * Get the mapper for a converter, as configured per service and/or method.
     * <br><br>
     * The default implementation returns this mapper, i.e. a custom mapper is used regardless of the configured converter.
     * A mapper which wraps another mapper should wrap the result of invoking this method on that mapper.
     *
     * @param converter converter
     * @return mapper which uses the converter
     */

    default GrpcPayloadJsonMapper forConverter(GrpcPayloadConverter converter) {
        return this;
    }

    /**
     * Check whether mapping of a message can be deferred until the body is actually logged. A deferred message is
     * retained until then, so return false for messages which are better mapped right away, i.e. messages which are
     * too large to be logged: mapping them is cheap (the body only describes the message) and releases the message.
     * <br><br>
     * Returns false by default, so that only mappers which bound the size of retained messages, like
     * {@linkplain DefaultGrpcPayloadJsonMapper}, defer mapping. A mapper which wraps another mapper should delegate this method too.
     *
     * @param m message
     * @return true if mapping can be deferred
     */

    default boolean isDeferrable(MessageOrBuilder m) {
        return false;
    }

}
