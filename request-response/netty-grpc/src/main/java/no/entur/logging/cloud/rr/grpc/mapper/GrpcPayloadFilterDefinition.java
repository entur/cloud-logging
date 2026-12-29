package no.entur.logging.cloud.rr.grpc.mapper;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * Defines how messages are filtered when converted to JSON, see {@code payloadFilterForService(..)} in
 * {@linkplain no.entur.logging.cloud.rr.grpc.filter.GrpcServerLoggingFilters.Builder} and
 * {@linkplain no.entur.logging.cloud.rr.grpc.filter.GrpcClientLoggingFilters.Builder}:
 * <ul>
 *     <li>anonymize: keep the structure, but replace every scalar value with {@code "*"}</li>
 *     <li>prune: replace the whole value with {@code "[removed]"}</li>
 *     <li>max string length: truncate long string values</li>
 * </ul>
 * Paths refer to the JSON field names of the message, i.e. {@code $.customer.email}, {@code $.*.email} or
 * {@code $..email} (any depth). Keys are field names matched at any depth.
 * <br><br>
 * Immutable.
 */

public final class GrpcPayloadFilterDefinition {

    public static Builder newBuilder() {
        return new Builder();
    }

    public static class Builder {

        private final List<String> anonymizePaths = new ArrayList<>();
        private final List<String> prunePaths = new ArrayList<>();
        private int maxStringLength = -1;

        public Builder withAnonymizePaths(String... paths) {
            return withAnonymizePaths(Arrays.asList(paths));
        }

        public Builder withAnonymizePaths(Collection<String> paths) {
            anonymizePaths.addAll(paths);
            return this;
        }

        public Builder withAnonymizeKeys(String... keys) {
            return withAnonymizeKeys(Arrays.asList(keys));
        }

        public Builder withAnonymizeKeys(Collection<String> keys) {
            for (String key : keys) {
                anonymizePaths.add("$.." + key);
            }
            return this;
        }

        public Builder withPrunePaths(String... paths) {
            return withPrunePaths(Arrays.asList(paths));
        }

        public Builder withPrunePaths(Collection<String> paths) {
            prunePaths.addAll(paths);
            return this;
        }

        public Builder withPruneKeys(String... keys) {
            return withPruneKeys(Arrays.asList(keys));
        }

        public Builder withPruneKeys(Collection<String> keys) {
            for (String key : keys) {
                prunePaths.add("$.." + key);
            }
            return this;
        }

        /**
         * Truncate text and bytes values longer than this.
         *
         * @param maxStringLength max length in characters, or -1 for no limit
         * @return this builder
         */

        public Builder withMaxStringLength(int maxStringLength) {
            this.maxStringLength = maxStringLength;
            return this;
        }

        /**
         * @return the filter
         * @throws IllegalArgumentException if the max string length is out of range
         */

        public GrpcPayloadFilterDefinition build() {
            if (maxStringLength < -1) {
                throw new IllegalArgumentException("Expected -1 or a non-negative max string length, got " + maxStringLength);
            }

            return new GrpcPayloadFilterDefinition(new ArrayList<>(anonymizePaths), new ArrayList<>(prunePaths), maxStringLength);
        }
    }

    private final List<String> anonymizePaths;
    private final List<String> prunePaths;
    private final int maxStringLength;

    private GrpcPayloadFilterDefinition(List<String> anonymizePaths, List<String> prunePaths, int maxStringLength) {
        this.anonymizePaths = Collections.unmodifiableList(anonymizePaths);
        this.prunePaths = Collections.unmodifiableList(prunePaths);
        this.maxStringLength = maxStringLength;
    }

    public List<String> getAnonymizePaths() {
        return anonymizePaths;
    }

    public List<String> getPrunePaths() {
        return prunePaths;
    }

    public int getMaxStringLength() {
        return maxStringLength;
    }

    /**
     * @return the kinds of filtering in this definition
     */

    public Set<GrpcPayloadFilterCapability> getCapabilities() {
        Set<GrpcPayloadFilterCapability> capabilities = EnumSet.noneOf(GrpcPayloadFilterCapability.class);
        if (!anonymizePaths.isEmpty()) {
            capabilities.add(GrpcPayloadFilterCapability.ANONYMIZE);
        }
        if (!prunePaths.isEmpty()) {
            capabilities.add(GrpcPayloadFilterCapability.PRUNE);
        }
        if (maxStringLength != -1) {
            capabilities.add(GrpcPayloadFilterCapability.MAX_STRING_LENGTH);
        }
        return capabilities;
    }

    public boolean isNone() {
        return anonymizePaths.isEmpty() && prunePaths.isEmpty() && maxStringLength == -1;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof GrpcPayloadFilterDefinition)) {
            return false;
        }
        GrpcPayloadFilterDefinition that = (GrpcPayloadFilterDefinition) o;
        return maxStringLength == that.maxStringLength && anonymizePaths.equals(that.anonymizePaths) && prunePaths.equals(that.prunePaths);
    }

    @Override
    public int hashCode() {
        return Objects.hash(anonymizePaths, prunePaths, maxStringLength);
    }

    @Override
    public String toString() {
        return "GrpcPayloadFilterDefinition{anonymizePaths=" + anonymizePaths + ", prunePaths=" + prunePaths + ", maxStringLength=" + maxStringLength + "}";
    }
}
