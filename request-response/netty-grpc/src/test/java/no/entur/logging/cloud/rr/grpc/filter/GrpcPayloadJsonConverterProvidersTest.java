package no.entur.logging.cloud.rr.grpc.filter;

import no.entur.logging.cloud.rr.grpc.mapper.GrpcPayloadFilterDefinition;
import no.entur.logging.cloud.rr.grpc.mapper.GrpcPayloadJsonConverter;
import no.entur.logging.cloud.rr.grpc.mapper.GrpcPayloadJsonConverterProvider;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.google.common.truth.Truth.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

public class GrpcPayloadJsonConverterProvidersTest {

    /** Supports anonymizing, and optionally pruning. Describes the filter instead of converting the message. */
    private static class TestProvider implements GrpcPayloadJsonConverterProvider {

        private final boolean prune;

        private TestProvider(boolean prune) {
            this.prune = prune;
        }

        @Override
        public boolean supports(GrpcPayloadFilterDefinition definition) {
            return definition.getMaxStringLength() == -1 && (prune || definition.getPrunePaths().isEmpty());
        }

        @Override
        public GrpcPayloadJsonConverter create(GrpcPayloadFilterDefinition definition, int maxBodySize) {
            return message -> "service loader" + definition.getAnonymizePaths();
        }
    }

    /** Found by the service loader, see META-INF/services in the test resources */
    public static class ServiceLoaderProvider extends TestProvider {

        public ServiceLoaderProvider() {
            super(false);
        }
    }

    private final GrpcPayloadFilterDefinition anonymize = GrpcPayloadFilterDefinition.newBuilder().withAnonymizeKeys("message").build();
    private final GrpcPayloadFilterDefinition anonymizeAndPrune = GrpcPayloadFilterDefinition.newBuilder().withAnonymizeKeys("message").withPruneKeys("status").build();

    private final TestProvider a = new TestProvider(false);
    private final TestProvider b = new TestProvider(true);

    @Test
    public void findsFirstProviderWhichSupportsDefinition() {
        assertThat(GrpcPayloadJsonConverterProviders.find(anonymize, List.of(a, b), List.of())).isSameInstanceAs(a);
        assertThat(GrpcPayloadJsonConverterProviders.find(anonymizeAndPrune, List.of(a, b), List.of())).isSameInstanceAs(b);
    }

    @Test
    public void usesBuiltInProviderIfNoDiscoveredProviderSupportsDefinition() {
        // discovered providers override the built-in ones
        assertThat(GrpcPayloadJsonConverterProviders.find(anonymize, List.of(a), List.of(b))).isSameInstanceAs(a);

        assertThat(GrpcPayloadJsonConverterProviders.find(anonymizeAndPrune, List.of(a), List.of(b))).isSameInstanceAs(b);
        assertThat(GrpcPayloadJsonConverterProviders.find(anonymize, List.of(), List.of(b))).isSameInstanceAs(b);
    }

    @Test
    public void failsIfNoProviderSupportsDefinition() {
        IllegalStateException e = assertThrows(IllegalStateException.class, () -> GrpcPayloadJsonConverterProviders.find(anonymizeAndPrune, List.of(a), List.of()));
        assertThat(e).hasMessageThat().contains("prunePaths=[$..status]");
        assertThat(e).hasMessageThat().contains("TestProvider");

        assertThrows(IllegalStateException.class, () -> GrpcPayloadJsonConverterProviders.find(anonymize, List.of(), List.of()));
    }

    @Test
    public void findsProviderUsingServiceLoader() {
        assertThat(GrpcPayloadJsonConverterProviders.find(anonymize)).isInstanceOf(ServiceLoaderProvider.class);
        assertThrows(IllegalStateException.class, () -> GrpcPayloadJsonConverterProviders.find(anonymizeAndPrune));
    }
}
