package no.entur.logging.cloud.rr.grpc.mapper;

import com.google.protobuf.MessageOrBuilder;
import com.google.protobuf.util.JsonFormat;
import no.entur.logging.cloud.rr.grpc.filter.NoneGrpcBodyFilter;

import java.io.IOException;

/**
 * Converts messages using the standard protobuf converter, like {@linkplain DefaultGrpcPayloadJsonMapper}: too large
 * messages are omitted. Does not filter; that is left to the body filter.
 */

public class JsonFormatGrpcPayloadJsonConverter implements GrpcPayloadJsonConverter {

    private final DefaultGrpcPayloadJsonMapper mapper;

    /**
     * Constructor
     *
     * @param printer                printer
     * @param maxJsonMessageLength   max length of logged JSON message
     * @param maxBinaryMessageLength max size of binary message for attempted conversion
     */

    public JsonFormatGrpcPayloadJsonConverter(JsonFormat.Printer printer, int maxJsonMessageLength, int maxBinaryMessageLength) {
        this.mapper = new DefaultGrpcPayloadJsonMapper(printer, maxJsonMessageLength, maxBinaryMessageLength);
    }

    @Override
    public String convert(MessageOrBuilder message) throws IOException {
        return mapper.map(message, NoneGrpcBodyFilter.getInstance());
    }

    @Override
    public boolean isDeferrable(MessageOrBuilder message) {
        return mapper.isDeferrable(message);
    }
}
