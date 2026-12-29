package no.entur.logging.cloud.rr.grpc.mapper;

/**
 * Kinds of filtering in a {@linkplain GrpcPayloadFilterDefinition}.
 */

public enum GrpcPayloadFilterCapability {

    /** Keep the structure, but replace scalar values. See {@linkplain GrpcPayloadFilterDefinition#getAnonymizePaths()}. */
    ANONYMIZE,

    /** Replace whole values. See {@linkplain GrpcPayloadFilterDefinition#getPrunePaths()}. */
    PRUNE,

    /** Truncate long string values. See {@linkplain GrpcPayloadFilterDefinition#getMaxStringLength()}. */
    MAX_STRING_LENGTH

}
