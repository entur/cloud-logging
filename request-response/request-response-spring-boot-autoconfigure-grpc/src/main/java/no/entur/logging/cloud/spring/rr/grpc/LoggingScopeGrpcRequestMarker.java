package no.entur.logging.cloud.spring.rr.grpc;

import no.entur.logging.cloud.appender.scope.LoggingScopePostProcessing;
import no.entur.logging.cloud.rr.grpc.marker.GrpcRequestMarker;
import no.entur.logging.cloud.rr.grpc.message.GrpcRequest;

/**
 * Lets the on-demand logging appender post-process the marker, i.e. map a deferred body when the log statement is known to be written.
 * <br><br>
 * The post-processing itself is {@linkplain GrpcRequestMarker#performPostProcessing()}.
 */

public class LoggingScopeGrpcRequestMarker extends GrpcRequestMarker implements LoggingScopePostProcessing {

    private static final long serialVersionUID = 1L;

    public LoggingScopeGrpcRequestMarker(GrpcRequest message) {
        super(message);
    }
}
