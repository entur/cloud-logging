package no.entur.logging.cloud.gcp.spring.exemplars;

import io.micrometer.tracing.Tracer;
import io.prometheus.metrics.tracer.common.SpanContext;
import no.entur.logging.cloud.gcp.spring.GcpPrometheusExemplarsAutoConfiguration;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.FilteredClassLoader;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.ApplicationContext;

import static com.google.common.truth.Truth.assertThat;

/**
 * Runs with the OpenTelemetry Java agent attached ({@code ./gradlew otelAgentTest}), exporting nothing.
 *
 * <p>{@code micrometer-tracing} and Spring Boot's tracing auto-configuration are on the test classpath without
 * a bridge, so the application also has {@link Tracer#NOOP} and Spring Boot's own exemplar configuration,
 * which on its own would give no exemplars.
 */
@Tag("otel-agent")
@SpringBootTest(
        classes = AbstractPrometheusExemplarsTest.TestApplication.class,
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
                GcpPrometheusExemplarsAutoConfiguration.ENABLED_PROPERTY + "=true",
                "management.endpoints.web.exposure.include=prometheus"
        })
public class PrometheusExemplarsWithAgentTest extends AbstractPrometheusExemplarsTest {

    @Autowired
    private ApplicationContext context;

    @Test
    public void agentIsAvailable() {
        assertThat(OpenTelemetryAgentSpanContext.isAvailable()).isTrue();
    }

    @Test
    public void replacesSpringBootsSpanContextForTheNoopTracer() {
        assertThat(context.getBean(Tracer.class)).isSameInstanceAs(Tracer.NOOP);
        assertThat(context.getBeanNamesForType(SpanContext.class)).hasLength(1);
        assertThat(context.getBean(SpanContext.class)).isInstanceOf(OpenTelemetryAgentSpanContext.class);
    }

    @Test
    public void requestCountCarriesTraceIdAsExemplar() throws Exception {
        assertRequestCountCarriesTraceIdAsExemplar();
    }

    @Test
    public void plainTextFormatHasNoExemplars() throws Exception {
        assertPlainTextFormatHasNoExemplars();
    }

    @Test
    public void disabledByDefault() {
        new ApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(GcpPrometheusExemplarsAutoConfiguration.class))
                .run(ctx -> assertThat(ctx.getBeanNamesForType(SpanContext.class)).isEmpty());
    }

    @Test
    public void agentOnlyWithoutMicrometerTracing() {
        enabledRunner()
                .withClassLoader(new FilteredClassLoader("io.micrometer.tracing"))
                .run(ctx -> assertThat(ctx.getBean(SpanContext.class)).isInstanceOf(OpenTelemetryAgentSpanContext.class));
    }

    @Test
    public void applicationSpanContextWins() {
        SpanContext own = new FixedSpanContext();
        enabledRunner()
                .withBean(SpanContext.class, () -> own)
                .run(ctx -> {
                    assertThat(ctx.getBeanNamesForType(SpanContext.class)).hasLength(1);
                    assertThat(ctx.getBean(SpanContext.class)).isSameInstanceAs(own);
                });
    }

    private static ApplicationContextRunner enabledRunner() {
        return new ApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(GcpPrometheusExemplarsAutoConfiguration.class))
                .withPropertyValues(GcpPrometheusExemplarsAutoConfiguration.ENABLED_PROPERTY + "=true");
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
