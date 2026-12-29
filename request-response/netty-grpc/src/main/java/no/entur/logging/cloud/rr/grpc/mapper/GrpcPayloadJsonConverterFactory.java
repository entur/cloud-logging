package no.entur.logging.cloud.rr.grpc.mapper;

import no.entur.logging.cloud.rr.grpc.filter.GrpcBodyFilterDefinition;

/**
 * Creates payload converters. Invoked when the logging filters are built, once per definition.
 */

@FunctionalInterface
public interface GrpcPayloadJsonConverterFactory {

    /**
     * Create a converter for a definition. The converter does not have to perform the filtering, or can perform some of it, as long as
     * {@linkplain GrpcPayloadJsonConverter#performs(no.entur.logging.cloud.rr.grpc.filter.GrpcBodyFilterCapability)} tells which;
     * the rest is left to the body filter.
     *
     * @param definition filtering defined for the body, {@linkplain GrpcBodyFilterDefinition#NONE} if none
     * @return converter, never null
     * @throws IllegalArgumentException if the definition is not valid, i.e. contains an invalid path
     */

    GrpcPayloadJsonConverter create(GrpcBodyFilterDefinition definition);

}
