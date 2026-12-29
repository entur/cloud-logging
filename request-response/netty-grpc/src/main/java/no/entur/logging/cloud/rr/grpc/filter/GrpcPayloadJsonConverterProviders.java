package no.entur.logging.cloud.rr.grpc.filter;

import no.entur.logging.cloud.rr.grpc.mapper.GrpcPayloadFilterDefinition;
import no.entur.logging.cloud.rr.grpc.mapper.GrpcPayloadJsonConverterProvider;

import java.util.ArrayList;
import java.util.List;
import java.util.ServiceLoader;

/**
 * Selects a provider which supports the filtering in a definition.
 */

class GrpcPayloadJsonConverterProviders {

    /** Implementations included in this library, used if no provider found by the service loader supports the filtering. None so far. */
    private static final List<GrpcPayloadJsonConverterProvider> BUILT_IN = List.of();

    private GrpcPayloadJsonConverterProviders() {
    }

    static GrpcPayloadJsonConverterProvider find(GrpcPayloadFilterDefinition definition) {
        return find(definition, ServiceLoader.load(GrpcPayloadJsonConverterProvider.class), BUILT_IN);
    }

    static GrpcPayloadJsonConverterProvider find(GrpcPayloadFilterDefinition definition, Iterable<GrpcPayloadJsonConverterProvider> discovered, List<GrpcPayloadJsonConverterProvider> builtIn) {
        // discovered providers first, so that applications can override the built-in ones
        List<GrpcPayloadJsonConverterProvider> providers = new ArrayList<>();
        discovered.forEach(providers::add);
        providers.addAll(builtIn);

        for (GrpcPayloadJsonConverterProvider provider : providers) {
            if (provider.supports(definition)) {
                return provider;
            }
        }

        throw new IllegalStateException("No available payload converter supports " + definition + ", tried "
                + providers.stream().map(provider -> provider.getClass().getName()).toList());
    }
}
