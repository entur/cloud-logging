package no.entur.logging.cloud.gcp.spring.exemplars;

import io.prometheus.metrics.tracer.common.SpanContext;
import no.entur.logging.cloud.gcp.spring.GcpPrometheusExemplarsAutoConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import static com.google.common.truth.Truth.assertThat;

/**
 * Runs without the OpenTelemetry Java agent (the default test task). See {@link PrometheusExemplarsWithAgentTest}
 * for the tests with the agent attached.
 */
public class GcpPrometheusExemplarsAutoConfigurationTest {

    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(GcpPrometheusExemplarsAutoConfiguration.class));

    @Test
    public void noSpanContextByDefault() {
        contextRunner.run(context -> assertThat(context.getBeanNamesForType(SpanContext.class)).isEmpty());
    }

    @Test
    public void noSpanContextWithoutAgent() {
        contextRunner
                .withPropertyValues(GcpPrometheusExemplarsAutoConfiguration.ENABLED_PROPERTY + "=true")
                .run(context -> assertThat(context.getBeanNamesForType(SpanContext.class)).isEmpty());
    }
}
