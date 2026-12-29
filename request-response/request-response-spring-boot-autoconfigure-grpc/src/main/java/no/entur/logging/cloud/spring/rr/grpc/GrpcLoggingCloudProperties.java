package no.entur.logging.cloud.spring.rr.grpc;

public class GrpcLoggingCloudProperties {

    protected int maxSize;

    protected int maxBodySize;

    public int getMaxSize() {
        return maxSize;
    }

    public void setMaxSize(int maxSize) {
        this.maxSize = maxSize;
    }

    public int getMaxBodySize() {
        return maxBodySize;
    }

    public void setMaxBodySize(int maxBodySize) {
        this.maxBodySize = maxBodySize;
    }

    /**
     * Get the max body size, taking configuration into account.
     *
     * @param configured configured max body size, or -1 if not configured
     * @return the smallest of the configured and supported max body size
     */

    public int getMaxBodySize(int configured) {
        return configured == -1 ? maxBodySize : Math.min(maxBodySize, configured);
    }

}
