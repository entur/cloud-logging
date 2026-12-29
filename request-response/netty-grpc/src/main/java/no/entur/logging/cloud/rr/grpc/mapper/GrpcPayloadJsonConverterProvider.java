package no.entur.logging.cloud.rr.grpc.mapper;

/**
 * A factory which is available for all defined filtering, i.e. {@code payloadFilterForService(..)} in
 * {@linkplain no.entur.logging.cloud.rr.grpc.filter.GrpcServerLoggingFilters.Builder} and
 * {@linkplain no.entur.logging.cloud.rr.grpc.filter.GrpcClientLoggingFilters.Builder}, unless a factory is configured for the service or method.
 * <br><br>
 * Providers are found using {@linkplain java.util.ServiceLoader}, so list the implementation in
 * {@code META-INF/services/no.entur.logging.cloud.rr.grpc.mapper.GrpcPayloadJsonConverterProvider}.
 */

public interface GrpcPayloadJsonConverterProvider extends GrpcPayloadJsonConverterFactory {

    /**
     * Check whether the converters perform all the filtering in a definition. If not, the next provider is used.
     *
     * @param definition filtering, always with a max body size
     * @return true if supported
     */

    boolean supports(GrpcPayloadFilterDefinition definition);

}
