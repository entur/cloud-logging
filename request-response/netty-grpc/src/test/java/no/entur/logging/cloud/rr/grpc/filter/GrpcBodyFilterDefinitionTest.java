package no.entur.logging.cloud.rr.grpc.filter;

import org.junit.jupiter.api.Test;

import static com.google.common.truth.Truth.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

public class GrpcBodyFilterDefinitionTest {

    @Test
    public void testNone() {
        assertThat(GrpcBodyFilterDefinition.NONE.isNone()).isTrue();
        assertThat(GrpcBodyFilterDefinition.newBuilder().build()).isEqualTo(GrpcBodyFilterDefinition.NONE);
        assertThat(GrpcBodyFilterDefinition.newBuilder().withAnonymizeKeys("password").build().isNone()).isFalse();
        assertThat(GrpcBodyFilterDefinition.newBuilder().withMaxStringLength(16).build().isNone()).isFalse();
    }

    @Test
    public void testKeysAreAnyPaths() {
        GrpcBodyFilterDefinition filter = GrpcBodyFilterDefinition.newBuilder()
                .withAnonymizeKeys("password")
                .withPruneKeys("document")
                .build();

        assertThat(filter.getAnonymizePaths()).containsExactly("$..password");
        assertThat(filter.getPrunePaths()).containsExactly("$..document");
    }

    @Test
    public void testEquals() {
        GrpcBodyFilterDefinition a = GrpcBodyFilterDefinition.newBuilder().withAnonymizeKeys("password").withMaxStringLength(16).build();
        GrpcBodyFilterDefinition b = GrpcBodyFilterDefinition.newBuilder().withAnonymizePaths("$..password").withMaxStringLength(16).build();
        GrpcBodyFilterDefinition c = GrpcBodyFilterDefinition.newBuilder().withPruneKeys("password").withMaxStringLength(16).build();

        assertThat(a).isEqualTo(b);
        assertThat(a.hashCode()).isEqualTo(b.hashCode());
        assertThat(a).isNotEqualTo(c);
    }

    @Test
    public void testInvalidConfigurationFailsOnBuild() {
        assertThrows(IllegalArgumentException.class, () -> GrpcBodyFilterDefinition.newBuilder().withMaxStringLength(-2).build());
    }

    @Test
    public void testCapabilities() {
        assertThat(GrpcBodyFilterDefinition.NONE.getCapabilities()).isEmpty();
        assertThat(GrpcBodyFilterDefinition.newBuilder().withPruneKeys("document").withMaxStringLength(16).build().getCapabilities())
                .containsExactly(GrpcBodyFilterCapability.PRUNE, GrpcBodyFilterCapability.MAX_STRING_LENGTH);
        assertThat(GrpcBodyFilterDefinition.newBuilder().withAnonymizeKeys("password").build().getCapabilities())
                .containsExactly(GrpcBodyFilterCapability.ANONYMIZE);
    }

    @Test
    public void testExistingBodyFiltersDoNotSupportDefinitions() {
        GrpcBodyFilter filter = body -> body;
        for (GrpcBodyFilterCapability capability : GrpcBodyFilterCapability.values()) {
            assertThat(filter.supports(capability)).isFalse();
        }
        assertThrows(UnsupportedOperationException.class, () -> filter.withDefinition(GrpcBodyFilterDefinition.NONE));
    }
}
