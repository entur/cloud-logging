package no.entur.logging.cloud.spring.rr.grpc;

import com.google.protobuf.InvalidProtocolBufferException;
import com.google.protobuf.MessageOrBuilder;
import no.entur.logging.cloud.appender.SuppressLoggingTurboFilter;
import no.entur.logging.cloud.rr.grpc.filter.GrpcBodyFilter;
import no.entur.logging.cloud.rr.grpc.mapper.GrpcPayloadJsonMapper;

/**
 * Drops the log statements which a mapper (and the body filter it applies) makes while mapping a body, see
 * {@linkplain SuppressLoggingTurboFilter}.
 * <br><br>
 * Mapping a deferred body might run inside the logging framework, i.e. on the async appender's worker thread, where
 * logging is not safe.
 */

public class SuppressLoggingGrpcPayloadJsonMapper implements GrpcPayloadJsonMapper {

    private final GrpcPayloadJsonMapper delegate;

    public SuppressLoggingGrpcPayloadJsonMapper(GrpcPayloadJsonMapper delegate) {
        this.delegate = delegate;
    }

    @Override
    public String map(MessageOrBuilder m, GrpcBodyFilter filter) throws InvalidProtocolBufferException {
        boolean suppressed = SuppressLoggingTurboFilter.suppress();
        try {
            return delegate.map(m, filter);
        } finally {
            SuppressLoggingTurboFilter.restore(suppressed);
        }
    }

    @Override
    public boolean isDeferrable(MessageOrBuilder m) {
        return delegate.isDeferrable(m);
    }

    public GrpcPayloadJsonMapper getDelegate() {
        return delegate;
    }
}
