package no.entur.logging.cloud.gcp.spring;

import io.prometheus.metrics.tracer.common.SpanContext;
import no.entur.logging.cloud.gcp.spring.exemplars.FirstAvailableSpanContext;
import no.entur.logging.cloud.gcp.spring.exemplars.MicrometerTracingSpanContext;
import no.entur.logging.cloud.gcp.spring.exemplars.OpenTelemetryAgentSpanContext;
import org.springframework.beans.factory.config.ConfigurableBeanFactory;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Condition;
import org.springframework.context.annotation.ConditionContext;
import org.springframework.context.annotation.Conditional;
import org.springframework.core.type.AnnotatedTypeMetadata;
import org.springframework.util.ClassUtils;

import java.util.ArrayList;
import java.util.List;

/**
 * Puts the current trace and span ID on Prometheus metrics as OpenMetrics exemplars, so a Grafana panel
 * can link a metric to the trace behind it.
 *
 * <p>The Prometheus registry adds exemplars when there is a {@link SpanContext} bean. This configuration
 * registers one that reads the current span from whichever tracer the application has, in this order:
 * <ol>
 *   <li>Micrometer Tracing: a {@code Tracer} bean that is not {@code Tracer.NOOP}, for example with the
 *       Brave or OpenTelemetry bridge;</li>
 *   <li>the OpenTelemetry Java agent, read through the agent's own API, so the application needs no
 *       OpenTelemetry dependency.</li>
 * </ol>
 * Neither is required: without them, no bean is registered and this library works as before.
 *
 * <p>Registered when:
 * <ul>
 *   <li>{@code entur.logging.prometheus.exemplars.enabled=true} (opt-in),</li>
 *   <li>{@code micrometer-registry-prometheus} is on the classpath,</li>
 *   <li>{@code micrometer-tracing} is on the classpath or the OpenTelemetry Java agent is attached, and</li>
 *   <li>the application has no {@link SpanContext} bean of its own.</li>
 * </ul>
 * It runs before Spring Boot's own exemplar configuration, which then backs off. Spring Boot's only reads
 * Micrometer Tracing, so with the agent and {@code micrometer-tracing} without a bridge it would give no
 * exemplars at all.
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
@Conditional(GcpPrometheusExemplarsAutoConfiguration.TracerAvailableCondition.class)
public class GcpPrometheusExemplarsAutoConfiguration {

    public static final String ENABLED_PROPERTY = "entur.logging.prometheus.exemplars.enabled";

    private static final String MICROMETER_TRACER = "io.micrometer.tracing.Tracer";

    @Bean
    @ConditionalOnMissingBean(SpanContext.class)
    public SpanContext prometheusExemplarsSpanContext(ConfigurableBeanFactory beanFactory) {
        List<SpanContext> delegates = new ArrayList<>();
        if (isMicrometerTracingPresent(beanFactory.getBeanClassLoader())) {
            delegates.add(MicrometerTracingSpanContext.create(beanFactory));
        }
        OpenTelemetryAgentSpanContext agent = OpenTelemetryAgentSpanContext.getIfAvailable();
        if (agent != null) {
            delegates.add(agent);
        }
        return new FirstAvailableSpanContext(delegates);
    }

    private static boolean isMicrometerTracingPresent(ClassLoader classLoader) {
        return ClassUtils.isPresent(MICROMETER_TRACER, classLoader);
    }

    /**
     * Matches when there is a tracer to read spans from: {@code micrometer-tracing} on the classpath, or the
     * OpenTelemetry Java agent attached.
     */
    static class TracerAvailableCondition implements Condition {
        @Override
        public boolean matches(ConditionContext context, AnnotatedTypeMetadata metadata) {
            return isMicrometerTracingPresent(context.getClassLoader()) || OpenTelemetryAgentSpanContext.isAvailable();
        }
    }
}
