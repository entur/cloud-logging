package no.entur.logging.cloud.rr.grpc;

import com.google.protobuf.MessageOrBuilder;
import io.grpc.ManagedChannel;
import io.grpc.Server;
import io.grpc.ServerInterceptors;
import io.grpc.inprocess.InProcessChannelBuilder;
import io.grpc.inprocess.InProcessServerBuilder;
import no.entur.logging.cloud.rr.grpc.filter.GrpcClientLoggingFilters;
import no.entur.logging.cloud.rr.grpc.filter.GrpcServerLoggingFilters;
import no.entur.logging.cloud.rr.grpc.mapper.DefaultMetadataJsonMapper;
import no.entur.logging.cloud.rr.grpc.mapper.GrpcMetadataJsonMapper;
import no.entur.logging.cloud.rr.grpc.mapper.GrpcPayloadJsonConverter;
import no.entur.logging.cloud.rr.grpc.mapper.GrpcPayloadJsonConverterFactory;
import no.entur.logging.cloud.rr.grpc.mapper.JsonPrinterFactory;
import no.entur.logging.cloud.rr.grpc.mapper.JsonPrinterStatusMapper;
import no.entur.logging.cloud.rr.grpc.mapper.TypeRegistryFactory;
import no.entur.logging.cloud.rr.grpc.message.GrpcConnect;
import no.entur.logging.cloud.rr.grpc.message.GrpcDisconnect;
import no.entur.logging.cloud.rr.grpc.message.GrpcRequest;
import no.entur.logging.cloud.rr.grpc.message.GrpcResponse;
import org.entur.oidc.grpc.test.GreetingRequest;
import org.entur.oidc.grpc.test.GreetingServiceGrpc;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.HashMap;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.stream.Collectors;

import static com.google.common.truth.Truth.assertThat;

/**
 * Payload filters and converter factories per method, for both the server and the client interceptor.
 */

public class GrpcPayloadConverterLoggingTest {

    private static class CapturingGrpcSink implements GrpcSink {

        private final List<GrpcRequest> requests = new CopyOnWriteArrayList<>();
        private final List<GrpcResponse> responses = new CopyOnWriteArrayList<>();

        @Override
        public boolean isActive() {
            return true;
        }

        @Override
        public void disconnectMessage(GrpcConnect connectMessage, GrpcDisconnect message) {
        }

        @Override
        public void connectMessage(GrpcConnect remote) {
        }

        @Override
        public void responseMessage(GrpcResponse message) {
            responses.add(message);
        }

        @Override
        public void requestMessage(GrpcRequest message) {
            requests.add(message);
        }

        List<String> requestBodies() {
            return requests.stream().map(GrpcRequest::getBody).collect(Collectors.toList());
        }

        List<String> responseBodies() {
            return responses.stream().map(GrpcResponse::getBody).collect(Collectors.toList());
        }
    }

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

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    public void testRequestAndResponsePayloadConverterPerMethod(boolean deferredBodyMapping) throws Exception {
        // greeting1 uses its own converters, and the other methods the converter of the interceptors, which returns too large bodies
        GrpcPayloadJsonConverter defaultConverter = message -> "\"" + "x".repeat(100) + "\"";
        GrpcPayloadJsonConverterFactory factory = definition -> new MessageFieldConverter(definition.getPrunePaths().isEmpty() ? "*" : "[removed]");
        GrpcMetadataJsonMapper metadataJsonMapper = new DefaultMetadataJsonMapper(new JsonPrinterStatusMapper(JsonPrinterFactory.createPrinter(false, TypeRegistryFactory.createDefaultTypeRegistry())), new HashMap<>());


        CapturingGrpcSink serverSink = new CapturingGrpcSink();
        GrpcLoggingServerInterceptor serverInterceptor = GrpcLoggingServerInterceptor.newBuilder()
                .withPayloadConverter(defaultConverter)
                .withMetadataJsonMapper(metadataJsonMapper)
                .withSink(serverSink)
                .withDeferredBodyMapping(deferredBodyMapping)
                .withMaxBodySize(100)
                .withFilters(GrpcServerLoggingFilters.newBuilder()
                        .classicDefaultLogging()
                        .payloadConverterFactoryForService(GreetingServiceGrpc.SERVICE_NAME, GreetingServiceGrpc.getGreeting1Method(), factory)
                        .requestPayloadFilterForService(GreetingServiceGrpc.SERVICE_NAME, GreetingServiceGrpc.getGreeting1Method(), filter -> filter.withAnonymizeKeys("message"))
                        .responsePayloadFilterForService(GreetingServiceGrpc.SERVICE_NAME, GreetingServiceGrpc.getGreeting1Method(), filter -> filter.withPruneKeys("message"))
                        .build())
                .build();

        CapturingGrpcSink clientSink = new CapturingGrpcSink();
        GrpcLoggingClientInterceptor clientInterceptor = GrpcLoggingClientInterceptor.newBuilder()
                .withPayloadConverter(defaultConverter)
                .withMetadataJsonMapper(metadataJsonMapper)
                .withSink(clientSink)
                .withDeferredBodyMapping(deferredBodyMapping)
                .withMaxBodySize(100)
                .withFilters(GrpcClientLoggingFilters.newBuilder()
                        .classicDefaultLogging()
                        .payloadConverterFactoryForService(GreetingServiceGrpc.SERVICE_NAME, GreetingServiceGrpc.getGreeting1Method(), factory)
                        .requestPayloadFilterForService(GreetingServiceGrpc.SERVICE_NAME, GreetingServiceGrpc.getGreeting1Method(), filter -> filter.withPruneKeys("message"))
                        .responsePayloadFilterForService(GreetingServiceGrpc.SERVICE_NAME, GreetingServiceGrpc.getGreeting1Method(), filter -> filter.withAnonymizeKeys("message"))
                        .build())
                .build();

        String serverName = InProcessServerBuilder.generateName();
        Server server = InProcessServerBuilder.forName(serverName)
                .directExecutor()
                .addService(ServerInterceptors.intercept(new GreetingController(), serverInterceptor))
                .build()
                .start();
        ManagedChannel channel = InProcessChannelBuilder.forName(serverName)
                .directExecutor()
                .intercept(clientInterceptor)
                .build();
        try {
            GreetingServiceGrpc.GreetingServiceBlockingStub stub = GreetingServiceGrpc.newBlockingStub(channel);

            GreetingRequest request = GreetingRequest.newBuilder().setMessage("secret").build();

            assertThat(stub.greeting1(request).getMessage()).isEqualTo("Hello");
            assertThat(stub.greeting5(request).getMessage()).isEqualTo("Hello");
        } finally {
            channel.shutdownNow();
            server.shutdownNow();
        }

        // greeting1 is deferred until the body is read below
        assertThat(serverSink.requests.get(0).getPayload().isMapped()).isEqualTo(!deferredBodyMapping);
        assertThat(serverSink.responses.get(0).getPayload().isMapped()).isEqualTo(!deferredBodyMapping);
        assertThat(clientSink.requests.get(0).getPayload().isMapped()).isEqualTo(!deferredBodyMapping);
        assertThat(clientSink.responses.get(0).getPayload().isMapped()).isEqualTo(!deferredBodyMapping);

        assertThat(serverSink.requestBodies()).containsExactly("{\"message\":\"*\"}", "\"Omitted JSON message size 102\"").inOrder();
        assertThat(serverSink.responseBodies().get(0)).isEqualTo("{\"message\":\"[removed]\"}");
        assertThat(serverSink.responseBodies().get(1)).isEqualTo("\"Omitted JSON message size 102\"");

        assertThat(clientSink.requestBodies()).containsExactly("{\"message\":\"[removed]\"}", "\"Omitted JSON message size 102\"").inOrder();
        assertThat(clientSink.responseBodies().get(0)).isEqualTo("{\"message\":\"*\"}");
        assertThat(clientSink.responseBodies().get(1)).isEqualTo("\"Omitted JSON message size 102\"");
    }
}
