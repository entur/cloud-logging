package no.entur.logging.cloud.rr.grpc.filter;

/**
 * Filters the JSON of gRPC message bodies before they are logged.
 * <br><br>
 * <b>Must not log</b>, nor call code which logs, if body mapping is deferred to the encoder
 * ({@code entur.logging.request-response.grpc.defer-body-mapping-to-encoder}): it then runs on the async appender's worker
 * thread, which is the only thread emptying the log queue. Logging there while the queue is full blocks the worker for good,
 * and then every thread which logs.
 */

public interface GrpcBodyFilter {

    @Deprecated
    String filterBody(String body);

    default CharSequence filterBody(CharSequence body) {
        return filterBody(body == null ? null : body.toString());
    }
}
