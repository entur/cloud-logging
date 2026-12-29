package no.entur.logging.cloud.rr.grpc.filter;

import no.entur.logging.cloud.rr.grpc.mapper.GrpcPayloadJsonConverter;
import no.entur.logging.cloud.rr.grpc.mapper.GrpcPayloadJsonConverterFactory;
import no.entur.logging.cloud.rr.grpc.message.GrpcPayload;
import org.entur.oidc.grpc.test.GreetingRequest;
import org.entur.oidc.grpc.test.GreetingServiceGrpc;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static com.google.common.truth.Truth.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

public class GrpcClientLoggingFiltersTest {

    private final String greeting1 = GreetingServiceGrpc.getGreeting1Method().getBareMethodName();

    @Test
    public void testWithoutPayloadConverter() throws Exception {
        GrpcClientLoggingFilters filters = GrpcClientLoggingFilters.newBuilder()
                .classicDefaultLogging()
                .fullLoggingForService("a", "full")
                .summaryLoggingForService("a", "summary")
                .build();

        assertThat(filters.getFilter("other", "method")).isSameInstanceAs(GrpcLogFilter.REQUEST_RESPONSE);
        assertThat(filters.getFilter("a", "full")).isSameInstanceAs(GrpcLogFilter.FULL);
        assertThat(filters.getFilter("a", "summary")).isSameInstanceAs(GrpcLogFilter.SUMMARY);

        // i.e. the converter of the interceptor
        assertThat(filters.getFilter("a", "full").getRequestPayloadConverter()).isNull();
        assertThat(filters.getFilter("a", "full").getResponsePayloadConverter()).isNull();
    }

    @Test
    public void testPayloadFilters() {
        // uses the provider in GrpcPayloadJsonConverterProvidersTest
        GrpcClientLoggingFilters filters = GrpcClientLoggingFilters.newBuilder()
                .classicDefaultLogging()
                .defaultPayloadFilter(filter -> filter.withAnonymizeKeys("default"))
                .payloadFilterForService("a", filter -> filter.withAnonymizeKeys("service"))
                .payloadFilterForService("a", "method", filter -> filter.withAnonymizeKeys("method"))
                .payloadFilterForService("a", "unfiltered", filter -> { })
                .requestPayloadFilterForService("b", GreetingServiceGrpc.getGreeting1Method(), filter -> filter.withAnonymizeKeys("request"))
                .responsePayloadFilterForService("b", Set.of("x"), filter -> filter.withAnonymizeKeys("response"))
                // independent of the logging mode
                .fullLoggingForService("a", "full")
                .build();

        assertPayloads(filters.getFilter("other", "method"), "service loader[$..default]", "service loader[$..default]");
        assertPayloads(filters.getFilter("a", "other"), "service loader[$..service]", "service loader[$..service]");
        assertPayloads(filters.getFilter("a", "method"), "service loader[$..method]", "service loader[$..method]");
        assertThat(filters.getFilter("a", "unfiltered")).isSameInstanceAs(GrpcLogFilter.REQUEST_RESPONSE);
        assertPayloads(filters.getFilter("b", greeting1), "service loader[$..request]", "service loader[$..default]");
        assertPayloads(filters.getFilter("b", "x"), "service loader[$..default]", "service loader[$..response]");

        assertThat(filters.getFilter("a", "full").isConnect()).isTrue();
        assertPayloads(filters.getFilter("a", "full"), "service loader[$..service]", "service loader[$..service]");
    }

    @Test
    public void testPayloadConverterFactories() {
        GrpcClientLoggingFilters filters = GrpcClientLoggingFilters.newBuilder()
                .classicDefaultLogging()
                .defaultPayloadConverterFactory(describe("default"))
                .payloadConverterFactoryForService("a", describe("service"))
                .payloadConverterFactoryForService("a", "method", describe("method"))
                .payloadConverterFactoryForService("b", GreetingServiceGrpc.getGreeting1Method(), describe("greeting1"))
                .payloadConverterFactoryForService("b", Set.of("x"), describe("x"))
                // order does not matter
                .requestPayloadFilterForService("a", filter -> filter.withPruneKeys("message"))
                .build();

        assertPayloads(filters.getFilter("other", "method"), "default[]", "default[]");
        assertPayloads(filters.getFilter("a", "other"), "service[$..message]", "service[]");
        assertPayloads(filters.getFilter("a", "method"), "method[$..message]", "method[]");
        assertPayloads(filters.getFilter("b", greeting1), "greeting1[]", "greeting1[]");
        assertPayloads(filters.getFilter("b", "x"), "x[]", "x[]");
    }

    @Test
    public void testRequestAndResponsePayloadConverterFactories() {
        GrpcClientLoggingFilters filters = GrpcClientLoggingFilters.newBuilder()
                .classicDefaultLogging()
                .defaultRequestPayloadConverterFactory(describe("default request"))
                .defaultResponsePayloadConverterFactory(describe("default response"))
                .requestPayloadConverterFactoryForService("a", describe("service request"))
                .responsePayloadConverterFactoryForService("a", "method", describe("method response"))
                .requestPayloadConverterFactoryForService("b", GreetingServiceGrpc.getGreeting1Method(), describe("greeting1 request"))
                .responsePayloadConverterFactoryForService("b", Set.of("x"), describe("x response"))
                // replaces one of them
                .payloadConverterFactoryForService("c", describe("both"))
                .responsePayloadConverterFactoryForService("c", describe("service response"))
                .build();

        assertPayloads(filters.getFilter("other", "method"), "default request[]", "default response[]");
        assertPayloads(filters.getFilter("a", "other"), "service request[]", "default response[]");
        assertPayloads(filters.getFilter("a", "method"), "service request[]", "method response[]");
        assertPayloads(filters.getFilter("b", greeting1), "greeting1 request[]", "default response[]");
        assertPayloads(filters.getFilter("b", "x"), "default request[]", "x response[]");
        assertPayloads(filters.getFilter("c", "method"), "both[]", "service response[]");
    }

    @Test
    public void testRequestPayloadConverterFactoryDoesNotAffectResponses() {
        GrpcClientLoggingFilters filters = GrpcClientLoggingFilters.newBuilder()
                .classicDefaultLogging()
                .requestPayloadConverterFactoryForService("a", "method", describe("request"))
                .build();

        GrpcLogFilter filter = filters.getFilter("a", "method");
        assertThat(getBody(filter.getRequestPayloadConverter())).isEqualTo("request[]");
        // i.e. the converter of the interceptor
        assertThat(filter.getResponsePayloadConverter()).isNull();
    }

    @Test
    public void testConvertersAreShared() {
        GrpcClientLoggingFilters filters = GrpcClientLoggingFilters.newBuilder()
                .classicDefaultLogging()
                .payloadFilterForService("a", filter -> filter.withAnonymizeKeys("message"))
                .payloadFilterForService("b", "method", filter -> filter.withAnonymizeKeys("message"))
                .build();

        GrpcPayloadJsonConverter converter = filters.getFilter("a", "method").getRequestPayloadConverter();
        assertThat(filters.getFilter("a", "method").getResponsePayloadConverter()).isSameInstanceAs(converter);
        assertThat(filters.getFilter("b", "method").getRequestPayloadConverter()).isSameInstanceAs(converter);
    }

    @Test
    public void testMaxBodySize() {
        GrpcClientLoggingFilters.Builder builder = GrpcClientLoggingFilters.newBuilder()
                .classicDefaultLogging()
                .defaultPayloadConverterFactory(definition -> message -> "\"max " + definition.getMaxBodySize() + "\"")
                .payloadConverterFactoryForService("a", definition -> message -> "x".repeat(definition.getMaxBodySize() + 1))
                .requestPayloadFilterForService("b", filter -> filter.withMaxBodySize(50))
                .responsePayloadFilterForService("b", filter -> filter.withMaxBodySize(1000))
                .requestPayloadFilterForService("a", "small", filter -> filter.withMaxBodySize(50));

        GrpcLogFilter filter = builder.build().getFilter("other", "method");
        assertPayloads(filter, "\"max 204800\"", "\"max 204800\"");

        GrpcClientLoggingFilters filters = builder.maxBodySize(100).build();
        assertPayloads(filters.getFilter("other", "method"), "\"max 100\"", "\"max 100\"");
        // regardless of the converter
        assertPayloads(filters.getFilter("a", "method"), "\"Omitted JSON message size 101\"", "\"Omitted JSON message size 101\"");

        assertPayloads(filters.getFilter("a", "small"), "\"Omitted JSON message size 51\"", "\"Omitted JSON message size 101\"");
        // filters can only decrease the size
        assertPayloads(filters.getFilter("b", "method"), "\"max 50\"", "\"max 100\"");

        assertThrows(IllegalArgumentException.class, () -> builder.maxBodySize(-1));
    }

    @Test
    public void testUnsupportedPayloadFilterFailsOnBuild() {
        GrpcClientLoggingFilters.Builder builder = GrpcClientLoggingFilters.newBuilder()
                .classicDefaultLogging()
                .responsePayloadFilterForService("a", "method", filter -> filter.withPruneKeys("message"));

        assertThrows(IllegalStateException.class, builder::build);

        // bodies which are not logged do not have to be filtered
        builder.noLoggingForService("a", "method").build();

        // the factory is responsible for the filtering
        builder.classicLoggingForService("a", "method").payloadConverterFactoryForService("a", describe("factory")).build();
    }

    @Test
    public void testPayloadConverterFactoryIsRequired() {
        GrpcClientLoggingFilters.Builder builder = GrpcClientLoggingFilters.newBuilder().classicDefaultLogging();

        assertThrows(NullPointerException.class, () -> builder.defaultPayloadConverterFactory(null));
        assertThrows(NullPointerException.class, () -> builder.payloadConverterFactoryForService("a", "method", null));
        assertThrows(NullPointerException.class, () -> builder.defaultRequestPayloadConverterFactory(null));
        assertThrows(NullPointerException.class, () -> builder.defaultResponsePayloadConverterFactory(null));
        assertThrows(NullPointerException.class, () -> builder.requestPayloadConverterFactoryForService("a", "method", null));
        assertThrows(NullPointerException.class, () -> builder.responsePayloadConverterFactoryForService("a", "method", null));

        builder.defaultPayloadConverterFactory(definition -> null);
        assertThrows(NullPointerException.class, builder::build);
    }

    private static GrpcPayloadJsonConverterFactory describe(String name) {
        return definition -> message -> name + definition.getPrunePaths();
    }

    private static void assertPayloads(GrpcLogFilter filter, String request, String response) {
        assertThat(getBody(filter.getRequestPayloadConverter())).isEqualTo(request);
        assertThat(getBody(filter.getResponsePayloadConverter())).isEqualTo(response);
    }

    private static String getBody(GrpcPayloadJsonConverter converter) {
        return new GrpcPayload(GreetingRequest.getDefaultInstance(), converter).getBody();
    }
}
