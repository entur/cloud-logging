package no.entur.logging.cloud.rr.grpc.message;

import com.google.protobuf.InvalidProtocolBufferException;
import com.google.protobuf.Message;
import com.google.protobuf.MessageOrBuilder;
import no.entur.logging.cloud.rr.grpc.filter.GrpcBodyFilter;
import no.entur.logging.cloud.rr.grpc.filter.GrpcPayloadFilter;
import no.entur.logging.cloud.rr.grpc.mapper.GrpcPayloadJson;
import no.entur.logging.cloud.rr.grpc.mapper.GrpcPayloadJsonMapper;
import tools.jackson.core.io.JsonStringEncoder;

/**
 * Message body, mapped to JSON at most once. Mapping can be deferred until the body is actually logged,
 * for example so that on-demand logging does not map messages for log statements which are discarded.
 * <br><br>
 * Deferred mapping holds on to the protobuf message, and might map it on another thread: by default the thread which
 * prepares the log statement for writing (see {@linkplain #prepareForWrite()}), e.g. the thread which flushes an on-demand
 * logging scope, or, if mapping is deferred to the encoder, the thread which encodes the log statement, e.g. an async
 * appender's worker thread. This is safe because:
 * <ul>
 *     <li>generated protobuf messages are immutable, "just like a Java String", see
 *     <a href="https://protobuf.dev/reference/java/java-generated/#message">Java Generated Code Guide: Messages</a> and
 *     <a href="https://protobuf.dev/getting-started/javatutorial/">Protocol Buffer Basics: Java</a> (Builders vs. Messages)</li>
 *     <li>gRPC's protobuf marshaller relies on this ("Returning provided object is safe since protobufs are immutable"), and
 *     received messages do not refer to the marshaller's reused read buffer (no aliasing), see
 *     <a href="https://github.com/grpc/grpc-java/blob/master/protobuf-lite/src/main/java/io/grpc/protobuf/lite/ProtoLiteUtils.java">ProtoLiteUtils</a></li>
 *     <li>the mapped body is published via volatile fields</li>
 * </ul>
 * Builders are not thread-safe (see the guide's <a href="https://protobuf.dev/reference/java/java-generated/#builders">Builders</a> section),
 * so a builder is snapshot (as an immutable message) when the payload is created; later changes to the builder are not reflected.
 * <br><br>
 * The reference to the protobuf message is released once the message has been mapped (also if mapping failed), so that
 * the (possibly large) message does not stay in memory for as long as the payload.
 */

public class GrpcPayload {

    /**
     * Max length of the exception message included in the body when mapping fails.
     */

    protected static final int MAX_FAILURE_DESCRIPTION_LENGTH = 256;

    /**
     * Create an already mapped payload.
     *
     * @param body body as raw JSON, or null
     * @return payload
     */

    public static GrpcPayload of(String body) {
        return new GrpcPayload(body, false);
    }

    /**
     * Create an already mapped payload.
     *
     * @param json body as raw JSON, and whether it was truncated
     * @return payload
     */

    public static GrpcPayload of(GrpcPayloadJson json) {
        return new GrpcPayload(json.getJson(), json.isTruncated());
    }

    /**
     * Create an already mapped payload.
     *
     * @param body body as raw JSON, or null
     * @param truncated whether the body was truncated
     * @return payload
     */

    public static GrpcPayload of(String body, boolean truncated) {
        return new GrpcPayload(body, truncated);
    }

    protected volatile MessageOrBuilder message;
    protected final GrpcPayloadFilter payloadFilter;
    protected final GrpcBodyFilter filter;
    protected final GrpcPayloadJsonMapper mapper;
    protected final boolean deferToEncoder;

    protected volatile boolean mapped;
    protected volatile String body;
    protected volatile boolean truncated;

    /**
     * Constructor; the message is mapped by {@linkplain #prepareForWrite()}, or when first read, whichever comes first.
     *
     * @param message message
     * @param filter body filter
     * @param mapper message to JSON mapper
     */

    public GrpcPayload(MessageOrBuilder message, GrpcBodyFilter filter, GrpcPayloadJsonMapper mapper) {
        this(message, filter, mapper, false);
    }

    /**
     * Constructor
     *
     * @param message message
     * @param filter body filter
     * @param mapper message to JSON mapper
     * @param deferToEncoder true if mapping should be left to whatever reads the body first (normally the encoder, when
     *                       the log statement is encoded), false if the message should be mapped by {@linkplain #prepareForWrite()}.
     */

    public GrpcPayload(MessageOrBuilder message, GrpcBodyFilter filter, GrpcPayloadJsonMapper mapper, boolean deferToEncoder) {
        this(message, GrpcPayloadFilter.NONE, filter, mapper, deferToEncoder);
    }

    /**
     * Constructor
     *
     * @param message message
     * @param payloadFilter filter applied while writing the message as JSON
     * @param filter body filter
     * @param mapper message to JSON mapper
     * @param deferToEncoder true if mapping should be left to whatever reads the body first (normally the encoder, when
     *                       the log statement is encoded), false if the message should be mapped by {@linkplain #prepareForWrite()}.
     */

    public GrpcPayload(MessageOrBuilder message, GrpcPayloadFilter payloadFilter, GrpcBodyFilter filter, GrpcPayloadJsonMapper mapper, boolean deferToEncoder) {
        // builders are mutable and not thread-safe, so take an immutable snapshot
        this.message = message instanceof Message.Builder builder ? builder.buildPartial() : message;
        this.payloadFilter = payloadFilter;
        this.filter = filter;
        this.mapper = mapper;
        this.deferToEncoder = deferToEncoder;
    }

    protected GrpcPayload(String body, boolean truncated) {
        this.message = null;
        this.payloadFilter = null;
        this.filter = null;
        this.mapper = null;
        this.deferToEncoder = false;
        this.body = body;
        this.truncated = truncated;
        this.mapped = true;
    }

    /**
     * Map the message to JSON, if not already mapped.
     *
     * @throws InvalidProtocolBufferException if the message could not be mapped; the body is then null.
     */

    public void map() throws InvalidProtocolBufferException {
        map(false);
    }

    /**
     * Get the body, mapping the message to JSON if not already mapped.
     * <br>
     * Mapping failures are not logged, as this method might be invoked by the logging framework itself.
     * Instead, the body describes the failure (with the exception message cut to {@value #MAX_FAILURE_DESCRIPTION_LENGTH} characters).
     *
     * @return body as raw JSON, or null
     */

    public String getBody() {
        try {
            map(true);
        } catch (InvalidProtocolBufferException e) {
            // unreachable: failures are described by the body
            throw new IllegalStateException(e);
        }
        return body;
    }

    /**
     * Whether the body was truncated, mapping the message to JSON if not already mapped.
     *
     * @return true if the body was truncated, i.e. because of max size
     */

    public boolean isTruncated() {
        getBody();
        return truncated;
    }

    private void map(boolean describeFailure) throws InvalidProtocolBufferException {
        if (!mapped) {
            synchronized (this) {
                if (!mapped) {
                    try {
                        GrpcPayloadJson json = mapper.map(message, payloadFilter, filter);
                        truncated = json.isTruncated();
                        body = json.getJson();
                    } catch (Throwable e) {
                        if (!describeFailure) {
                            throw e;
                        }
                        // set the body before publishing it as mapped
                        body = getUnableToMapMessage(e);
                    } finally {
                        mapped = true;
                        message = null;
                    }
                }
            }
        }
    }

    /**
     * Prepare for the log statement being written: unless mapping is deferred to the encoder, map the message now
     * (on the calling thread), so that the thread which encodes the log statement does not have to.
     * Does nothing if the message has already been mapped.
     * <br>
     * Mapping failures are not logged, see {@linkplain #getBody()}.
     */

    public void prepareForWrite() {
        if (!deferToEncoder) {
            getBody();
        }
    }

    /**
     * Whether mapping is deferred to the encoder.
     *
     * @return true if the message is mapped when first read (normally when the log statement is encoded), false if mapped by {@linkplain #prepareForWrite()}.
     */

    public boolean isDeferredToEncoder() {
        return deferToEncoder;
    }

    public boolean isMapped() {
        return mapped;
    }

    /**
     * Get the message
     *
     * @return the protobuf message, or null if it has been mapped (the reference is then released) or if created from an already mapped body.
     */

    public MessageOrBuilder getMessage() {
        return message;
    }

    protected String getUnableToMapMessage(Throwable e) {
        // the mapper's size checks do not cover this description, so keep it short
        String description = e.getMessage();
        if (description == null) {
            description = e.getClass().getName();
        } else if (description.length() > MAX_FAILURE_DESCRIPTION_LENGTH) {
            int end = MAX_FAILURE_DESCRIPTION_LENGTH;
            if (Character.isHighSurrogate(description.charAt(end - 1))) {
                // do not split a surrogate pair
                end--;
            }
            description = description.substring(0, end) + "...";
        }
        StringBuilder builder = new StringBuilder(64 + description.length());
        builder.append('"');
        JsonStringEncoder.getInstance().quoteAsString("Unable to format message: " + description, builder);
        builder.append('"');
        return builder.toString();
    }
}
