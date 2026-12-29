package no.entur.logging.cloud.rr.grpc.filter;

import org.entur.oidc.grpc.test.GreetingServiceGrpc;
import org.junit.jupiter.api.Test;

import java.util.Set;

import no.entur.logging.cloud.rr.grpc.mapper.GrpcPayloadJsonMapper;
import no.entur.logging.cloud.rr.grpc.mapper.ProtobufJsonWriterGrpcPayloadJsonMapper;
import no.entur.logging.cloud.rr.grpc.mapper.TranscodingProtobufJsonWriterFactory;
import no.entur.logging.cloud.rr.grpc.mapper.TypeRegistryFactory;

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
                .loggingForService("a", logFilter)
                .payloadFilterForService("a", null, prune, Set.of("method"))
                .build();

        assertPayloadFilters(filters.getFilter("a", "other"), anonymize, anonymize);
        assertPayloadFilters(filters.getFilter("a", "method"), anonymize, prune);
    }

    @Test
    public void testPayloadJsonMapperPerServiceAndMethod() {
        GrpcPayloadJsonMapper x = (m, filter) -> "x";
        GrpcPayloadJsonMapper y = (m, filter) -> "y";
        GrpcPayloadJsonMapper z = (m, filter) -> "z";

        GrpcServerLoggingFilters.Builder builder = GrpcServerLoggingFilters.newBuilder()
                .classicDefaultLogging()
                .payloadJsonMapperForService("a", x)
                .payloadJsonMapperForService("a", y, "method")
                .payloadJsonMapperForService("b", y, GreetingServiceGrpc.getGreeting1Method());

        GrpcServerLoggingFilters filters = builder.build();
        assertThat(filters.getFilter("a", "other").getPayloadJsonMapper()).isSameInstanceAs(x);
        assertThat(filters.getFilter("a", "method").getPayloadJsonMapper()).isSameInstanceAs(y);
        assertThat(filters.getFilter("b", GreetingServiceGrpc.getGreeting1Method().getBareMethodName()).getPayloadJsonMapper()).isSameInstanceAs(y);
        // i.e. the mapper of the interceptor
        assertThat(filters.getFilter("b", "method").getPayloadJsonMapper()).isNull();
        assertThat(filters.getFilter("other", "method").getPayloadJsonMapper()).isNull();

        filters = builder.defaultPayloadJsonMapper(z).build();
        assertThat(filters.getFilter("a", "other").getPayloadJsonMapper()).isSameInstanceAs(x);
        assertThat(filters.getFilter("b", "method").getPayloadJsonMapper()).isSameInstanceAs(z);
        assertThat(filters.getFilter("other", "method").getPayloadJsonMapper()).isSameInstanceAs(z);
    }

    @Test
    public void testPayloadFilterRequiresMapperWithSupport() {
        GrpcPayloadJsonMapper unsupported = (m, filter) -> "{}";
        GrpcPayloadJsonMapper supported = new ProtobufJsonWriterGrpcPayloadJsonMapper(new TranscodingProtobufJsonWriterFactory(TypeRegistryFactory.createDefaultTypeRegistry(), 1024), 512);

        GrpcServerLoggingFilters.Builder builder = GrpcServerLoggingFilters.newBuilder()
                .classicDefaultLogging()
                .payloadFilterForService("a", anonymize, "method");

        IllegalStateException e = assertThrows(IllegalStateException.class, () -> builder.build().validatePayloadFilters(unsupported));
        assertThat(e).hasMessageThat().contains("a/method");

        builder.build().validatePayloadFilters(supported);

        // the configured mapper takes precedence
        builder.payloadJsonMapperForService("a", supported, "method").build().validatePayloadFilters(unsupported);
        builder.payloadJsonMapperForService("a", unsupported, "method");
        assertThrows(IllegalStateException.class, () -> builder.build().validatePayloadFilters(supported));

        // not logged, so nothing to filter
        builder.noLoggingForService("a", "method").build().validatePayloadFilters(unsupported);
    }

    private static void assertPayloadFilters(GrpcLogFilter filter, GrpcPayloadFilter request, GrpcPayloadFilter response) {
        assertThat(filter.getRequestPayloadFilter()).isEqualTo(request);
        assertThat(filter.getResponsePayloadFilter()).isEqualTo(response);
    }
}
