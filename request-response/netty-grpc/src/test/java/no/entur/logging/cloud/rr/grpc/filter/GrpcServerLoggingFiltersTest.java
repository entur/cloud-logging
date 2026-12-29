package no.entur.logging.cloud.rr.grpc.filter;

import com.google.protobuf.MessageOrBuilder;
import no.entur.logging.cloud.rr.grpc.mapper.GrpcPayloadJsonConverter;
import no.entur.logging.cloud.rr.grpc.mapper.GrpcPayloadJsonConverterFactory;
import no.entur.logging.cloud.rr.grpc.message.GrpcPayload;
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
        public boolean performs(GrpcBodyFilterCapability capability) {
            return true;
        }
    }

    /** Describes the filter instead of filtering the body */
    private static class DescribingBodyFilter implements GrpcBodyFilter {

        private final Set<GrpcBodyFilterCapability> capabilities;
        private final String description;

        private DescribingBodyFilter(Set<GrpcBodyFilterCapability> capabilities, GrpcBodyFilterDefinition definition) {
            this.capabilities = capabilities;
            this.description = definition.isNone() ? "" : " body filter " + definition.getCapabilities();
        }

        @Override
        public String filterBody(String body) {
            return body + description;
        }

        @Override
        public boolean performs(GrpcBodyFilterCapability capability) {
            return capabilities.contains(capability);
        }
    }

    private static final String NONE = "anonymize=[],prune=[],max=-1";
    private static final String ANONYMIZE = "anonymize=[$..message],prune=[],max=-1";
    private static final String PRUNE = "anonymize=[],prune=[$.message],max=-1";
    private static final String TRUNCATE = "anonymize=[],prune=[],max=16";

    private final Consumer<GrpcBodyFilterDefinition.Builder> anonymize = filter -> filter.withAnonymizeKeys("message");
    private final Consumer<GrpcBodyFilterDefinition.Builder> prune = filter -> filter.withPrunePaths("$.message");
    private final Consumer<GrpcBodyFilterDefinition.Builder> truncate = filter -> filter.withMaxStringLength(16);

    private final GrpcPayloadJsonConverterFactory filtering = DescribingConverter::new;
    private final GrpcPayloadJsonConverterFactory notFiltering = definition -> message -> "not filtering";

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
                .payloadConverterForService("a", definition -> message -> "service")
                .payloadConverterForService("a", "method", definition -> message -> "method")
                .payloadConverterForService("b", GreetingServiceGrpc.getGreeting1Method(), definition -> message -> "greeting1");

        GrpcServerLoggingFilters filters = builder.build();
        assertPayloads(filters.getFilter("a", "other"), "service", "service");
        assertPayloads(filters.getFilter("a", "method"), "method", "method");
        assertPayloads(filters.getFilter("b", greeting1), "greeting1", "greeting1");
        assertThat(filters.getFilter("b", "other").getRequestPayloadConverter()).isNull();
        assertThat(filters.getFilter("other", "method").getRequestPayloadConverter()).isNull();

        filters = builder.defaultPayloadConverter(definition -> message -> "default").build();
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

        // converters with a definition are shared
        assertThat(filters.getFilter("a", greeting1).getRequestPayloadConverter()).isSameInstanceAs(filters.getFilter("b", "method").getRequestPayloadConverter());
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
        assertThat(e).hasMessageThat().contains("[ANONYMIZE] not performed by payload converter");

        // converter with support, for the filtered method only
        builder.payloadConverterForService("a", "method", filtering).build();
    }

    @Test
    public void testBodyFilterPerformsFiltering() throws Exception {
        GrpcServerLoggingFilters.Builder builder = GrpcServerLoggingFilters.newBuilder()
                .classicDefaultLogging()
                .defaultBodyFilter(definition -> new DescribingBodyFilter(Set.of(GrpcBodyFilterCapability.ANONYMIZE), definition), null)
                .requestBodyFilterForService("a", anonymize);

        // no converter, i.e. with the converter of the interceptor
        GrpcLogFilter filter = builder.build().getFilter("a", "method");
        assertThat(filter.getRequestPayloadConverter()).isNull();
        assertThat(filter.getRequestBodyFilter().filterBody("json")).isEqualTo("json body filter [ANONYMIZE]");
        assertThat(filter.getResponseBodyFilter()).isSameInstanceAs(NoneGrpcBodyFilter.getInstance());

        // converter without support
        filter = builder.payloadConverterForService("a", notFiltering).build().getFilter("a", "method");
        assertThat(getRequestBody(filter)).isEqualTo("not filtering body filter [ANONYMIZE]");

        // converter with support goes first
        filter = builder.payloadConverterForService("a", filtering).build().getFilter("a", "method");
        assertThat(getRequestBody(filter)).isEqualTo(ANONYMIZE);

        // no filtering defined
        assertThat(builder.build().getFilter("other", "method").getRequestBodyFilter().filterBody("json")).isEqualTo("json");
    }

    @Test
    public void testBodyFilterPerServiceAndMethod() {
        GrpcBodyFilterFactory x = definition -> body -> body + "x";
        GrpcBodyFilterFactory y = definition -> body -> body + "y";
        GrpcBodyFilterFactory z = definition -> body -> body + "z";

        GrpcServerLoggingFilters filters = GrpcServerLoggingFilters.newBuilder()
                .classicDefaultLogging()
                .defaultPayloadConverter(definition -> message -> "json ")
                .defaultBodyFilter(x)
                .bodyFilterForService("a", y)
                .bodyFilterForService("a", "method", z)
                .bodyFilterForService("b", GreetingServiceGrpc.getGreeting1Method(), y)
                .bodyFilterForService("b", Set.of("response"), null, z)
                // independent of the logging mode
                .fullLoggingForService("a", "full")
                .build();

        assertPayloads(filters.getFilter("other", "method"), "json x", "json x");
        assertPayloads(filters.getFilter("a", "other"), "json y", "json y");
        assertPayloads(filters.getFilter("a", "full"), "json y", "json y");
        assertPayloads(filters.getFilter("a", "method"), "json z", "json z");
        assertPayloads(filters.getFilter("b", greeting1), "json y", "json y");
        assertPayloads(filters.getFilter("b", "response"), "json x", "json z");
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

    @Test
    public void testConverterAndBodyFilterPerformDifferentFiltering() {
        // prunes while converting, and leaves the rest to the body filter
        GrpcPayloadJsonConverterFactory pruning = definition -> new DescribingConverter(definition) {
            @Override
            public boolean performs(GrpcBodyFilterCapability capability) {
                return capability == GrpcBodyFilterCapability.PRUNE;
            }
        };

        GrpcServerLoggingFilters filters = GrpcServerLoggingFilters.newBuilder()
                .classicDefaultLogging()
                .defaultPayloadConverter(pruning)
                .defaultBodyFilter(definition -> new DescribingBodyFilter(Set.of(GrpcBodyFilterCapability.ANONYMIZE), definition))
                .requestBodyFilterForService("a", filter -> filter.withPrunePaths("$.message").withAnonymizeKeys("message"))
                .build();

        assertThat(getRequestBody(filters.getFilter("a", "method"))).isEqualTo("anonymize=[$..message],prune=[$.message],max=-1 body filter [ANONYMIZE]");
        assertPayloads(filters.getFilter("other", "method"), NONE, NONE);
    }

    @Test
    public void testFactoriesMustReturnSomething() {
        assertThrows(NullPointerException.class, () -> GrpcServerLoggingFilters.newBuilder().classicDefaultLogging().defaultPayloadConverter(definition -> null).build());
        assertThrows(NullPointerException.class, () -> GrpcServerLoggingFilters.newBuilder().classicDefaultLogging().defaultBodyFilter(definition -> null).build());
    }

    @Test
    public void testAllKindsOfFilteringMustBePerformed() {
        GrpcServerLoggingFilters.Builder builder = GrpcServerLoggingFilters.newBuilder()
                .classicDefaultLogging()
                .defaultBodyFilter(definition -> new DescribingBodyFilter(Set.of(GrpcBodyFilterCapability.ANONYMIZE), definition))
                .requestBodyFilterForService("a", filter -> filter.withAnonymizeKeys("message").withMaxStringLength(16));

        IllegalStateException e = assertThrows(IllegalStateException.class, builder::build);
        assertThat(e).hasMessageThat().contains("Cannot filter request bodies for service a: [MAX_STRING_LENGTH] not performed by body filter");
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
    public void testDefinitionRejectedByFactoryFailsOnBuild() {
        GrpcServerLoggingFilters.Builder builder = GrpcServerLoggingFilters.newBuilder()
                .classicDefaultLogging()
                .defaultPayloadConverter(definition -> {
                    if (!definition.isNone()) {
                        throw new IllegalArgumentException("Invalid path");
                    }
                    return message -> "json";
                })
                .defaultRequestBodyFilter(filter -> filter.withAnonymizePaths("not a path"));

        assertThrows(IllegalArgumentException.class, builder::build);
    }

    private static void assertPayloads(GrpcLogFilter filter, String request, String response) {
        assertThat(getRequestBody(filter)).isEqualTo(request);
        assertThat(getResponseBody(filter)).isEqualTo(response);
    }

    private static String getRequestBody(GrpcLogFilter filter) {
        return new GrpcPayload(GreetingRequest.getDefaultInstance(), filter.getRequestBodyFilter(), filter.getRequestPayloadConverter()).getBody();
    }

    private static String getResponseBody(GrpcLogFilter filter) {
        return new GrpcPayload(GreetingRequest.getDefaultInstance(), filter.getResponseBodyFilter(), filter.getResponsePayloadConverter()).getBody();
    }
}
