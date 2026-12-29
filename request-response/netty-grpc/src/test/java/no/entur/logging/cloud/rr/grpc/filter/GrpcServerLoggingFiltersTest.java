package no.entur.logging.cloud.rr.grpc.filter;

import no.entur.logging.cloud.rr.grpc.mapper.GrpcPayloadJsonConverter;
import no.entur.logging.cloud.rr.grpc.message.GrpcPayload;
import org.entur.oidc.grpc.test.GreetingRequest;
import org.entur.oidc.grpc.test.GreetingServiceGrpc;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static com.google.common.truth.Truth.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

public class GrpcServerLoggingFiltersTest {

    private final String greeting1 = GreetingServiceGrpc.getGreeting1Method().getBareMethodName();

    @Test
    public void testWithoutPayloadConverter() throws Exception {
        GrpcServerLoggingFilters filters = GrpcServerLoggingFilters.newBuilder()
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
    public void testPayloadConverterPerServiceAndMethod() throws Exception {
        GrpcServerLoggingFilters.Builder builder = GrpcServerLoggingFilters.newBuilder()
                .classicDefaultLogging()
                .payloadConverterForService("a", message -> "service")
                .payloadConverterForService("a", "method", message -> "method")
                .payloadConverterForService("b", GreetingServiceGrpc.getGreeting1Method(), message -> "greeting1");

        GrpcServerLoggingFilters filters = builder.build();
        assertPayloads(filters.getFilter("a", "other"), "service", "service");
        assertPayloads(filters.getFilter("a", "method"), "method", "method");
        assertPayloads(filters.getFilter("b", greeting1), "greeting1", "greeting1");
        assertThat(filters.getFilter("b", "other").getRequestPayloadConverter()).isNull();
        assertThat(filters.getFilter("other", "method").getRequestPayloadConverter()).isNull();

        filters = builder.defaultPayloadConverter(message -> "default").build();
        assertPayloads(filters.getFilter("a", "other"), "service", "service");
        assertPayloads(filters.getFilter("b", "other"), "default", "default");
        assertPayloads(filters.getFilter("other", "method"), "default", "default");
    }

    @Test
    public void testPayloadConvertersAreIndependentOfLogging() {
        GrpcPayloadJsonConverter converter = message -> "service";

        GrpcServerLoggingFilters filters = GrpcServerLoggingFilters.newBuilder()
                .classicDefaultLogging()
                .fullLoggingForService("a", "full")
                .payloadConverterForService("a", converter)
                .build();

        assertThat(filters.getFilter("a", "full").isConnect()).isTrue();
        assertPayloads(filters.getFilter("a", "full"), "service", "service");

        assertThat(filters.getFilter("a", "other").isConnect()).isFalse();
        assertPayloads(filters.getFilter("a", "other"), "service", "service");
    }

    @Test
    public void testRequestAndResponsePayloadConvertersAreIndependent() {
        GrpcServerLoggingFilters filters = GrpcServerLoggingFilters.newBuilder()
                .classicDefaultLogging()
                .defaultRequestPayloadConverter(message -> "default request")
                .defaultResponsePayloadConverter(message -> "default response")
                .requestPayloadConverterForService("a", message -> "a request")
                .responsePayloadConverterForService("a", "method", message -> "a method response")
                .responsePayloadConverterForService("b", message -> "b response")
                .requestPayloadConverterForService("b", GreetingServiceGrpc.getGreeting1Method(), message -> "b greeting1 request")
                .payloadConverterForService("b", Set.of("x", "y"), message -> "b both")
                .build();

        assertPayloads(filters.getFilter("other", "method"), "default request", "default response");
        assertPayloads(filters.getFilter("a", "other"), "a request", "default response");
        assertPayloads(filters.getFilter("a", "method"), "a request", "a method response");
        assertPayloads(filters.getFilter("b", "other"), "default request", "b response");
        assertPayloads(filters.getFilter("b", greeting1), "b greeting1 request", "b response");
        assertPayloads(filters.getFilter("b", "x"), "b both", "b both");
        assertPayloads(filters.getFilter("b", "y"), "b both", "b both");
    }

    @Test
    public void testRequestPayloadConverterOnly() {
        GrpcLogFilter filter = GrpcServerLoggingFilters.newBuilder()
                .classicDefaultLogging()
                .requestPayloadConverterForService("a", message -> "request")
                .build()
                .getFilter("a", "method");

        assertThat(getBody(filter.getRequestPayloadConverter())).isEqualTo("request");
        // i.e. the converter of the interceptor
        assertThat(filter.getResponsePayloadConverter()).isNull();
    }

    @Test
    public void testPayloadFilters() {
        // uses the provider in GrpcPayloadJsonConverterProvidersTest
        GrpcServerLoggingFilters filters = GrpcServerLoggingFilters.newBuilder()
                .classicDefaultLogging()
                .defaultPayloadFilter(filter -> filter.withAnonymizeKeys("default"))
                .payloadFilterForService("a", filter -> filter.withAnonymizeKeys("service"))
                .payloadFilterForService("a", "method", filter -> filter.withAnonymizeKeys("method"))
                .requestPayloadFilterForService("b", GreetingServiceGrpc.getGreeting1Method(), filter -> filter.withAnonymizeKeys("request"))
                .responsePayloadFilterForService("b", Set.of("x"), filter -> filter.withAnonymizeKeys("response"))
                .payloadConverterForService("a", "converter", message -> "converter")
                .build();

        assertPayloads(filters.getFilter("other", "method"), "service loader[$..default]", "service loader[$..default]");
        assertPayloads(filters.getFilter("a", "other"), "service loader[$..service]", "service loader[$..service]");
        assertPayloads(filters.getFilter("a", "method"), "service loader[$..method]", "service loader[$..method]");
        assertPayloads(filters.getFilter("a", "converter"), "converter", "converter");
        assertPayloads(filters.getFilter("b", greeting1), "service loader[$..request]", "service loader[$..default]");
        assertPayloads(filters.getFilter("b", "x"), "service loader[$..default]", "service loader[$..response]");
    }

    @Test
    public void testUnsupportedPayloadFilterFails() {
        GrpcServerLoggingFilters.Builder builder = GrpcServerLoggingFilters.newBuilder().classicDefaultLogging();

        assertThrows(IllegalStateException.class, () -> builder.payloadFilterForService("a", filter -> filter.withPruneKeys("message")));
        assertThrows(IllegalStateException.class, () -> builder.defaultResponsePayloadFilter(filter -> filter.withMaxStringLength(16)));
    }

    @Test
    public void testPayloadConverterIsRequired() {
        GrpcServerLoggingFilters.Builder builder = GrpcServerLoggingFilters.newBuilder().classicDefaultLogging();

        assertThrows(NullPointerException.class, () -> builder.defaultPayloadConverter(null));
        assertThrows(NullPointerException.class, () -> builder.requestPayloadConverterForService("a", "method", null));
        assertThrows(NullPointerException.class, () -> builder.responsePayloadConverterForService("a", null));
    }

    @Test
    public void testLoggingForServiceAndMethod() {
        GrpcServerLoggingFilters filters = GrpcServerLoggingFilters.newBuilder()
                .classicDefaultLogging()
                .loggingForService("a", GrpcLogFilter.FULL)
                .loggingForService("a", "method", GrpcLogFilter.SUMMARY)
                .loggingForService("a", GreetingServiceGrpc.getGreeting1Method(), GrpcLogFilter.NONE)
                .loggingForService("b", Set.of("method"), GrpcLogFilter.NONE)
                .build();

        assertThat(filters.getFilter("a", "other")).isSameInstanceAs(GrpcLogFilter.FULL);
        assertThat(filters.getFilter("a", "method")).isSameInstanceAs(GrpcLogFilter.SUMMARY);
        assertThat(filters.getFilter("a", greeting1)).isSameInstanceAs(GrpcLogFilter.NONE);
        assertThat(filters.getFilter("b", "method")).isSameInstanceAs(GrpcLogFilter.NONE);
        assertThat(filters.getFilter("b", "other")).isSameInstanceAs(GrpcLogFilter.REQUEST_RESPONSE);
    }

    private static void assertPayloads(GrpcLogFilter filter, String request, String response) {
        assertThat(getBody(filter.getRequestPayloadConverter())).isEqualTo(request);
        assertThat(getBody(filter.getResponsePayloadConverter())).isEqualTo(response);
    }

    private static String getBody(GrpcPayloadJsonConverter converter) {
        return new GrpcPayload(GreetingRequest.getDefaultInstance(), converter).getBody();
    }
}
