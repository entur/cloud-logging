package no.entur.logging.cloud.rr.grpc.filter;

import com.google.protobuf.MessageOrBuilder;
import no.entur.logging.cloud.rr.grpc.mapper.GrpcPayloadJsonConverter;
import no.entur.logging.cloud.rr.grpc.mapper.GrpcPayloadJsonMapper;
import no.entur.logging.cloud.rr.grpc.mapper.ProtobufJsonWriterGrpcPayloadJsonConverter;
import no.entur.logging.cloud.rr.grpc.mapper.TranscodingProtobufJsonWriterFactory;
import no.entur.logging.cloud.rr.grpc.mapper.TypeRegistryFactory;
import org.entur.oidc.grpc.test.GreetingRequest;
import org.entur.oidc.grpc.test.GreetingServiceGrpc;
import org.junit.jupiter.api.Test;

import java.util.Set;
import java.util.function.Consumer;

import static com.google.common.truth.Truth.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

public class GrpcServerLoggingFiltersTest {

    /** Describes the filter instead of converting the message */
    private static class DescribingConverter implements GrpcPayloadJsonConverter {

        private final GrpcPayloadFilter filter;

        private DescribingConverter(GrpcPayloadFilter filter) {
            this.filter = filter;
        }

        @Override
        public String convert(MessageOrBuilder message) {
            return "anonymize=" + filter.getAnonymizePaths() + ",prune=" + filter.getPrunePaths() + ",max=" + filter.getMaxStringLength();
        }

        @Override
        public boolean isFilteringSupported() {
            return true;
        }

        @Override
        public GrpcPayloadJsonConverter withFilter(GrpcPayloadFilter filter) {
            return new DescribingConverter(filter);
        }
    }

    private static final String NONE = "anonymize=[],prune=[],max=-1";
    private static final String ANONYMIZE = "anonymize=[$..message],prune=[],max=-1";
    private static final String PRUNE = "anonymize=[],prune=[$.message],max=-1";
    private static final String TRUNCATE = "anonymize=[],prune=[],max=16";

    private final Consumer<GrpcPayloadFilter.Builder> anonymize = filter -> filter.withAnonymizeKeys("message");
    private final Consumer<GrpcPayloadFilter.Builder> prune = filter -> filter.withPrunePaths("$.message");
    private final Consumer<GrpcPayloadFilter.Builder> truncate = filter -> filter.withMaxStringLength(16);

    private final GrpcPayloadJsonConverter filtering = new DescribingConverter(GrpcPayloadFilter.NONE);
    private final GrpcPayloadJsonConverter notFiltering = message -> "not filtering";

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

        // i.e. the mapper of the interceptor
        assertThat(filters.getFilter("a", "full").getRequestPayloadJsonMapper()).isNull();
        assertThat(filters.getFilter("a", "full").getResponsePayloadJsonMapper()).isNull();
    }

    @Test
    public void testPayloadConverterPerServiceAndMethod() throws Exception {
        GrpcServerLoggingFilters.Builder builder = GrpcServerLoggingFilters.newBuilder()
                .classicDefaultLogging()
                .payloadConverterForService("a", message -> "service")
                .payloadConverterForService("a", message -> "method", "method")
                .payloadConverterForService("b", message -> "greeting1", GreetingServiceGrpc.getGreeting1Method());

        GrpcServerLoggingFilters filters = builder.build();
        assertPayloads(filters.getFilter("a", "other"), "service", "service");
        assertPayloads(filters.getFilter("a", "method"), "method", "method");
        assertPayloads(filters.getFilter("b", greeting1), "greeting1", "greeting1");
        assertThat(filters.getFilter("b", "other").getRequestPayloadJsonMapper()).isNull();
        assertThat(filters.getFilter("other", "method").getRequestPayloadJsonMapper()).isNull();

        filters = builder.defaultPayloadConverter(message -> "default").build();
        assertPayloads(filters.getFilter("a", "other"), "service", "service");
        assertPayloads(filters.getFilter("b", "other"), "default", "default");
        assertPayloads(filters.getFilter("other", "method"), "default", "default");
    }

    @Test
    public void testPayloadFiltersAreIndependentOfLogging() throws Exception {
        GrpcServerLoggingFilters filters = GrpcServerLoggingFilters.newBuilder()
                .classicDefaultLogging()
                .defaultPayloadConverter(filtering)
                .fullLoggingForService("a", "full")
                .payloadFilterForService("a", anonymize)
                .payloadFilterForService("a", prune, GreetingServiceGrpc.getGreeting1Method())
                .payloadFilterForService("a", filter -> { }, "unfiltered")
                .payloadFilterForService("b", prune, "method")
                .build();

        assertThat(filters.getFilter("a", "full").isConnect()).isTrue();
        assertPayloads(filters.getFilter("a", "full"), ANONYMIZE, ANONYMIZE);

        assertThat(filters.getFilter("a", greeting1).isConnect()).isFalse();
        assertPayloads(filters.getFilter("a", greeting1), PRUNE, PRUNE);

        assertPayloads(filters.getFilter("a", "unfiltered"), NONE, NONE);
        assertPayloads(filters.getFilter("b", "method"), PRUNE, PRUNE);
        assertPayloads(filters.getFilter("b", "other"), NONE, NONE);
        assertPayloads(filters.getFilter("other", "method"), NONE, NONE);

        // mappers (converters with a filter) are shared
        assertThat(filters.getFilter("a", greeting1).getRequestPayloadJsonMapper()).isSameInstanceAs(filters.getFilter("b", "method").getResponsePayloadJsonMapper());
    }

    @Test
    public void testRequestAndResponsePayloadFiltersFallBackIndependently() throws Exception {
        GrpcServerLoggingFilters filters = GrpcServerLoggingFilters.newBuilder()
                .classicDefaultLogging()
                .defaultPayloadConverter(filtering)
                .defaultPayloadFilter(truncate, null)
                .payloadFilterForService("a", anonymize, null, Set.of())
                .payloadFilterForService("a", null, prune, Set.of("method"))
                .build();

        assertPayloads(filters.getFilter("other", "method"), TRUNCATE, NONE);
        assertPayloads(filters.getFilter("a", "other"), ANONYMIZE, NONE);
        assertPayloads(filters.getFilter("a", "method"), ANONYMIZE, PRUNE);
    }

    @Test
    public void testPayloadFilterRequiresConverterWithFilteringSupport() {
        GrpcServerLoggingFilters.Builder builder = GrpcServerLoggingFilters.newBuilder()
                .classicDefaultLogging()
                .payloadFilterForService("a", anonymize, "method");

        // no converter
        IllegalStateException e = assertThrows(IllegalStateException.class, builder::build);
        assertThat(e).hasMessageThat().contains("a/method");

        // converter without support
        builder.payloadConverterForService("a", notFiltering);
        e = assertThrows(IllegalStateException.class, builder::build);
        assertThat(e).hasMessageThat().contains("a/method");
        assertThat(e).hasMessageThat().contains("does not support filtering");

        // converter with support, for the filtered method only
        builder.payloadConverterForService("a", filtering, "method").build();
    }

    @Test
    public void testPayloadsWhichAreNotLoggedDoNotRequireFilteringSupport() {
        GrpcServerLoggingFilters.newBuilder()
                .classicDefaultLogging()
                .noLoggingForService("a", "method")
                .payloadConverterForService("a", notFiltering)
                .payloadFilterForService("a", anonymize, "method")
                .build();
    }

    @Test
    public void testInvalidPathFailsOnBuild() {
        GrpcServerLoggingFilters.Builder builder = GrpcServerLoggingFilters.newBuilder()
                .classicDefaultLogging()
                .defaultPayloadConverter(new ProtobufJsonWriterGrpcPayloadJsonConverter(new TranscodingProtobufJsonWriterFactory(TypeRegistryFactory.createDefaultTypeRegistry(), 1024), 512))
                .defaultPayloadFilter(filter -> filter.withAnonymizePaths("not a path"));

        assertThrows(IllegalArgumentException.class, builder::build);
    }

    private static void assertPayloads(GrpcLogFilter filter, String request, String response) throws Exception {
        assertThat(map(filter.getRequestPayloadJsonMapper())).isEqualTo(request);
        assertThat(map(filter.getResponsePayloadJsonMapper())).isEqualTo(response);
    }

    private static String map(GrpcPayloadJsonMapper mapper) throws Exception {
        return mapper.map(GreetingRequest.getDefaultInstance(), NoneGrpcBodyFilter.getInstance());
    }
}
