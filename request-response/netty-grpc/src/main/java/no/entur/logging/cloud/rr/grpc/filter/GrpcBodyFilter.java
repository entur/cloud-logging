package no.entur.logging.cloud.rr.grpc.filter;

/**
 * Filters the JSON of gRPC message bodies before they are logged.
 * <br><br>
 * If body mapping is deferred (with on-demand logging, or with
 * {@code entur.logging.request-response.grpc.defer-body-mapping-to-encoder}), this might run on another thread than the
 * one which handles the call, so it must not depend on that thread's state, such as the MDC, the gRPC {@code Context}
 * or other ThreadLocals.
 * <br><br>
 * <b>Must not log while filtering a deferred body</b>:
 * with {@code defer-body-mapping-to-encoder}, this runs on the async appender's worker thread, which is the only thread
 * emptying the log queue, and logging there while the queue is full would block the worker for good.
 */

public interface GrpcBodyFilter {

    @Deprecated
    String filterBody(String body);

    default CharSequence filterBody(CharSequence body) {
        return filterBody(body == null ? null : body.toString());
    }

    /**
     * Check whether this filter performs a kind of filtering, if defined for the service or method. Only asked when filtering
     * is defined, and then for each kind of filtering in the definition. A filter which returns true must also implement
     * {@linkplain #withDefinition(GrpcBodyFilterDefinition)}.
     *
     * @param capability kind of filtering
     * @return true if this filter performs it
     */

    default boolean supports(GrpcBodyFilterCapability capability) {
        return false;
    }

    /**
     * Create a filter which also performs the filtering in a definition. Invoked when the logging filters are built.
     *
     * @param definition definition, with supported kinds of filtering only
     * @return filter which performs the whole definition, in addition to what this filter does
     * @throws IllegalArgumentException if the definition is not valid, i.e. contains an invalid path
     */

    default GrpcBodyFilter withDefinition(GrpcBodyFilterDefinition definition) {
        throw new UnsupportedOperationException(getClass().getName() + " does not support filter definitions");
    }
}
