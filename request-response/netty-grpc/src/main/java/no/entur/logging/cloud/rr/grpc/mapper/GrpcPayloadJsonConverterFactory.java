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
     * @param definition filtering, {@linkplain GrpcPayloadFilterDefinition#NONE} if not defined for the service or method
     * @param maxBodySize max length of the (filtered) JSON. Larger bodies are omitted regardless of the converter, so this is for avoiding
     *                    unnecessary work, i.e. by not converting too large messages, or by stopping when the size is exceeded.
     * @return converter, never null
     * @throws IllegalArgumentException if the definition is not valid or supported
     */

    GrpcPayloadJsonConverter create(GrpcPayloadFilterDefinition definition, int maxBodySize);

}
