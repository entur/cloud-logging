package no.entur.logging.cloud.rr.grpc.filter;

import com.google.protobuf.MessageOrBuilder;
import no.entur.logging.cloud.rr.grpc.mapper.GrpcPayloadJsonConverter;

import java.io.IOException;

/**
 * Omits too large bodies, i.e. replaces them with a short description. Too large log statements might be dropped, so do not rely on
 * the converters created by factories to limit the size.
 */

class MaxBodySizeGrpcPayloadJsonConverter implements GrpcPayloadJsonConverter {

    private final GrpcPayloadJsonConverter delegate;
    private final int maxBodySize;

    MaxBodySizeGrpcPayloadJsonConverter(GrpcPayloadJsonConverter delegate, int maxBodySize) {
        this.delegate = delegate;
        this.maxBodySize = maxBodySize;
    }

    @Override
    public String convert(MessageOrBuilder message) throws IOException {
        String json = delegate.convert(message);
        if (json != null && json.length() > maxBodySize) {
            return "\"Omitted JSON message size " + json.length() + "\"";
        }
        return json;
    }

    @Override
    public boolean isDeferrable(MessageOrBuilder message) {
        return delegate.isDeferrable(message);
    }
}
