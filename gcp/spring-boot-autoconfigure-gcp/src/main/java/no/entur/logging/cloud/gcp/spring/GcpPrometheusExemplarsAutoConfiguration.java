package no.entur.logging.cloud.gcp.spring;

import io.prometheus.metrics.tracer.common.SpanContext;
import no.entur.logging.cloud.gcp.spring.exemplars.OpenTelemetryAgentSpanContext;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Condition;
import org.springframework.context.annotation.ConditionContext;
import org.springframework.context.annotation.Conditional;
import org.springframework.core.type.AnnotatedTypeMetadata;

/**
 * Puts the current trace and span ID on Prometheus metrics as OpenMetrics exemplars, so a Grafana panel
 * can link a metric to the trace behind it in Cloud Trace.
 *
 * <p>The Prometheus registry adds exemplars when there is a {@link SpanContext} bean. Spring Boot only
 * creates one from a Micrometer Tracing {@code Tracer}, which applications traced by the OpenTelemetry
 * Java agent do not have. This configuration registers one that reads the current span from the agent's
 * own (shaded) API, so this library and the application need no OpenTelemetry dependency.
 *
 * <p>Registered when:
 * <ul>
 *   <li>{@code entur.logging.prometheus.exemplars.enabled=true} (opt-in),</li>
 *   <li>{@code micrometer-registry-prometheus} is on the classpath,</li>
 *   <li>the OpenTelemetry Java agent is attached and its API can be used, and</li>
 *   <li>the application has no {@link SpanContext} bean of its own.</li>
 * </ul>
 * It runs before Spring Boot's own exemplar configuration, which then backs off: with the agent and
 * {@code micrometer-tracing} without a bridge, Spring Boot's would read the no-op {@code Tracer} and give
 * no exemplars. Without the agent, Spring Boot's works as before (for example with a Micrometer Tracing bridge).
 *
 * <p>Only sampled spans become exemplars. No histogram buckets are needed: timers get an exemplar on
 * their {@code _count} line, and histogram buckets get them too when they are enabled. Exemplars are only
 * written in the OpenMetrics format, which Prometheus asks for first.
 */
@AutoConfiguration(beforeName = {
        "org.springframework.boot.micrometer.tracing.autoconfigure.prometheus.PrometheusExemplarsAutoConfiguration",
        "org.springframework.boot.micrometer.metrics.autoconfigure.export.prometheus.PrometheusMetricsExportAutoConfiguration"})
@ConditionalOnClass(name = {
        "io.micrometer.prometheusmetrics.PrometheusMeterRegistry",
        "io.prometheus.metrics.tracer.common.SpanContext"})
@ConditionalOnProperty(name = GcpPrometheusExemplarsAutoConfiguration.ENABLED_PROPERTY, havingValue = "true")
@Conditional(GcpPrometheusExemplarsAutoConfiguration.AgentAvailableCondition.class)
public class GcpPrometheusExemplarsAutoConfiguration {

    public static final String ENABLED_PROPERTY = "entur.logging.prometheus.exemplars.enabled";

    @Bean
    @ConditionalOnMissingBean(SpanContext.class)
    public SpanContext prometheusExemplarsSpanContext() {
        return OpenTelemetryAgentSpanContext.getIfAvailable();
    }

    /**
     * Matches when the OpenTelemetry Java agent is attached and its API can be used.
     */
    static class AgentAvailableCondition implements Condition {
        @Override
        public boolean matches(ConditionContext context, AnnotatedTypeMetadata metadata) {
            return OpenTelemetryAgentSpanContext.isAvailable();
        }
    }
}
