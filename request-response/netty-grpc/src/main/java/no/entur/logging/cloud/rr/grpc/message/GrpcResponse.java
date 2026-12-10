package no.entur.logging.cloud.rr.grpc.message;

import io.grpc.Status;

import java.util.Map;

public class GrpcResponse extends GrpcMessage {

    private final GrpcPayload payload;

    private final int number;

    private final long duration;

    private final Status.Code statusCode;

    /**
     * Constructor
     *
     * @param headers    map with headers, or null
     * @param remote     remote address, or null
     * @param uri        request uri or path
     * @param body       body or null
     * @param origin     remote (i.e. for incoming) or local (i.e. for outgoing)
     * @param number     response number
     * @param statusCode status code
     * @param duration   duration since first call
     */

    public GrpcResponse(Map<String, ?> headers, String remote, String uri, String body, String origin, int number, Status.Code statusCode, long duration) {
        this(headers, remote, uri, body == null ? null : GrpcPayload.of(body), origin, number, statusCode, duration);
    }

    /**
     * Constructor
     *
     * @param headers    map with headers, or null
     * @param remote     remote address, or null
     * @param uri        request uri or path
     * @param body       body or null
     * @param origin     remote (i.e. for incoming) or local (i.e. for outgoing)
     * @param number     response number
     * @param statusCode status code
     * @param duration   duration since first call
     * @param truncated  whether the body was truncated
     */

    public GrpcResponse(Map<String, ?> headers, String remote, String uri, String body, String origin, int number, Status.Code statusCode, long duration, boolean truncated) {
        this(headers, remote, uri, body == null ? null : GrpcPayload.of(body, truncated), origin, number, statusCode, duration);
    }

    /**
     * Create a response with a payload, i.e. a body which might not be mapped to JSON yet.
     *
     * @param headers    map with headers, or null
     * @param remote     remote address, or null
     * @param uri        request uri or path
     * @param payload    payload or null
     * @param origin     remote (i.e. for incoming) or local (i.e. for outgoing)
     * @param number     response number
     * @param statusCode status code
     * @param duration   duration since first call
     * @return response
     */

    public static GrpcResponse of(Map<String, ?> headers, String remote, String uri, GrpcPayload payload, String origin, int number, Status.Code statusCode, long duration) {
        return new GrpcResponse(headers, remote, uri, payload, origin, number, statusCode, duration);
    }

    // private, so that a null body passed to the public constructor is not ambiguous, also from a subclass; see of(..)

    private GrpcResponse(Map<String, ?> headers, String remote, String uri, GrpcPayload payload, String origin, int number, Status.Code statusCode, long duration) {
        super(headers, remote, uri, "response", origin);
        this.payload = payload;
        this.number = number;
        this.statusCode = statusCode;
        this.duration = duration;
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

    public Status.Code getStatusCode() {
        return statusCode;
    }

    public long getDuration() {
        return duration;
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
