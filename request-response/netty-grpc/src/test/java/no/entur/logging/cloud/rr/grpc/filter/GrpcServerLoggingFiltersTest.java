package no.entur.logging.cloud.rr.grpc.filter;

import com.google.protobuf.MessageOrBuilder;
import no.entur.logging.cloud.rr.grpc.mapper.GrpcPayloadJsonConverter;
import no.entur.logging.cloud.rr.grpc.mapper.GrpcPayloadJsonMapper;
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

        private final GrpcBodyFilterDefinition filter;

        private DescribingConverter(GrpcBodyFilterDefinition filter) {
            this.filter = filter;
        }

        @Override
        public String convert(MessageOrBuilder message) {
            return "anonymize=" + filter.getAnonymizePaths() + ",prune=" + filter.getPrunePaths() + ",max=" + filter.getMaxStringLength();
        }

        @Override
        public boolean supports(GrpcBodyFilterCapability capability) {
            return true;
        }

        @Override
        public GrpcPayloadJsonConverter withDefinition(GrpcBodyFilterDefinition filter) {
            return new DescribingConverter(filter);
        }
    }

    /** Describes the filter instead of filtering the body */
    private static class DescribingBodyFilter implements GrpcBodyFilter {

        private final Set<GrpcBodyFilterCapability> capabilities;
        private final String description;

        private DescribingBodyFilter(Set<GrpcBodyFilterCapability> capabilities, String description) {
            this.capabilities = capabilities;
            this.description = description;
        }

        @Override
        public String filterBody(String body) {
            return body + description;
        }

        @Override
        public boolean supports(GrpcBodyFilterCapability capability) {
            return capabilities.contains(capability);
        }

        @Override
        public GrpcBodyFilter withDefinition(GrpcBodyFilterDefinition definition) {
            return new DescribingBodyFilter(capabilities, " body filter " + definition.getCapabilities());
        }
    }

    private static final String NONE = "anonymize=[],prune=[],max=-1";
    private static final String ANONYMIZE = "anonymize=[$..message],prune=[],max=-1";
    private static final String PRUNE = "anonymize=[],prune=[$.message],max=-1";
    private static final String TRUNCATE = "anonymize=[],prune=[],max=16";

    private final Consumer<GrpcBodyFilterDefinition.Builder> anonymize = filter -> filter.withAnonymizeKeys("message");
    private final Consumer<GrpcBodyFilterDefinition.Builder> prune = filter -> filter.withPrunePaths("$.message");
    private final Consumer<GrpcBodyFilterDefinition.Builder> truncate = filter -> filter.withMaxStringLength(16);

    private final GrpcPayloadJsonConverter filtering = new DescribingConverter(GrpcBodyFilterDefinition.NONE);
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
                .payloadConverterForService("a", "method", message -> "method")
                .payloadConverterForService("b", GreetingServiceGrpc.getGreeting1Method(), message -> "greeting1");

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
    public void testBodyFiltersAreIndependentOfLogging() throws Exception {
        GrpcServerLoggingFilters filters = GrpcServerLoggingFilters.newBuilder()
                .classicDefaultLogging()
                .defaultPayloadConverter(filtering)
                .fullLoggingForService("a", "full")
                .requestBodyFilterForService("a", anonymize)
                .requestBodyFilterForService("a", GreetingServiceGrpc.getGreeting1Method(), prune)
                .requestBodyFilterForService("a", "unfiltered", filter -> { })
                .requestBodyFilterForService("b", Set.of("method", "method2"), prune)
                .build();

        assertThat(filters.getFilter("a", "full").isConnect()).isTrue();
        assertPayloads(filters.getFilter("a", "full"), ANONYMIZE, NONE);

        assertThat(filters.getFilter("a", greeting1).isConnect()).isFalse();
        assertPayloads(filters.getFilter("a", greeting1), PRUNE, NONE);

        assertPayloads(filters.getFilter("a", "unfiltered"), NONE, NONE);
        assertPayloads(filters.getFilter("b", "method"), PRUNE, NONE);
        assertPayloads(filters.getFilter("b", "method2"), PRUNE, NONE);
        assertPayloads(filters.getFilter("b", "other"), NONE, NONE);
        assertPayloads(filters.getFilter("other", "method"), NONE, NONE);

        // mappers (converters with a filter) are shared
        assertThat(filters.getFilter("a", greeting1).getRequestPayloadJsonMapper()).isSameInstanceAs(filters.getFilter("b", "method").getRequestPayloadJsonMapper());
    }

    @Test
    public void testRequestAndResponseBodyFiltersAreIndependent() throws Exception {
        GrpcServerLoggingFilters filters = GrpcServerLoggingFilters.newBuilder()
                .classicDefaultLogging()
                .defaultPayloadConverter(filtering)
                .defaultRequestBodyFilter(truncate)
                .defaultResponseBodyFilter(anonymize)
                .requestBodyFilterForService("a", anonymize)
                .responseBodyFilterForService("a", "method", prune)
                .responseBodyFilterForService("b", truncate)
                .responseBodyFilterForService("b", GreetingServiceGrpc.getGreeting1Method(), prune)
                .build();

        assertPayloads(filters.getFilter("other", "method"), TRUNCATE, ANONYMIZE);
        assertPayloads(filters.getFilter("a", "other"), ANONYMIZE, ANONYMIZE);
        assertPayloads(filters.getFilter("a", "method"), ANONYMIZE, PRUNE);
        assertPayloads(filters.getFilter("b", "other"), TRUNCATE, TRUNCATE);
        assertPayloads(filters.getFilter("b", greeting1), TRUNCATE, PRUNE);
    }

    @Test
    public void testRequestBodyFilterRequiresConverterWithFilteringSupport() {
        assertRequiresFilteringSupport("request", GrpcServerLoggingFilters.newBuilder()
                .classicDefaultLogging()
                .requestBodyFilterForService("a", "method", anonymize));
    }

    @Test
    public void testResponseBodyFilterRequiresConverterWithFilteringSupport() {
        assertRequiresFilteringSupport("response", GrpcServerLoggingFilters.newBuilder()
                .classicDefaultLogging()
                .responseBodyFilterForService("a", "method", anonymize));
    }

    private void assertRequiresFilteringSupport(String type, GrpcServerLoggingFilters.Builder builder) {
        // no converter
        IllegalStateException e = assertThrows(IllegalStateException.class, builder::build);
        assertThat(e).hasMessageThat().contains("Cannot filter " + type + " bodies for method a/method");

        // converter without support
        builder.payloadConverterForService("a", notFiltering);
        e = assertThrows(IllegalStateException.class, builder::build);
        assertThat(e).hasMessageThat().contains("Cannot filter " + type + " bodies for method a/method");
        assertThat(e).hasMessageThat().contains("[ANONYMIZE] not supported by payload converter");

        // converter with support, for the filtered method only
        builder.payloadConverterForService("a", "method", filtering).build();
    }

    @Test
    public void testBodyFilterPerformsFiltering() throws Exception {
        GrpcServerLoggingFilters.Builder builder = GrpcServerLoggingFilters.newBuilder()
                .defaultFilter(GrpcLogFilter.newBuilder()
                        .withRequest()
                        .withResponse()
                        .withRequestBodyFilter(new DescribingBodyFilter(Set.of(GrpcBodyFilterCapability.ANONYMIZE), ""))
                        .build())
                .requestBodyFilterForService("a", anonymize);

        // no converter, i.e. with the mapper of the interceptor
        GrpcLogFilter filter = builder.build().getFilter("a", "method");
        assertThat(filter.getRequestPayloadJsonMapper()).isNull();
        assertThat(filter.getRequestBodyFilter().filterBody("json")).isEqualTo("json body filter [ANONYMIZE]");
        assertThat(filter.getResponseBodyFilter()).isSameInstanceAs(NoneGrpcBodyFilter.getInstance());

        // converter without support
        filter = builder.payloadConverterForService("a", notFiltering).build().getFilter("a", "method");
        assertThat(filter.getRequestPayloadJsonMapper().map(GreetingRequest.getDefaultInstance(), filter.getRequestBodyFilter())).isEqualTo("not filtering body filter [ANONYMIZE]");

        // converter with support goes first
        filter = builder.payloadConverterForService("a", filtering).build().getFilter("a", "method");
        assertThat(filter.getRequestPayloadJsonMapper().map(GreetingRequest.getDefaultInstance(), filter.getRequestBodyFilter())).isEqualTo(ANONYMIZE);

        // no filtering defined
        assertThat(builder.build().getFilter("other", "method").getRequestBodyFilter().filterBody("json")).isEqualTo("json");
    }

    @Test
    public void testAllKindsOfFilteringMustBeSupported() {
        GrpcServerLoggingFilters.Builder builder = GrpcServerLoggingFilters.newBuilder()
                .defaultFilter(GrpcLogFilter.newBuilder()
                        .withRequest()
                        .withRequestBodyFilter(new DescribingBodyFilter(Set.of(GrpcBodyFilterCapability.ANONYMIZE), ""))
                        .build())
                .requestBodyFilterForService("a", filter -> filter.withAnonymizeKeys("message").withMaxStringLength(16));

        IllegalStateException e = assertThrows(IllegalStateException.class, builder::build);
        assertThat(e).hasMessageThat().contains("Cannot filter request bodies for service a: [ANONYMIZE, MAX_STRING_LENGTH] not supported by body filter");
    }

    @Test
    public void testBodiesWhichAreNotLoggedDoNotRequireFilteringSupport() {
        GrpcServerLoggingFilters.newBuilder()
                .classicDefaultLogging()
                .noLoggingForService("a", "method")
                .payloadConverterForService("a", notFiltering)
                .requestBodyFilterForService("a", "method", anonymize)
                .responseBodyFilterForService("a", "method", anonymize)
                .build();
    }

    @Test
    public void testFilterRejectedByConverterFailsOnBuild() {
        GrpcServerLoggingFilters.Builder builder = GrpcServerLoggingFilters.newBuilder()
                .classicDefaultLogging()
                .defaultPayloadConverter(new DescribingConverter(GrpcBodyFilterDefinition.NONE) {
                    @Override
                    public GrpcPayloadJsonConverter withDefinition(GrpcBodyFilterDefinition filter) {
                        throw new IllegalArgumentException("Invalid path");
                    }
                })
                .defaultRequestBodyFilter(filter -> filter.withAnonymizePaths("not a path"));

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
