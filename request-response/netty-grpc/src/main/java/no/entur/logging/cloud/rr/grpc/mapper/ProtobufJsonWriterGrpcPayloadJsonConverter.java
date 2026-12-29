package no.entur.logging.cloud.rr.grpc.mapper;

import com.google.protobuf.AbstractMessage;
import com.google.protobuf.MessageLite;
import com.google.protobuf.MessageOrBuilder;
import no.entur.logging.cloud.rr.grpc.filter.GrpcPayloadFilter;
import no.entur.protobuf.json.ProtobufJsonWriter;
import tools.jackson.core.JsonGenerator;

import java.io.IOException;

/**
 * Converts messages using protobuf-to-json. Supports filtering, which is applied while writing the JSON.
 * <br><br>
 * Messages larger than the max size of the writer are truncated (as valid JSON) rather than omitted; they are
 * only omitted if not even the first field fits.
 */

public class ProtobufJsonWriterGrpcPayloadJsonConverter implements GrpcPayloadJsonConverter {

    private final ProtobufJsonWriterFactory factory;

    private final ProtobufJsonWriter<MessageOrBuilder, JsonGenerator> writer;

    // max size of binary payload for deferred conversion
    private final int maxDeferredBinaryMessageLength;

    /**
     * Constructor
     *
     * @param factory writer factory
     * @param maxDeferredBinaryMessageLength max binary size of messages for which conversion can be deferred. Larger messages
     *                                       are converted right away, so that they are not retained.
     */

    public ProtobufJsonWriterGrpcPayloadJsonConverter(ProtobufJsonWriterFactory factory, int maxDeferredBinaryMessageLength) {
        this(factory, GrpcPayloadFilter.NONE, maxDeferredBinaryMessageLength);
    }

    protected ProtobufJsonWriterGrpcPayloadJsonConverter(ProtobufJsonWriterFactory factory, GrpcPayloadFilter filter, int maxDeferredBinaryMessageLength) {
        this.factory = factory;
        this.writer = factory.create(filter);
        this.maxDeferredBinaryMessageLength = maxDeferredBinaryMessageLength;
    }

    @Override
    public String convert(MessageOrBuilder message) throws IOException {
        String json = writer.writeAsString(message);
        if (json.length() <= 2 && !message.getAllFields().isEmpty()) {
            // i.e. "{}", the first field did not fit within the max size
            return getOmittedMessage(message);
        }
        return json;
    }

    @Override
    public boolean isFilteringSupported() {
        return true;
    }

    @Override
    public GrpcPayloadJsonConverter withFilter(GrpcPayloadFilter filter) {
        return new ProtobufJsonWriterGrpcPayloadJsonConverter(factory, filter, maxDeferredBinaryMessageLength);
    }

    @Override
    public boolean isDeferrable(MessageOrBuilder message) {
        // the JSON of large messages is truncated, so convert them right away and release them, rather than retaining them.
        // Messages of unknown size (not AbstractMessage) cannot be bounded, so convert those right away too.
        return message instanceof AbstractMessage am && am.getSerializedSize() <= maxDeferredBinaryMessageLength;
    }

    /**
     * Message for when not even the first field fits within the max size.
     *
     * @param m message
     * @return message; as raw JSON
     */

    protected String getOmittedMessage(MessageOrBuilder m) {
        if (m instanceof MessageLite) {
            return "\"Omitted binary message size " + ((MessageLite) m).getSerializedSize() + "\"";
        }
        return "\"Omitted message\"";
    }

}
