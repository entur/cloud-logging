package no.entur.logging.cloud.gcp.spring.exemplars;

import io.prometheus.metrics.tracer.agent.OpenTelemetryAgentSpanContext;
import io.prometheus.metrics.tracer.common.SpanContext;
import no.entur.logging.cloud.gcp.spring.GcpPrometheusExemplarsAutoConfiguration;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;
import java.util.Optional;

import static com.google.common.truth.Truth.assertThat;
import static com.google.common.truth.Truth.assertWithMessage;

/**
 * Runs with the OpenTelemetry Java agent attached ({@code ./gradlew otelAgentTest}), exporting nothing.
 */
@Tag("otel-agent")
@SpringBootTest(
        classes = PrometheusExemplarsWithAgentTest.TestApplication.class,
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
                GcpPrometheusExemplarsAutoConfiguration.ENABLED_PROPERTY + "=true",
                "management.endpoints.web.exposure.include=prometheus"
        })
public class PrometheusExemplarsWithAgentTest {

    private static final String OPEN_METRICS = "application/openmetrics-text; version=1.0.0";

    private final HttpClient client = HttpClient.newHttpClient();

    @LocalServerPort
    private int port;

    @Autowired
    private ApplicationContext context;

    @Test
    public void agentSpanContextIsRegistered() {
        assertThat(context.getBean(SpanContext.class)).isInstanceOf(OpenTelemetryAgentSpanContext.class);
    }

    @Test
    public void requestCountCarriesTraceIdAsExemplar() throws Exception {
        get("/hello", "*/*");

        Optional<String> count = awaitLine("http_server_requests_seconds_count{", "uri=\"/hello\"");

        assertWithMessage("expected an http_server_requests_seconds_count line for /hello").that(count.isPresent()).isTrue();
        assertThat(count.get()).contains(" # {");
        assertThat(count.get()).containsMatch("trace_id=\"[0-9a-f]{32}\"");
        assertThat(count.get()).containsMatch("span_id=\"[0-9a-f]{16}\"");
    }

    @Test
    public void plainTextFormatHasNoExemplars() throws Exception {
        get("/hello", "*/*");

        String scrape = get("/actuator/prometheus", "text/plain");

        assertThat(scrape).contains("http_server_requests_seconds_count");
        assertThat(scrape).doesNotContain("trace_id=");
    }

    @Test
    public void disabledByDefault() {
        new ApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(GcpPrometheusExemplarsAutoConfiguration.class))
                .run(ctx -> assertThat(ctx.getBeanNamesForType(SpanContext.class)).isEmpty());
    }

    @Test
    public void applicationSpanContextWins() {
        SpanContext own = new FixedSpanContext();
        new ApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(GcpPrometheusExemplarsAutoConfiguration.class))
                .withPropertyValues(GcpPrometheusExemplarsAutoConfiguration.ENABLED_PROPERTY + "=true")
                .withBean(SpanContext.class, () -> own)
                .run(ctx -> {
                    assertThat(ctx.getBeanNamesForType(SpanContext.class)).hasLength(1);
                    assertThat(ctx.getBean(SpanContext.class)).isSameInstanceAs(own);
                });
    }

    @Test
    public void agentSpanContextWhenEnabled() {
        new ApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(GcpPrometheusExemplarsAutoConfiguration.class))
                .withPropertyValues(GcpPrometheusExemplarsAutoConfiguration.ENABLED_PROPERTY + "=true")
                .run(ctx -> assertThat(ctx.getBean(SpanContext.class)).isInstanceOf(OpenTelemetryAgentSpanContext.class));
    }

    /**
     * Polls the OpenMetrics scrape briefly: the request timer is recorded when the server observation stops,
     * which can be just after the client has the response.
     */
    private Optional<String> awaitLine(String prefix, String contains) throws Exception {
        for (int i = 0; i < 50; i++) {
            List<String> lines = get("/actuator/prometheus", OPEN_METRICS).lines().toList();
            Optional<String> line = lines.stream().filter(l -> l.startsWith(prefix) && l.contains(contains)).findFirst();
            if (line.isPresent() && line.get().contains(" # {")) {
                return line;
            }
            if (i == 49) {
                return line;
            }
            Thread.sleep(100);
        }
        return Optional.empty();
    }

    private String get(String path, String accept) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .header("Accept", accept)
                .GET()
                .build();
        HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
        assertWithMessage("GET %s", path).that(response.statusCode()).isEqualTo(200);
        return response.body();
    }

    @SpringBootConfiguration(proxyBeanMethods = false)
    @EnableAutoConfiguration
    @Import(HelloController.class)
    static class TestApplication {

        @Bean
        SecurityFilterChain permitAll(HttpSecurity http) throws Exception {
            return http.authorizeHttpRequests(requests -> requests.anyRequest().permitAll()).build();
        }
    }

    @RestController
    static class HelloController {
        @GetMapping("/hello")
        String hello() {
            return "hello";
        }
    }

    private static class FixedSpanContext implements SpanContext {
        @Override
        public String getCurrentTraceId() {
            return "4bf92f3577b34da6a3ce929d0e0e4736";
        }

        @Override
        public String getCurrentSpanId() {
            return "00f067aa0ba902b7";
        }

        @Override
        public boolean isCurrentSpanSampled() {
            return true;
        }

        @Override
        public void markCurrentSpanAsExemplar() {
        }
    }
}
