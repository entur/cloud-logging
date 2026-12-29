package no.entur.logging.cloud.rr.grpc.filter;

import org.entur.oidc.grpc.test.GreetingServiceGrpc;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static com.google.common.truth.Truth.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

public class GrpcServerLoggingFiltersTest {

    private final GrpcPayloadFilter anonymize = GrpcPayloadFilter.newBuilder().withAnonymizeKeys("message").build();
    private final GrpcPayloadFilter prune = GrpcPayloadFilter.newBuilder().withPruneKeys("message").build();
    private final GrpcPayloadFilter truncate = GrpcPayloadFilter.newBuilder().withMaxStringLength(16).build();

    @Test
    public void testWithoutPayloadFilters() {
        GrpcServerLoggingFilters filters = GrpcServerLoggingFilters.newBuilder()
                .classicDefaultLogging()
                .fullLoggingForService("a")
                .summaryLoggingForService("a", "summary")
                .build();

        assertThat(filters.getFilter("other", "method")).isSameInstanceAs(GrpcLogFilter.REQUEST_RESPONSE);
        assertThat(filters.getFilter("a", "method")).isSameInstanceAs(GrpcLogFilter.FULL);
        assertThat(filters.getFilter("a", "summary")).isSameInstanceAs(GrpcLogFilter.SUMMARY);

        GrpcLogFilter filter = filters.getFilter("a", "method");
        assertThat(filter.getRequestPayloadFilter()).isEqualTo(GrpcPayloadFilter.NONE);
        assertThat(filter.getResponsePayloadFilter()).isEqualTo(GrpcPayloadFilter.NONE);
    }

    @Test
    public void testPayloadFiltersAreIndependentOfLogging() {
        GrpcServerLoggingFilters filters = GrpcServerLoggingFilters.newBuilder()
                .classicDefaultLogging()
                .defaultPayloadConverter(GrpcPayloadConverter.PROTOBUF_TO_JSON)
                .fullLoggingForService("a")
                .summaryLoggingForService("a", "summary")
                .payloadFilterForService("a", anonymize)
                .payloadFilterForService("a", prune, "pruned")
                .payloadFilterForService("b", prune, "pruned")
                .build();

        // service payload filter, service logging
        GrpcLogFilter filter = filters.getFilter("a", "method");
        assertThat(filter.isConnect()).isTrue();
        assertPayloadFilters(filter, anonymize, anonymize);

        // service payload filter, method logging
        filter = filters.getFilter("a", "summary");
        assertThat(filter.isRequest()).isFalse();
        assertThat(filter.isDisconnect()).isTrue();
        assertPayloadFilters(filter, anonymize, anonymize);

        // method payload filter, service logging
        filter = filters.getFilter("a", "pruned");
        assertThat(filter.isConnect()).isTrue();
        assertPayloadFilters(filter, prune, prune);

        // method payload filter, default logging
        filter = filters.getFilter("b", "pruned");
        assertThat(filter.isConnect()).isFalse();
        assertThat(filter.isRequest()).isTrue();
        assertThat(filter.isResponse()).isTrue();
        assertPayloadFilters(filter, prune, prune);

        // no payload filter for other methods
        assertPayloadFilters(filters.getFilter("b", "method"), GrpcPayloadFilter.NONE, GrpcPayloadFilter.NONE);
        assertPayloadFilters(filters.getFilter("other", "method"), GrpcPayloadFilter.NONE, GrpcPayloadFilter.NONE);
    }

    @Test
    public void testDefaultPayloadFilter() {
        GrpcServerLoggingFilters filters = GrpcServerLoggingFilters.newBuilder()
                .classicDefaultLogging()
                .defaultPayloadConverter(GrpcPayloadConverter.PROTOBUF_TO_JSON)
                .defaultPayloadFilter(truncate)
                .noLoggingForService("a", "none")
                .payloadFilterForService("a", prune, GreetingServiceGrpc.getGreeting1Method())
                .build();

        assertPayloadFilters(filters.getFilter("other", "method"), truncate, truncate);
        assertPayloadFilters(filters.getFilter("a", "method"), truncate, truncate);
        assertPayloadFilters(filters.getFilter("a", GreetingServiceGrpc.getGreeting1Method().getBareMethodName()), prune, prune);
        assertThat(filters.getFilter("a", "none").isLogging()).isFalse();
    }

    @Test
    public void testRequestAndResponsePayloadFiltersFallBackIndependently() {
        GrpcServerLoggingFilters filters = GrpcServerLoggingFilters.newBuilder()
                .classicDefaultLogging()
                .defaultPayloadConverter(GrpcPayloadConverter.PROTOBUF_TO_JSON)
                .defaultPayloadFilter(truncate, null)
                .payloadFilterForService("a", anonymize, null, Set.of())
                .payloadFilterForService("a", null, prune, Set.of("method"))
                .build();

        assertPayloadFilters(filters.getFilter("other", "method"), truncate, GrpcPayloadFilter.NONE);
        assertPayloadFilters(filters.getFilter("a", "other"), anonymize, GrpcPayloadFilter.NONE);
        assertPayloadFilters(filters.getFilter("a", "method"), anonymize, prune);
    }

    @Test
    public void testPayloadFiltersTakePrecedenceOverLogFilter() {
        GrpcLogFilter logFilter = GrpcLogFilter.FULL.withPayloadFilters(anonymize, anonymize);

        GrpcServerLoggingFilters filters = GrpcServerLoggingFilters.newBuilder()
                .classicDefaultLogging()
                .defaultPayloadConverter(GrpcPayloadConverter.PROTOBUF_TO_JSON)
                .loggingForService("a", logFilter)
                .payloadFilterForService("a", null, prune, Set.of("method"))
                .build();

        assertPayloadFilters(filters.getFilter("a", "other"), anonymize, anonymize);
        assertPayloadFilters(filters.getFilter("a", "method"), anonymize, prune);
    }

    @Test
    public void testPayloadConverterPerServiceAndMethod() {
        GrpcServerLoggingFilters filters = GrpcServerLoggingFilters.newBuilder()
                .classicDefaultLogging()
                .payloadConverterForService("a", GrpcPayloadConverter.PROTOBUF_TO_JSON)
                .payloadConverterForService("a", GrpcPayloadConverter.JSON_FORMAT, "standard")
                .payloadConverterForService("b", GrpcPayloadConverter.PROTOBUF_TO_JSON, GreetingServiceGrpc.getGreeting1Method())
                .build();

        assertThat(filters.getFilter("a", "method").getPayloadConverter()).isEqualTo(GrpcPayloadConverter.PROTOBUF_TO_JSON);
        assertThat(filters.getFilter("a", "standard").getPayloadConverter()).isEqualTo(GrpcPayloadConverter.JSON_FORMAT);
        assertThat(filters.getFilter("b", GreetingServiceGrpc.getGreeting1Method().getBareMethodName()).getPayloadConverter()).isEqualTo(GrpcPayloadConverter.PROTOBUF_TO_JSON);
        // the standard converter is the default
        assertThat(filters.getFilter("b", "method").getPayloadConverter()).isEqualTo(GrpcPayloadConverter.JSON_FORMAT);
        assertThat(filters.getFilter("other", "method").getPayloadConverter()).isEqualTo(GrpcPayloadConverter.JSON_FORMAT);
    }

    @Test
    public void testPayloadFilterRequiresProtobufToJson() {
        GrpcServerLoggingFilters.Builder builder = GrpcServerLoggingFilters.newBuilder()
                .classicDefaultLogging()
                .payloadFilterForService("a", anonymize, "method");

        IllegalStateException e = assertThrows(IllegalStateException.class, builder::build);
        assertThat(e).hasMessageThat().contains("a/method");

        // not logged, so nothing to filter
        builder.noLoggingForService("a", "method").build();
    }

    private static void assertPayloadFilters(GrpcLogFilter filter, GrpcPayloadFilter request, GrpcPayloadFilter response) {
        assertThat(filter.getRequestPayloadFilter()).isEqualTo(request);
        assertThat(filter.getResponsePayloadFilter()).isEqualTo(response);
    }
}
