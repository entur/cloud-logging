package no.entur.logging.cloud.rr.grpc.filter;

import org.junit.jupiter.api.Test;

import static com.google.common.truth.Truth.assertThat;

public class DefaultGrpcMetadataFilterTest {

    private final DefaultGrpcMetadataFilter filter = DefaultGrpcMetadataFilter.getInstance();

    @Test
    public void masksCredentialHeaders() {
        for (String key : new String[] {"authorization", "cookie", "set-cookie", "x-csrf-token"}) {
            assertThat(filter.filterMetadataKey(key, "secret")).isEqualTo(FilterUtils.toSHA("secret"));
        }
    }

    @Test
    public void keepsOtherHeaders() {
        assertThat(filter.filterMetadataKey("x-other", "value")).isEqualTo("value");
    }
}
