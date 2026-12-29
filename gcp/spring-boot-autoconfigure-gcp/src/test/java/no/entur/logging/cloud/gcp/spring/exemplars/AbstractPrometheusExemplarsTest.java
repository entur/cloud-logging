package no.entur.logging.cloud.gcp.spring.exemplars;

import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.test.web.server.LocalServerPort;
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
 * End-to-end checks shared by the tracer setups: a real request, then the Prometheus scrape.
 */
abstract class AbstractPrometheusExemplarsTest {

    static final String OPEN_METRICS = "application/openmetrics-text; version=1.0.0";

    private final HttpClient client = HttpClient.newHttpClient();

    @LocalServerPort
    private int port;

    void assertRequestCountCarriesTraceIdAsExemplar() throws Exception {
        Optional<String> count = requestUntilExemplar("/hello", "http_server_requests_seconds_count{", "uri=\"/hello\"");

        assertWithMessage("expected an http_server_requests_seconds_count line for /hello").that(count.isPresent()).isTrue();
        assertThat(count.get()).contains(" # {");
        assertThat(count.get()).containsMatch("trace_id=\"[0-9a-f]{16,32}\"");
        assertThat(count.get()).containsMatch("span_id=\"[0-9a-f]{16}\"");
    }

    void assertPlainTextFormatHasNoExemplars() throws Exception {
        get("/hello-plain", "*/*");

        String scrape = get("/actuator/prometheus", "text/plain");

        assertThat(scrape).contains("http_server_requests_seconds_count");
        assertThat(scrape).doesNotContain("trace_id=");
    }

    /**
     * Sends requests until the line has an exemplar, for up to 15 seconds. The request timer is recorded just
     * after the client has the response, and the Prometheus client only takes a new exemplar now and then, so
     * a request in another test can delay this one's.
     */
    private Optional<String> requestUntilExemplar(String path, String prefix, String contains) throws Exception {
        Optional<String> line = Optional.empty();
        long deadline = System.currentTimeMillis() + 15_000;
        while (System.currentTimeMillis() < deadline) {
            get(path, "*/*");
            Thread.sleep(100);
            List<String> lines = get("/actuator/prometheus", OPEN_METRICS).lines().toList();
            line = lines.stream().filter(l -> l.startsWith(prefix) && l.contains(contains)).findFirst();
            if (line.isPresent() && line.get().contains(" # {")) {
                return line;
            }
            Thread.sleep(400);
        }
        return line;
    }

    String get(String path, String accept) throws Exception {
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

        @GetMapping("/hello-plain")
        String helloPlain() {
            return "hello";
        }
    }
}
