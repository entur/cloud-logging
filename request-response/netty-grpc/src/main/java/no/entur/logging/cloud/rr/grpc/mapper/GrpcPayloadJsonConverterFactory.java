package no.entur.logging.cloud.rr.grpc.mapper;

/**
 * Creates payload converters from filter definitions. Configure per service and/or method using
 * {@code payloadConverterFactoryForService(..)} in
 * {@linkplain no.entur.logging.cloud.rr.grpc.filter.GrpcServerLoggingFilters.Builder} and
 * {@linkplain no.entur.logging.cloud.rr.grpc.filter.GrpcClientLoggingFilters.Builder}.
 */

@FunctionalInterface
public interface GrpcPayloadJsonConverterFactory {

    /**
     * Create a converter which performs the filtering in a definition. The logging filters do not check that it does, so throw an
     * exception for definitions which are not supported.
     *
     * @param definition filtering, see {@linkplain GrpcPayloadFilterDefinition#isNone()} for whether any is defined for the service or method. Always has a max body size.
     * @return converter, never null
     * @throws IllegalArgumentException if the definition is not valid or supported
     */

    GrpcPayloadJsonConverter create(GrpcPayloadFilterDefinition definition);

}
