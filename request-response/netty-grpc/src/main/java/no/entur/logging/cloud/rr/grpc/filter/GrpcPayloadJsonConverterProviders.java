package no.entur.logging.cloud.rr.grpc.filter;

import no.entur.logging.cloud.rr.grpc.mapper.GrpcPayloadFilterCapability;
import no.entur.logging.cloud.rr.grpc.mapper.GrpcPayloadFilterDefinition;
import no.entur.logging.cloud.rr.grpc.mapper.GrpcPayloadJsonConverter;
import no.entur.logging.cloud.rr.grpc.mapper.GrpcPayloadJsonConverterProvider;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Objects;
import java.util.ServiceLoader;
import java.util.Set;
import java.util.function.Consumer;

/**
 * Selects a provider which supports all the filtering in a definition.
 */

class GrpcPayloadJsonConverterProviders {

    /** Implementations included in this library, used if no provider found by the service loader supports the filtering. None so far. */
    private static final List<GrpcPayloadJsonConverterProvider> BUILT_IN = List.of();

    private GrpcPayloadJsonConverterProviders() {
    }

    static GrpcPayloadJsonConverter create(Consumer<GrpcPayloadFilterDefinition.Builder> filter) {
        GrpcPayloadFilterDefinition.Builder builder = GrpcPayloadFilterDefinition.newBuilder();
        filter.accept(builder);
        return create(builder.build(), ServiceLoader.load(GrpcPayloadJsonConverterProvider.class), BUILT_IN);
    }

    static GrpcPayloadJsonConverter create(GrpcPayloadFilterDefinition definition, Iterable<GrpcPayloadJsonConverterProvider> discovered, List<GrpcPayloadJsonConverterProvider> builtIn) {
        if (definition.isNone()) {
            throw new IllegalArgumentException("Expected filtering");
        }

        List<String> rejected = new ArrayList<>();
        // discovered providers first, so that applications can override the built-in ones
        List<GrpcPayloadJsonConverterProvider> providers = new ArrayList<>();
        discovered.forEach(providers::add);
        providers.addAll(builtIn);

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
