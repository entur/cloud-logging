package no.entur.logging.cloud.rr.grpc.mapper;

/**
 * An implementation of filtering converters, available for {@linkplain GrpcPayloadJsonConverter#create(java.util.function.Consumer)}.
 * <br><br>
 * Providers are found using {@linkplain java.util.ServiceLoader}, so list the implementation in
 * {@code META-INF/services/no.entur.logging.cloud.rr.grpc.mapper.GrpcPayloadJsonConverterProvider}.
 */

public interface GrpcPayloadJsonConverterProvider {

    /**
     * Check whether the converters perform a kind of filtering.
     *
     * @param capability kind of filtering
     * @return true if supported
     */

    boolean supports(GrpcPayloadFilterCapability capability);

    /**
     * Create a converter. Only invoked if all the filtering in the definition is supported.
     *
     * @param definition the filtering which the converter must perform
     * @return converter, never null
     * @throws IllegalArgumentException if the definition is not valid, i.e. contains an invalid path
     */

    GrpcPayloadJsonConverter create(GrpcPayloadFilterDefinition definition);

}
