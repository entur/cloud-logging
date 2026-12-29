package no.entur.logging.cloud.rr.grpc.mapper;

import com.google.protobuf.AbstractMessage;
import com.google.protobuf.MessageOrBuilder;
import com.google.protobuf.util.JsonFormat;

import java.io.IOException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Converts messages using the standard protobuf converter ({@linkplain JsonFormat}). Too large messages are omitted, i.e. replaced
 * with a short description. Does not filter; that is left to the body filter.
 */

public class JsonFormatGrpcPayloadJsonConverter implements GrpcPayloadJsonConverter {

    private final JsonFormat.Printer printer;
    private Map<Class<?>, Integer> previouslyTooLargeBinaryMessageLengths = new ConcurrentHashMap<>();

    // Max length of logged JSON message
    private final int maxJsonMessageLength;

    // max size of binary payload for attempted deserialize (from binary to JSON)
    private final int maxBinaryMessageLength;

    public JsonFormatGrpcPayloadJsonConverter(JsonFormat.Printer printer, int maxJsonMessageLength, int maxBinaryMessageLength) {
        this.printer = printer;
        this.maxJsonMessageLength = maxJsonMessageLength;
        this.maxBinaryMessageLength = maxBinaryMessageLength;
    }

    @Override
    public String convert(MessageOrBuilder m) throws IOException {
        if (m instanceof AbstractMessage am) {
            int serializedSize = am.getSerializedSize();

            if (isTooLarge(am, serializedSize)) {
                // so it is too big, don't even try to serialize to JSON
                return getTruncatedBinaryMessage(serializedSize);
            }

            // serialize to JSON, check if too big
            StringBuilder builder = new StringBuilder(serializedSize * 4);
            printer.appendTo(m, builder);

            if (builder.length() > maxJsonMessageLength) {
                // whoops, JSON was too large to log
                // adjust max message length to later
                previouslyTooLargeBinaryMessageLengths.put(m.getClass(), serializedSize);

                return getTruncatedJsonMessage(builder);
            }
            return builder.toString();
        }

        String message = printer.print(m);
        if (message.length() > maxJsonMessageLength) {
            return getTruncatedJsonMessage(message);
        }
        return message;
    }

    @Override
    public boolean isDeferrable(MessageOrBuilder m) {
        // too large messages are not mapped to JSON, so map them right away (to a short description) and release them.
        // Messages of unknown size (not AbstractMessage) cannot be bounded, so map those right away too.
        return m instanceof AbstractMessage am && !isTooLarge(am, am.getSerializedSize());
    }

    /**
     * Check whether a message is too large to be logged: either the binary message is too large, or a message of the same
     * type and size was too large as JSON before.
     */

    protected boolean isTooLarge(AbstractMessage m, int serializedSize) {
        if (serializedSize > maxBinaryMessageLength) {
            return true;
        }
        Integer maxPreviouslyTooLargeBinaryMessageLength = previouslyTooLargeBinaryMessageLengths.get(m.getClass());
        return maxPreviouslyTooLargeBinaryMessageLength != null && serializedSize >= maxPreviouslyTooLargeBinaryMessageLength;
    }

    /**
     * Truncate message
     *
     * @param message input message
     * @return truncated message; as raw JSON
     */

    protected String getTruncatedJsonMessage(CharSequence message) {
        return "\"Omitted JSON message size " + message.length() + "\"";
    }

    /**
     * Truncate message
     *
     * @param size size of the discarded message
     * @return truncated message; as raw JSON
     */

    protected String getTruncatedBinaryMessage(int size) {
        return "\"Omitted binary message size " + size + "\"";
    }

}
