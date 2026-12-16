package no.entur.logging.cloud.gcp.spring.exemplars;

import io.micrometer.tracing.Tracer;
import io.micrometer.tracing.test.simple.SimpleSpan;
import io.micrometer.tracing.test.simple.SimpleTracer;
import io.prometheus.metrics.tracer.common.SpanContext;
import no.entur.logging.cloud.gcp.spring.GcpPrometheusExemplarsAutoConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.FilteredClassLoader;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import static com.google.common.truth.Truth.assertThat;

/**
 * Runs without the OpenTelemetry Java agent (the default test task). See {@link PrometheusExemplarsWithAgentTest}
 * and {@link PrometheusExemplarsWithMicrometerTracingTest} for end-to-end tests with a real tracer.
 */
public class GcpPrometheusExemplarsAutoConfigurationTest {

    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(GcpPrometheusExemplarsAutoConfiguration.class));

    private final ApplicationContextRunner enabled = contextRunner
            .withPropertyValues(GcpPrometheusExemplarsAutoConfiguration.ENABLED_PROPERTY + "=true");

    @Test
    public void noSpanContextByDefault() {
        contextRunner.run(context -> assertThat(context.getBeanNamesForType(SpanContext.class)).isEmpty());
    }

    @Test
    public void noSpanContextWithoutAnyTracer() {
        enabled.withClassLoader(new FilteredClassLoader("io.micrometer.tracing"))
                .run(context -> {
                    assertThat(context.getStartupFailure()).isNull();
                    assertThat(context.getBeanNamesForType(SpanContext.class)).isEmpty();
                });
    }

    @Test
    public void noSpanContextWithoutPrometheus() {
        enabled.withClassLoader(new FilteredClassLoader("io.micrometer.prometheusmetrics", "io.prometheus"))
                .run(context -> {
                    assertThat(context.getStartupFailure()).isNull();
                    assertThat(context.getBeanNamesForType(SpanContext.class)).isEmpty();
                });
    }

    @Test
    public void micrometerTracingSpanContextWhenEnabled() {
        enabled.run(context -> {
            FirstAvailableSpanContext spanContext = context.getBean(FirstAvailableSpanContext.class);
            assertThat(spanContext.getDelegates()).hasSize(1);
            assertThat(spanContext.getDelegates().get(0)).isInstanceOf(MicrometerTracingSpanContext.class);
        });
    }

    @Test
    public void applicationSpanContextWins() {
        SpanContext own = new FixedSpanContext();
        enabled.withBean(SpanContext.class, () -> own)
                .run(context -> {
                    assertThat(context.getBeanNamesForType(SpanContext.class)).hasLength(1);
                    assertThat(context.getBean(SpanContext.class)).isSameInstanceAs(own);
                });
    }

    @Test
    public void readsCurrentMicrometerSpan() {
        SimpleTracer tracer = new SimpleTracer();
        enabled.withBean(Tracer.class, () -> tracer)
                .run(context -> {
                    SpanContext spanContext = context.getBean(SpanContext.class);
                    assertThat(spanContext.getCurrentTraceId()).isNull();
                    assertThat(spanContext.isCurrentSpanSampled()).isFalse();

                    SimpleSpan span = tracer.nextSpan().start();
                    span.context().setSampled(true);
                    try (Tracer.SpanInScope ignored = tracer.withSpan(span)) {
                        assertThat(spanContext.getCurrentTraceId()).isEqualTo(span.context().traceId());
                        assertThat(spanContext.getCurrentSpanId()).isEqualTo(span.context().spanId());
                        assertThat(spanContext.isCurrentSpanSampled()).isTrue();
                        spanContext.markCurrentSpanAsExemplar();
                        assertThat(span.getTags()).containsEntry("exemplar", "true");
                    } finally {
                        span.end();
                    }
                    assertThat(spanContext.getCurrentTraceId()).isNull();
                });
    }

    @Test
    public void noopTracerHasNoCurrentSpan() {
        enabled.withBean(Tracer.class, () -> Tracer.NOOP)
                .run(context -> {
                    SpanContext spanContext = context.getBean(SpanContext.class);
                    assertThat(spanContext.getCurrentTraceId()).isNull();
                    assertThat(spanContext.getCurrentSpanId()).isNull();
                    assertThat(spanContext.isCurrentSpanSampled()).isFalse();
                });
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
