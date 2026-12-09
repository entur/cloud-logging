package no.entur.logging.cloud.spring.rr.grpc;

import no.entur.logging.cloud.appender.scope.LoggingScopePostProcessing;
import no.entur.logging.cloud.rr.grpc.marker.GrpcResponseMarker;
import no.entur.logging.cloud.rr.grpc.message.GrpcResponse;

/**
 * Lets the on-demand logging appender post-process the marker, i.e. map a deferred body when the log statement is known to be written.
 * <br><br>
 * The post-processing itself is {@linkplain GrpcResponseMarker#performPostProcessing()}.
 */

public class LoggingScopeGrpcResponseMarker extends GrpcResponseMarker implements LoggingScopePostProcessing {

    private static final long serialVersionUID = 1L;

    public LoggingScopeGrpcResponseMarker(GrpcResponse message) {
        super(message);
    }
}
