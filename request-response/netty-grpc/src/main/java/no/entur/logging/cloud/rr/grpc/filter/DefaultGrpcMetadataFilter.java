package no.entur.logging.cloud.rr.grpc.filter;

import java.util.Map;

/**
 *
 * Default filter, masking authorization, cookie and set-cookie fields.
 * Cookies are only relevant when a proxy (i.e. gRPC-Web) forwards browser headers to the service.
 *
 */
public class DefaultGrpcMetadataFilter implements GrpcMetadataFilter {

    private static final DefaultGrpcMetadataFilter INSTANCE = new DefaultGrpcMetadataFilter();

    public static DefaultGrpcMetadataFilter getInstance() {
        return INSTANCE;
    }

    @Override
    public Object filterMetadataKey(String key, Object value) {
        if(key.equals("authorization") || key.equals("cookie") || key.equals("set-cookie")) {
            return FilterUtils.toSHA(value.toString());
        }
        return value;
    }

    @Override
    public Map<String, Object> filterMetadataKeys(Map<String, Object> metadata) {
        return metadata;
    }
}
