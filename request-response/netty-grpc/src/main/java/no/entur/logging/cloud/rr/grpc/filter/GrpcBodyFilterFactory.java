package no.entur.logging.cloud.rr.grpc.filter;

/**
 * Creates body filters. Invoked when the logging filters are built, once per definition.
 */

@FunctionalInterface
public interface GrpcBodyFilterFactory {

    /**
     * Create a body filter for a definition. {@linkplain GrpcBodyFilter#performs(GrpcBodyFilterCapability)} must return true for all
     * the filtering in the definition, otherwise building the logging filters fails.
     *
     * @param definition filtering defined for the body, except what the payload converter performs; {@linkplain GrpcBodyFilterDefinition#NONE} if none
     * @return body filter, never null
     * @throws IllegalArgumentException if the definition is not valid, i.e. contains an invalid path
     */

    GrpcBodyFilter create(GrpcBodyFilterDefinition definition);

}
