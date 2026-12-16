package no.entur.logging.cloud.gcp.spring.exemplars;

import io.prometheus.metrics.tracer.common.SpanContext;
import no.entur.logging.cloud.gcp.spring.GcpPrometheusExemplarsAutoConfiguration;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;

import static com.google.common.truth.Truth.assertThat;

/**
 * Runs with Micrometer Tracing and the Brave bridge, without the OpenTelemetry Java agent
 * ({@code ./gradlew micrometerTracingTest}).
 */
@Tag("micrometer-tracing-brave")
@SpringBootTest(
        classes = AbstractPrometheusExemplarsTest.TestApplication.class,
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
                GcpPrometheusExemplarsAutoConfiguration.ENABLED_PROPERTY + "=true",
                "management.endpoints.web.exposure.include=prometheus",
                "management.tracing.sampling.probability=1.0"
        })
public class PrometheusExemplarsWithMicrometerTracingTest extends AbstractPrometheusExemplarsTest {

    @Autowired
    private ApplicationContext context;

    @Test
    public void readsMicrometerTracing() {
        assertThat(OpenTelemetryAgentSpanContext.isAvailable()).isFalse();
        FirstAvailableSpanContext spanContext = (FirstAvailableSpanContext) context.getBean(SpanContext.class);
        assertThat(spanContext.getDelegates()).hasSize(1);
        assertThat(spanContext.getDelegates().get(0)).isInstanceOf(MicrometerTracingSpanContext.class);
    }

    @Test
    public void requestCountCarriesTraceIdAsExemplar() throws Exception {
        assertRequestCountCarriesTraceIdAsExemplar();
    }

    @Test
    public void plainTextFormatHasNoExemplars() throws Exception {
        assertPlainTextFormatHasNoExemplars();
    }
}
