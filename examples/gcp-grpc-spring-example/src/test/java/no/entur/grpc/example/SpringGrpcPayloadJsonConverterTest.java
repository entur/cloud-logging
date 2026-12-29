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
 * Payload converters per method: a custom converter for requests only, JsonFormat, a custom converter and the default converter.
 */
@SpringBootTest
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
		public GrpcServerLoggingFilters payloadConverterLoggingFilters(JsonFormatGrpcPayloadJsonConverter jsonFormat) {
			return GrpcServerLoggingFilters.newBuilder()
					.classicDefaultLogging()
					.requestPayloadConverterForService(GreetingServiceGrpc.SERVICE_NAME, GreetingServiceGrpc.getGreeting1Method(), new MessageFieldConverter("*"))
					.payloadConverterForService(GreetingServiceGrpc.SERVICE_NAME, GreetingServiceGrpc.getSummaryLoggingMethod(), jsonFormat)
					.payloadConverterForService(GreetingServiceGrpc.SERVICE_NAME, GreetingServiceGrpc.getGreeting5Method(), message -> "{\"message\":\"custom\"}")
					.build();
		}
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
