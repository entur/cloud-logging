package no.entur.logging.cloud.rr.grpc.message;

import java.util.Map;

public class GrpcRequest extends GrpcMessage {

    private final GrpcPayload payload;

    private final int number;

    private final long timeRemainingUntilDeadlineInMilliseconds;

    /**
     * Constructor
     *
     * @param headers map with headers, or null
     * @param remote  remote address, or null
     * @param uri     request uri or path
     * @param body    body or null
     * @param origin  remote (i.e. for incoming) or local (i.e. for outgoing)
     * @param number request number
     * @param timeRemainingUntilDeadlineInMilliseconds remaining time before deadline in milliseconds, or -1 if not available
     */

    public GrpcRequest(Map<String, ?> headers, String remote, String uri, String body, String origin, int number, long timeRemainingUntilDeadlineInMilliseconds) {
        this(headers, remote, uri, body == null ? null : GrpcPayload.of(body), origin, number, timeRemainingUntilDeadlineInMilliseconds);
    }

    /**
     * Constructor
     *
     * @param headers map with headers, or null
     * @param remote  remote address, or null
     * @param uri     request uri or path
     * @param body    body or null
     * @param origin  remote (i.e. for incoming) or local (i.e. for outgoing)
     * @param number request number
     * @param timeRemainingUntilDeadlineInMilliseconds remaining time before deadline in milliseconds, or -1 if not available
     * @param truncated whether the body was truncated
     */

    public GrpcRequest(Map<String, ?> headers, String remote, String uri, String body, String origin, int number, long timeRemainingUntilDeadlineInMilliseconds, boolean truncated) {
        this(headers, remote, uri, body == null ? null : GrpcPayload.of(body, truncated), origin, number, timeRemainingUntilDeadlineInMilliseconds);
    }

    /**
     * Create a request with a payload, i.e. a body which might not be mapped to JSON yet.
     *
     * @param headers map with headers, or null
     * @param remote  remote address, or null
     * @param uri     request uri or path
     * @param payload payload or null
     * @param origin  remote (i.e. for incoming) or local (i.e. for outgoing)
     * @param number request number
     * @param timeRemainingUntilDeadlineInMilliseconds remaining time before deadline in milliseconds, or -1 if not available
     * @return request
     */

    public static GrpcRequest of(Map<String, ?> headers, String remote, String uri, GrpcPayload payload, String origin, int number, long timeRemainingUntilDeadlineInMilliseconds) {
        return new GrpcRequest(headers, remote, uri, payload, origin, number, timeRemainingUntilDeadlineInMilliseconds);
    }

    // private, so that a null body passed to the public constructor is not ambiguous, also from a subclass; see of(..)

    private GrpcRequest(Map<String, ?> headers, String remote, String uri, GrpcPayload payload, String origin, int number, long timeRemainingUntilDeadlineInMilliseconds) {
        super(headers, remote, uri, "request", origin);
        this.payload = payload;
        this.number = number;
        this.timeRemainingUntilDeadlineInMilliseconds = timeRemainingUntilDeadlineInMilliseconds;
    }

    /**
     * Get the body, mapping it to JSON if not already mapped.
     *
     * @return body as raw JSON, or null
     */

    public String getBody() {
        if (payload == null) {
            return null;
        }
        return payload.getBody();
    }

    /**
     * Get the payload.
     *
     * @return the payload, or null (then there is no body)
     */

    public GrpcPayload getPayload() {
        return payload;
    }

    public int getNumber() {
        return number;
    }

    public long getTimeRemainingUntilDeadlineInMilliseconds() {
        return timeRemainingUntilDeadlineInMilliseconds;
    }

    /**
     * Whether the body was truncated, mapping it to JSON if not already mapped.
     *
     * @return true if the body was truncated, i.e. because of max size
     */

    public boolean isTruncated() {
        return payload != null && payload.isTruncated();
    }
}
