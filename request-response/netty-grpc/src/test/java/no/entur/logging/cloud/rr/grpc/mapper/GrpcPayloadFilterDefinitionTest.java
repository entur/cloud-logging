package no.entur.logging.cloud.rr.grpc.mapper;

import org.junit.jupiter.api.Test;

import static com.google.common.truth.Truth.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

public class GrpcPayloadFilterDefinitionTest {

    @Test
    public void testNone() {
        assertThat(GrpcPayloadFilterDefinition.newBuilder().build().isNone()).isTrue();
        assertThat(GrpcPayloadFilterDefinition.newBuilder().withAnonymizeKeys("password").build().isNone()).isFalse();
        assertThat(GrpcPayloadFilterDefinition.newBuilder().withMaxStringLength(16).build().isNone()).isFalse();
    }

    @Test
    public void testKeysAreAnyPaths() {
        GrpcPayloadFilterDefinition filter = GrpcPayloadFilterDefinition.newBuilder()
                .withAnonymizeKeys("password")
                .withPruneKeys("document")
                .build();

        assertThat(filter.getAnonymizePaths()).containsExactly("$..password");
        assertThat(filter.getPrunePaths()).containsExactly("$..document");
    }

    @Test
    public void testEquals() {
        GrpcPayloadFilterDefinition a = GrpcPayloadFilterDefinition.newBuilder().withAnonymizeKeys("password").withMaxStringLength(16).build();
        GrpcPayloadFilterDefinition b = GrpcPayloadFilterDefinition.newBuilder().withAnonymizePaths("$..password").withMaxStringLength(16).build();
        GrpcPayloadFilterDefinition c = GrpcPayloadFilterDefinition.newBuilder().withPruneKeys("password").withMaxStringLength(16).build();

        assertThat(a).isEqualTo(b);
        assertThat(a.hashCode()).isEqualTo(b.hashCode());
        assertThat(a).isNotEqualTo(c);
    }

    @Test
    public void testInvalidConfigurationFailsOnBuild() {
        assertThrows(IllegalArgumentException.class, () -> GrpcPayloadFilterDefinition.newBuilder().withMaxStringLength(-2).build());
    }

    @Test
    public void testCapabilities() {
        assertThat(GrpcPayloadFilterDefinition.newBuilder().build().getCapabilities()).isEmpty();
        assertThat(GrpcPayloadFilterDefinition.newBuilder().withPruneKeys("document").withMaxStringLength(16).build().getCapabilities())
                .containsExactly(GrpcPayloadFilterCapability.PRUNE, GrpcPayloadFilterCapability.MAX_STRING_LENGTH);
        assertThat(GrpcPayloadFilterDefinition.newBuilder().withAnonymizeKeys("password").build().getCapabilities())
                .containsExactly(GrpcPayloadFilterCapability.ANONYMIZE);
    }
}
