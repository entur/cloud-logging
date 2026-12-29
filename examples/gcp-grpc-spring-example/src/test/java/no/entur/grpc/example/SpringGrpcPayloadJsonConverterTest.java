package no.entur.grpc.example;

import com.google.protobuf.MessageOrBuilder;
import no.entur.logging.cloud.api.DevOpsLevel;
import no.entur.logging.cloud.logback.logstash.test.junit.CaptureLogStatements;
import no.entur.logging.cloud.logback.logstash.test.junit.LogStatements;
import no.entur.logging.cloud.rr.grpc.filter.GrpcServerLoggingFilters;
import no.entur.logging.cloud.rr.grpc.mapper.GrpcPayloadJsonConverter;
import no.entur.logging.cloud.rr.grpc.mapper.JsonFormatGrpcPayloadJsonConverter;
import org.entur.grpc.example.GreetingRequest;
import org.entur.grpc.example.GreetingServiceGrpc;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.test.annotation.DirtiesContext;

/**
 * Payload converters per method: a custom converter with a request filter, JsonFormat, a custom converter and the default converter.
 */
@SpringBootTest(properties = "entur.logging.request-response.max-body-size=5000")
@DirtiesContext
@CaptureLogStatements(level = DevOpsLevel.DEBUG, value = {"no.entur", "org.entur"})
public class SpringGrpcPayloadJsonConverterTest extends SpringAbstractGrpcTest {

	/**
	 * Replaces the value of the message field.
	 */

	private static class MessageFieldConverter implements GrpcPayloadJsonConverter {

		private final String replacement;

		private MessageFieldConverter(String replacement) {
			this.replacement = replacement;
		}

		@Override
		public String convert(MessageOrBuilder message) {
			return "{\"message\":\"" + replacement + "\"}";
		}

		@Override
		public boolean isDeferrable(MessageOrBuilder message) {
			return true;
		}
	}

	@TestConfiguration
	static class Config {

		@Bean
		@Primary
		public GrpcServerLoggingFilters payloadConverterLoggingFilters(GrpcServerLoggingFilters.Builder builder, JsonFormatGrpcPayloadJsonConverter jsonFormat) {
			return builder
					.classicDefaultLogging()
					.payloadConverterFactoryForService(GreetingServiceGrpc.SERVICE_NAME, GreetingServiceGrpc.getGreeting1Method(), (definition, maxBodySize) -> definition.isNone() ? jsonFormat : new MessageFieldConverter("*"))
					.requestPayloadFilterForService(GreetingServiceGrpc.SERVICE_NAME, GreetingServiceGrpc.getGreeting1Method(), filter -> filter.withAnonymizeKeys("message"))
					.payloadConverterFactoryForService(GreetingServiceGrpc.SERVICE_NAME, GreetingServiceGrpc.getSummaryLoggingMethod(), (definition, maxBodySize) -> jsonFormat)
					.payloadConverterFactoryForService(GreetingServiceGrpc.SERVICE_NAME, GreetingServiceGrpc.getGreeting5Method(), (definition, maxBodySize) -> message -> "{\"message\":\"" + "custom".repeat(isLarge(message) ? 1_000 : 1) + "\"}")
					.build();
		}
	}

	private static boolean isLarge(MessageOrBuilder message) {
		return message instanceof GreetingRequest request && request.getMessage().equals("large");
	}

	private final GreetingRequest request = GreetingRequest.newBuilder().setMessage("secret").build();

	@Test
	public void testFilteringConverter(LogStatements statements) throws InterruptedException {
		GreetingServiceGrpc.GreetingServiceBlockingStub stub = stub();
		try {
			stub.greeting1(request);
		} finally {
			shutdown(stub);
		}
		assertRequestMessage(statements, "*");

		// only the request body is filtered
		LogStatements http = statements.forLogger("no.entur.logging.cloud");
		http.get(http.size() - 1).assertThatHttpBody().field("message").isEqualTo("Hello");
	}

	@Test
	public void testCustomConverter(LogStatements statements) throws InterruptedException {
		GreetingServiceGrpc.GreetingServiceBlockingStub stub = stub();
		try {
			stub.greeting5(request);
		} finally {
			shutdown(stub);
		}
		assertRequestMessage(statements, "custom");
	}

	@Test
	public void testCustomConverterTooLargeBody(LogStatements statements) throws InterruptedException {
		GreetingServiceGrpc.GreetingServiceBlockingStub stub = stub();
		try {
			stub.greeting5(GreetingRequest.newBuilder().setMessage("large").build());
		} finally {
			shutdown(stub);
		}
		statements.forLogger("no.entur.logging.cloud").get(0).assertThatHttpBody().matches("Omitted JSON message size [0-9]+");
	}

	@Test
	public void testJsonFormatConverter(LogStatements statements) throws InterruptedException {
		GreetingServiceGrpc.GreetingServiceBlockingStub stub = stub();
		try {
			stub.summaryLogging(request);
		} finally {
			shutdown(stub);
		}
		assertRequestMessage(statements, "secret");
	}

	@Test
	public void testDefaultConverter(LogStatements statements) throws InterruptedException {
		GreetingServiceGrpc.GreetingServiceBlockingStub stub = stub();
		try {
			stub.fullLogging(request);
		} finally {
			shutdown(stub);
		}
		assertRequestMessage(statements, "secret");
	}

	private static void assertRequestMessage(LogStatements statements, String message) {
		statements.forLogger("no.entur.logging.cloud").get(0).assertThatHttpBody().field("message").isEqualTo(message);
	}
}
