package no.entur.logging.cloud.rr.grpc.mapper;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * Selects a provider which supports all the filtering in a definition.
 */

class GrpcPayloadJsonConverterProviders {

    private GrpcPayloadJsonConverterProviders() {
    }

    static GrpcPayloadJsonConverter create(GrpcPayloadFilterDefinition definition, Iterable<GrpcPayloadJsonConverterProvider> providers) {
        if (definition.isNone()) {
            throw new IllegalArgumentException("Expected filtering");
        }

        List<String> rejected = new ArrayList<>();
        for (GrpcPayloadJsonConverterProvider provider : providers) {
            Set<GrpcPayloadFilterCapability> unsupported = EnumSet.noneOf(GrpcPayloadFilterCapability.class);
            for (GrpcPayloadFilterCapability capability : definition.getCapabilities()) {
                if (!provider.supports(capability)) {
                    unsupported.add(capability);
                }
            }
            if (unsupported.isEmpty()) {
                return Objects.requireNonNull(provider.create(definition), () -> provider.getClass().getName() + " returned null");
            }
            rejected.add(provider.getClass().getName() + " does not support " + unsupported);
        }

        throw new IllegalStateException("No available payload converter supports " + definition.getCapabilities() + ": "
                + (rejected.isEmpty() ? "no " + GrpcPayloadJsonConverterProvider.class.getName() + " found" : String.join(", ", rejected)));
    }
}
