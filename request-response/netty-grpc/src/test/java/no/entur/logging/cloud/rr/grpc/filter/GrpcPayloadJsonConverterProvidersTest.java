package no.entur.logging.cloud.rr.grpc.filter;

import no.entur.logging.cloud.rr.grpc.mapper.GrpcPayloadFilterCapability;
import no.entur.logging.cloud.rr.grpc.mapper.GrpcPayloadFilterDefinition;
import no.entur.logging.cloud.rr.grpc.mapper.GrpcPayloadJsonConverter;
import no.entur.logging.cloud.rr.grpc.mapper.GrpcPayloadJsonConverterProvider;
import org.entur.oidc.grpc.test.GreetingRequest;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static com.google.common.truth.Truth.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

public class GrpcPayloadJsonConverterProvidersTest {

    private static class TestProvider implements GrpcPayloadJsonConverterProvider {

        private final String name;
        private final Set<GrpcPayloadFilterCapability> capabilities;

        private TestProvider(String name, Set<GrpcPayloadFilterCapability> capabilities) {
            this.name = name;
            this.capabilities = capabilities;
        }

        @Override
        public boolean supports(GrpcPayloadFilterCapability capability) {
            return capabilities.contains(capability);
        }

        @Override
        public GrpcPayloadJsonConverter create(GrpcPayloadFilterDefinition definition) {
            return name == null ? null : message -> name + definition.getAnonymizePaths();
        }
    }

    /** Found by the service loader, see META-INF/services in the test resources */
    public static class ServiceLoaderProvider extends TestProvider {

        public ServiceLoaderProvider() {
            super("service loader", Set.of(GrpcPayloadFilterCapability.ANONYMIZE));
        }
    }

    private final GrpcPayloadFilterDefinition anonymize = GrpcPayloadFilterDefinition.newBuilder().withAnonymizeKeys("message").build();
    private final GrpcPayloadFilterDefinition anonymizeAndPrune = GrpcPayloadFilterDefinition.newBuilder().withAnonymizeKeys("message").withPruneKeys("status").build();

    private final TestProvider a = new TestProvider("a", Set.of(GrpcPayloadFilterCapability.ANONYMIZE));
    private final TestProvider b = new TestProvider("b", Set.of(GrpcPayloadFilterCapability.ANONYMIZE, GrpcPayloadFilterCapability.PRUNE));

    @Test
    public void selectsFirstProviderWhichSupportsAllFiltering() throws Exception {
        assertThat(convert(GrpcPayloadJsonConverterProviders.create(anonymize, List.of(a, b), List.of()))).isEqualTo("a[$..message]");
        assertThat(convert(GrpcPayloadJsonConverterProviders.create(anonymizeAndPrune, List.of(a, b), List.of()))).isEqualTo("b[$..message]");
    }

    @Test
    public void usesBuiltInProviderIfNoDiscoveredProviderSupportsAllFiltering() throws Exception {
        // discovered providers override the built-in ones
        assertThat(convert(GrpcPayloadJsonConverterProviders.create(anonymize, List.of(a), List.of(b)))).isEqualTo("a[$..message]");

        assertThat(convert(GrpcPayloadJsonConverterProviders.create(anonymizeAndPrune, List.of(a), List.of(b)))).isEqualTo("b[$..message]");
        assertThat(convert(GrpcPayloadJsonConverterProviders.create(anonymize, List.of(), List.of(b)))).isEqualTo("b[$..message]");
    }

    @Test
    public void failsIfNoProviderSupportsAllFiltering() {
        IllegalStateException e = assertThrows(IllegalStateException.class, () -> GrpcPayloadJsonConverterProviders.create(anonymizeAndPrune, List.of(a), List.of()));
        assertThat(e).hasMessageThat().contains("No available payload converter supports [ANONYMIZE, PRUNE]");
        assertThat(e).hasMessageThat().contains("TestProvider does not support [PRUNE]");

        e = assertThrows(IllegalStateException.class, () -> GrpcPayloadJsonConverterProviders.create(anonymize, List.of(), List.of()));
        assertThat(e).hasMessageThat().contains("GrpcPayloadJsonConverterProvider found");
    }

    @Test
    public void failsIfProviderReturnsNull() {
        TestProvider provider = new TestProvider(null, Set.of(GrpcPayloadFilterCapability.ANONYMIZE));
        assertThrows(NullPointerException.class, () -> GrpcPayloadJsonConverterProviders.create(anonymize, List.of(provider), List.of()));
    }

    @Test
    public void createsConverterUsingServiceLoader() throws Exception {
        assertThat(convert(GrpcPayloadJsonConverterProviders.create(filter -> filter.withAnonymizeKeys("message")))).isEqualTo("service loader[$..message]");

        assertThrows(IllegalStateException.class, () -> GrpcPayloadJsonConverterProviders.create(filter -> filter.withAnonymizeKeys("message").withMaxStringLength(16)));
        assertThrows(IllegalArgumentException.class, () -> GrpcPayloadJsonConverterProviders.create(filter -> { }));
    }

    private static String convert(GrpcPayloadJsonConverter converter) throws Exception {
        return converter.convert(GreetingRequest.getDefaultInstance());
    }
}
