package no.entur.logging.cloud.spring.rr.grpc;

import no.entur.logging.cloud.rr.grpc.AbstractSinkBuilder;
import no.entur.logging.cloud.rr.grpc.LogbackLogstashGrpcSink;
import no.entur.logging.cloud.rr.grpc.message.GrpcRequest;
import no.entur.logging.cloud.rr.grpc.message.GrpcResponse;
import org.slf4j.Marker;

import java.util.function.BiConsumer;
import java.util.function.BooleanSupplier;

/**
 * {@linkplain LogbackLogstashGrpcSink} with markers which the on-demand logging appender can post-process.
 */

public class LoggingScopeLogbackLogstashGrpcSink extends LogbackLogstashGrpcSink {

    public static class Builder extends AbstractSinkBuilder<Builder, Builder> {

        public LoggingScopeLogbackLogstashGrpcSink build() {
            if(logger == null) {
                throw new IllegalStateException("Expected logger");
            }
            if(level == null) {
                throw new IllegalStateException("Expected log level");
            }
            return new LoggingScopeLogbackLogstashGrpcSink(loggerToBiConsumer(), logEnabledToBooleanSupplier());
        }
    }

    public LoggingScopeLogbackLogstashGrpcSink(BiConsumer<Marker, String> logConsumer, BooleanSupplier logLevelEnabled) {
        super(logConsumer, logLevelEnabled);
    }

    @Override
    protected Marker createRequestMarker(GrpcRequest request) {
        return new LoggingScopeGrpcRequestMarker(request);
    }

    @Override
    protected Marker createResponseMarker(GrpcResponse response) {
        return new LoggingScopeGrpcResponseMarker(response);
    }
}
