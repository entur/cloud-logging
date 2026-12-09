package no.entur.logging.cloud.spring.rr.grpc;

import com.google.protobuf.StringValue;
import io.grpc.Status;
import no.entur.logging.cloud.appender.scope.LoggingScopePostProcessing;
import no.entur.logging.cloud.rr.grpc.filter.NoneGrpcBodyFilter;
import no.entur.logging.cloud.rr.grpc.message.GrpcPayload;
import no.entur.logging.cloud.rr.grpc.message.GrpcRequest;
import no.entur.logging.cloud.rr.grpc.message.GrpcResponse;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.slf4j.Marker;
import org.slf4j.event.Level;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class LoggingScopeLogbackLogstashGrpcSinkTest {

    private final LoggingScopeLogbackLogstashGrpcSink sink = new LoggingScopeLogbackLogstashGrpcSink.Builder()
            .withLogger(LoggerFactory.getLogger(getClass()))
            .withLogLevel(Level.INFO)
            .build();

    private GrpcPayload payload() {
        return new GrpcPayload(StringValue.of("hello"), NoneGrpcBodyFilter.getInstance(), (m, filter) -> "\"hello\"");
    }

    @Test
    public void requestMarkerMapsDeferredBodyWhenPostProcessedByAppender() {
        GrpcPayload payload = payload();
        Marker marker = sink.createRequestMarker(GrpcRequest.of(null, null, "/uri", payload, "remote", 1, -1L));

        assertFalse(payload.isMapped());
        assertInstanceOf(LoggingScopePostProcessing.class, marker).performPostProcessing();
        assertTrue(payload.isMapped());
    }

    @Test
    public void responseMarkerMapsDeferredBodyWhenPostProcessedByAppender() {
        GrpcPayload payload = payload();
        Marker marker = sink.createResponseMarker(GrpcResponse.of(null, null, "/uri", payload, "remote", 1, Status.Code.OK, 1L));

        assertFalse(payload.isMapped());
        assertInstanceOf(LoggingScopePostProcessing.class, marker).performPostProcessing();
        assertTrue(payload.isMapped());
    }
}
