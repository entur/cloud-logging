package no.entur.logging.cloud.rr.grpc.filter;

/**
 * Kinds of filtering in a {@linkplain GrpcBodyFilterDefinition}.
 */

public enum GrpcBodyFilterCapability {

    /** Keep the structure, but replace scalar values. See {@linkplain GrpcBodyFilterDefinition#getAnonymizePaths()}. */
    ANONYMIZE,

    /** Replace whole values. See {@linkplain GrpcBodyFilterDefinition#getPrunePaths()}. */
    PRUNE,

    /** Truncate long string values. See {@linkplain GrpcBodyFilterDefinition#getMaxStringLength()}. */
    MAX_STRING_LENGTH

}
