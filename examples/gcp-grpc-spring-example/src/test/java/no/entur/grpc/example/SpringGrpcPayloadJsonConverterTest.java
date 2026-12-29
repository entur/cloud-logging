package no.entur.grpc.example;

import no.entur.logging.cloud.api.DevOpsLevel;
import no.entur.logging.cloud.logback.logstash.test.junit.CaptureLogStatements;
import no.entur.logging.cloud.logback.logstash.test.junit.LogStatements;
import no.entur.logging.cloud.rr.grpc.filter.GrpcServerLoggingFilters;
import no.entur.logging.cloud.rr.grpc.mapper.JsonFormatGrpcPayloadJsonConverter;
import no.entur.logging.cloud.rr.grpc.mapper.ProtobufJsonWriterGrpcPayloadJsonConverter;
import org.entur.grpc.example.GreetingRequest;
import org.entur.grpc.example.GreetingServiceGrpc;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.test.annotation.DirtiesContext;

/**
 * Payload converters per method: protobuf-to-json (with a payload filter), JsonFormat, a custom converter and the default mapper.
 */
@SpringBootTest
@DirtiesContext
@CaptureLogStatements(level = DevOpsLevel.DEBUG, value = {"no.entur", "org.entur"})
public class SpringGrpcPayloadJsonConverterTest extends SpringAbstractGrpcTest {

	@TestConfiguration
	static class Config {

		@Bean
		@Primary
		public GrpcServerLoggingFilters payloadConverterLoggingFilters(ProtobufJsonWriterGrpcPayloadJsonConverter protobufToJson, JsonFormatGrpcPayloadJsonConverter jsonFormat) {
			return GrpcServerLoggingFilters.newBuilder()
					.classicDefaultLogging()
					.payloadConverterForService(GreetingServiceGrpc.SERVICE_NAME, protobufToJson, GreetingServiceGrpc.getGreeting1Method())
					.payloadFilterForService(GreetingServiceGrpc.SERVICE_NAME, filter -> filter.withAnonymizeKeys("message"), GreetingServiceGrpc.getGreeting1Method())
					.payloadConverterForService(GreetingServiceGrpc.SERVICE_NAME, jsonFormat, GreetingServiceGrpc.getSummaryLoggingMethod())
					.payloadConverterForService(GreetingServiceGrpc.SERVICE_NAME, message -> "{\"message\":\"custom\"}", GreetingServiceGrpc.getGreeting5Method())
					.build();
		}
	}

	private final GreetingRequest request = GreetingRequest.newBuilder().setMessage("secret").build();

	@Test
	public void testProtobufToJsonConverter(LogStatements statements) throws InterruptedException {
		GreetingServiceGrpc.GreetingServiceBlockingStub stub = stub();
		try {
			stub.greeting1(request);
		} finally {
			shutdown(stub);
		}
		assertRequestMessage(statements, "*");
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
	public void testDefaultMapper(LogStatements statements) throws InterruptedException {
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
