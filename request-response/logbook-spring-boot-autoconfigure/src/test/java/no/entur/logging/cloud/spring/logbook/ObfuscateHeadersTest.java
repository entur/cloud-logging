package no.entur.logging.cloud.spring.logbook;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.zalando.logbook.Correlation;
import org.zalando.logbook.HeaderFilter;
import org.zalando.logbook.HttpRequest;
import org.zalando.logbook.HttpResponse;
import org.zalando.logbook.Logbook;
import org.zalando.logbook.Origin;
import org.zalando.logbook.Precorrelation;
import org.zalando.logbook.Sink;
import org.zalando.logbook.autoconfigure.LogbookAutoConfiguration;
import org.zalando.logbook.test.MockHttpRequest;
import org.zalando.logbook.test.MockHttpResponse;

import java.io.IOException;
import java.util.concurrent.atomic.AtomicReference;

import static com.google.common.truth.Truth.assertThat;

public class ObfuscateHeadersTest {

    private final CapturingSink sink = new CapturingSink();

    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(LogbookLoggingAutoConfiguration.class, LogbookAutoConfiguration.class))
            // provided by the GCP modules
            .withBean(LogbookLoggingCloudProperties.class, LogbookLoggingCloudProperties::new)
            .withBean(Sink.class, () -> sink);

    @Test
    public void obfuscatesSensitiveHeadersByDefault() {
        contextRunner.run(context -> {
            process(context.getBean(Logbook.class));

            assertThat(sink.request.get().getHeaders().getFirst("Authorization")).isNotEqualTo("secret");
            assertThat(sink.request.get().getHeaders().getFirst("Cookie")).isNotEqualTo("secret");
            assertThat(sink.response.get().getHeaders().getFirst("Set-Cookie")).isNotEqualTo("secret");
            assertThat(sink.request.get().getHeaders().getFirst("x-csrf-token")).isNotEqualTo("secret");
            assertThat(sink.request.get().getHeaders().getFirst("X-Other")).isEqualTo("visible");
        });
    }

    @Test
    public void configuredHeadersAreAppendedToDefaults() {
        contextRunner
                .withPropertyValues("logbook.obfuscate.headers[0]=X-Other")
                .run(context -> {
                    process(context.getBean(Logbook.class));

                    assertThat(sink.request.get().getHeaders().getFirst("X-Other")).isNotEqualTo("visible");
                    assertThat(sink.request.get().getHeaders().getFirst("Authorization")).isNotEqualTo("secret");
                    assertThat(sink.request.get().getHeaders().getFirst("Cookie")).isNotEqualTo("secret");
                    assertThat(sink.response.get().getHeaders().getFirst("Set-Cookie")).isNotEqualTo("secret");
                    assertThat(sink.request.get().getHeaders().getFirst("x-csrf-token")).isNotEqualTo("secret");
                });
    }

    @Test
    public void customHeaderFilterReplacesDefaults() {
        contextRunner
                .withBean(HeaderFilter.class, HeaderFilter::none)
                .run(context -> {
                    process(context.getBean(Logbook.class));

                    assertThat(sink.request.get().getHeaders().getFirst("Authorization")).isEqualTo("secret");
                    assertThat(sink.request.get().getHeaders().getFirst("Cookie")).isEqualTo("secret");
                    assertThat(sink.response.get().getHeaders().getFirst("Set-Cookie")).isEqualTo("secret");
                    assertThat(sink.request.get().getHeaders().getFirst("x-csrf-token")).isEqualTo("secret");
                });
    }

    private void process(Logbook logbook) throws IOException {
        HttpRequest request = MockHttpRequest.create()
                .withOrigin(Origin.REMOTE)
                .withPath("/api/entity")
                .withHeaders(org.zalando.logbook.HttpHeaders.empty()
                        .update("Authorization", "secret")
                        .update("Cookie", "secret")
                        .update("x-csrf-token", "secret")
                        .update("X-Other", "visible"));
        HttpResponse response = MockHttpResponse.create()
                .withOrigin(Origin.LOCAL)
                .withHeaders(org.zalando.logbook.HttpHeaders.empty().update("Set-Cookie", "secret"));

        logbook.process(request).write().process(response).write();
    }

    private static class CapturingSink implements Sink {

        private final AtomicReference<HttpRequest> request = new AtomicReference<>();
        private final AtomicReference<HttpResponse> response = new AtomicReference<>();

        @Override
        public void write(Precorrelation precorrelation, HttpRequest request) {
        }

        @Override
        public void write(Correlation correlation, HttpRequest request, HttpResponse response) {
            this.request.set(request);
            this.response.set(response);
        }
    }
}
