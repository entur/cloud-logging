package no.entur.logging.cloud.gcp.spring;

import io.prometheus.metrics.tracer.agent.OpenTelemetryAgentSpanContext;
import io.prometheus.metrics.tracer.common.SpanContext;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Conditional;

/**
 * Puts the current trace and span ID on Prometheus metrics as OpenMetrics exemplars, so a Grafana panel
 * can link a metric to the trace behind it in Cloud Trace.
 *
 * <p>The Prometheus registry adds exemplars when there is a {@link SpanContext} bean. Spring Boot only
 * creates one from a Micrometer Tracing {@code Tracer}, which applications traced by the OpenTelemetry
 * Java agent do not have. This configuration provides one that reads the current span from the agent's
 * own (shaded) API, so the application needs no OpenTelemetry API dependency.
 *
 * <p>Registered when:
 * <ul>
 *   <li>{@code entur.logging.prometheus.exemplars.enabled=true} (opt-in),</li>
 *   <li>{@code micrometer-registry-prometheus} is on the classpath,</li>
 *   <li>the OpenTelemetry Java agent is attached and its API can be used
 *       ({@link OpenTelemetryAgentSpanContext#isAvailable()}), and</li>
 *   <li>there is no other {@link SpanContext} bean (the application's own, or Spring Boot's from a
 *       Micrometer Tracing {@code Tracer}).</li>
 * </ul>
 *
 * <p>Only sampled spans become exemplars. No histogram buckets are needed: timers get an exemplar on
 * their {@code _count} line, and histogram buckets get them too when they are enabled. Exemplars are only
 * written in the OpenMetrics format, which Prometheus asks for first.
 */
@AutoConfiguration(
        afterName = "org.springframework.boot.micrometer.tracing.autoconfigure.prometheus.PrometheusExemplarsAutoConfiguration",
        beforeName = "org.springframework.boot.micrometer.metrics.autoconfigure.export.prometheus.PrometheusMetricsExportAutoConfiguration")
@ConditionalOnClass(name = {
        "io.micrometer.prometheusmetrics.PrometheusMeterRegistry",
        "io.prometheus.metrics.tracer.agent.OpenTelemetryAgentSpanContext"})
@ConditionalOnProperty(name = GcpPrometheusExemplarsAutoConfiguration.ENABLED_PROPERTY, havingValue = "true")
@Conditional(OpenTelemetryAgentSpanContextCondition.class)
public class GcpPrometheusExemplarsAutoConfiguration {

    public static final String ENABLED_PROPERTY = "entur.logging.prometheus.exemplars.enabled";

    @Bean
    @ConditionalOnMissingBean(SpanContext.class)
    public SpanContext openTelemetryAgentSpanContext() {
        return new OpenTelemetryAgentSpanContext();
    }
}
