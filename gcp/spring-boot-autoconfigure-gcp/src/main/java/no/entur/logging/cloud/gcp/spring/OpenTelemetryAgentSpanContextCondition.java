package no.entur.logging.cloud.gcp.spring;

import io.prometheus.metrics.tracer.agent.OpenTelemetryAgentSpanContext;
import org.springframework.context.annotation.Condition;
import org.springframework.context.annotation.ConditionContext;
import org.springframework.core.type.AnnotatedTypeMetadata;

/**
 * Condition that matches when the OpenTelemetry Java agent is attached and its shaded API can be used to
 * read the current span. Stricter than {@link NoOpenTelemetryAgentCondition}'s agent check: it also rejects
 * an agent whose API is incompatible.
 */
public class OpenTelemetryAgentSpanContextCondition implements Condition {
    @Override
    public boolean matches(ConditionContext context, AnnotatedTypeMetadata metadata) {
        return OpenTelemetryAgentSpanContext.isAvailable();
    }
}
