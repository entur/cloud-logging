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

public class GrpcClientLoggingFiltersTest {

    private final GrpcPayloadFilter anonymize = GrpcPayloadFilter.newBuilder().withAnonymizeKeys("message").build();
    private final GrpcPayloadFilter prune = GrpcPayloadFilter.newBuilder().withPruneKeys("message").build();
    private final GrpcPayloadFilter truncate = GrpcPayloadFilter.newBuilder().withMaxStringLength(16).build();

    @Test
    public void testPayloadFiltersAreIndependentOfLogging() {
        GrpcClientLoggingFilters filters = GrpcClientLoggingFilters.newBuilder()
                .classicDefaultLogging()
                .defaultPayloadFilter(truncate)
                .fullLoggingForService("a", "full")
                .payloadFilterForService("a", anonymize)
                .payloadFilterForService("a", prune, GreetingServiceGrpc.getGreeting1Method())
                .payloadFilterForService("b", null, prune, Set.of("method"))
                .build();

        GrpcLogFilter filter = filters.getFilter("a", "full");
        assertThat(filter.isConnect()).isTrue();
        assertPayloadFilters(filter, anonymize, anonymize);

        filter = filters.getFilter("a", GreetingServiceGrpc.getGreeting1Method().getBareMethodName());
        assertThat(filter.isConnect()).isFalse();
        assertPayloadFilters(filter, prune, prune);

        assertPayloadFilters(filters.getFilter("b", "method"), truncate, prune);
        assertPayloadFilters(filters.getFilter("b", "other"), truncate, truncate);
        assertPayloadFilters(filters.getFilter("other", "method"), truncate, truncate);
    }

    @Test
    public void testWithoutPayloadFilters() {
        GrpcClientLoggingFilters filters = GrpcClientLoggingFilters.newBuilder()
                .classicDefaultLogging()
                .summaryLoggingForService("a", "summary")
                .build();

        assertThat(filters.getFilter("other", "method")).isSameInstanceAs(GrpcLogFilter.REQUEST_RESPONSE);
        assertThat(filters.getFilter("a", "method")).isSameInstanceAs(GrpcLogFilter.REQUEST_RESPONSE);
        assertThat(filters.getFilter("a", "summary")).isSameInstanceAs(GrpcLogFilter.SUMMARY);
    }

    @Test
    public void testPayloadJsonMapperPerServiceAndMethod() {
        GrpcPayloadJsonMapper x = (m, filter) -> "x";
        GrpcPayloadJsonMapper y = (m, filter) -> "y";
        GrpcPayloadJsonMapper z = (m, filter) -> "z";

        GrpcClientLoggingFilters.Builder builder = GrpcClientLoggingFilters.newBuilder()
                .classicDefaultLogging()
                .payloadJsonMapperForService("a", x)
                .payloadJsonMapperForService("a", y, "method")
                .payloadJsonMapperForService("b", y, GreetingServiceGrpc.getGreeting1Method());

        GrpcClientLoggingFilters filters = builder.build();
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

        GrpcClientLoggingFilters.Builder builder = GrpcClientLoggingFilters.newBuilder()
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
