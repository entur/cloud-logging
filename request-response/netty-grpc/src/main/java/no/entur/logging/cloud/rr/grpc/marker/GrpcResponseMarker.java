package no.entur.logging.cloud.rr.grpc.marker;

import tools.jackson.core.JsonGenerator;
import no.entur.logging.cloud.rr.grpc.message.GrpcPayload;
import no.entur.logging.cloud.rr.grpc.message.GrpcResponse;

import java.io.IOException;

public class GrpcResponseMarker extends GrpcConnectionMarker<GrpcResponse> {

	private static final long serialVersionUID = 1L;

	public GrpcResponseMarker(GrpcResponse message) {
		super(GrpcResponseMarker.class.getName(), message);
	}

	/**
	 * Called when the log statement is going to be written. Subclasses which implement the on-demand logging appender's
	 * {@code LoggingScopePostProcessing} get this called, as it has the same signature.
	 */

	public void performPostProcessing() {
		// the log statement is going to be written; map the body now (on the thread which logs or flushes it),
		// unless mapping is deferred to the encoder
		GrpcPayload payload = message.getPayload();
		if(payload != null) {
			payload.prepareForWrite();
		}
	}

	@Override
	protected void writeFields(JsonGenerator generator) {
		generator.writeName("status");
		generator.writeNumber(message.getStatusCode().value());

		super.writeFields(generator);

		String body = message.getBody();
		if (body != null) {
			writeBodyField(generator, body);
		}
	}

	protected void writeBodyField(JsonGenerator generator, String body) {
		generator.writeName("body");
		generator.writeRawValue(body);
	}

	// make spotbugs happy
	@Override
	public boolean equals(Object obj) {
		return super.equals(obj);
	}
	
	@Override
	public int hashCode() {
		return super.hashCode();
	}
}
