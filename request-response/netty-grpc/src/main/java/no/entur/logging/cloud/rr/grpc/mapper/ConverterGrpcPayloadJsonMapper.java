package no.entur.logging.cloud.rr.grpc.mapper;

import com.google.protobuf.InvalidProtocolBufferException;
import com.google.protobuf.MessageOrBuilder;
import no.entur.logging.cloud.rr.grpc.filter.GrpcBodyFilter;

import java.io.IOException;

/**
 * Maps message bodies using a {@linkplain GrpcPayloadJsonConverter}, then applies the body filter.
 */

public class ConverterGrpcPayloadJsonMapper implements GrpcPayloadJsonMapper {

    private final GrpcPayloadJsonConverter converter;

    public ConverterGrpcPayloadJsonMapper(GrpcPayloadJsonConverter converter) {
        this.converter = converter;
    }

    @Override
    public String map(MessageOrBuilder m, GrpcBodyFilter filter) throws InvalidProtocolBufferException {
        if (m == null) {
            // i.e. empty. This kicks in when throwing StatusRuntimeExceptions
            return null;
        }

        String json;
        try {
            json = converter.convert(m);
        } catch (InvalidProtocolBufferException e) {
            throw e;
        } catch (IOException e) {
            throw new InvalidProtocolBufferException(e);
        }
        if (json == null) {
            return null;
        }

        CharSequence filtered = filter.filterBody((CharSequence) json);
        if (filtered == null) {
            return "\"Unable to format message\"";
        }
        if (filtered.length() <= 2) {
            // i.e. "{}"
            return null;
        }
        return filtered.toString();
    }

    @Override
    public boolean isDeferrable(MessageOrBuilder m) {
        return converter.isDeferrable(m);
    }

    public GrpcPayloadJsonConverter getConverter() {
        return converter;
    }
}
