package no.entur.logging.cloud.gcp.spring.exemplars;

import io.micrometer.tracing.Span;
import io.micrometer.tracing.TraceContext;
import io.micrometer.tracing.Tracer;
import io.prometheus.metrics.tracer.common.SpanContext;
import org.springframework.beans.factory.BeanFactory;
import org.springframework.beans.factory.ObjectProvider;

/**
 * Reads the current span from a Micrometer Tracing {@link Tracer} (for example with the Brave or OpenTelemetry
 * bridge). Has no current span when there is no {@link Tracer} bean, or when it is {@link Tracer#NOOP}, which
 * Spring Boot registers when {@code micrometer-tracing} is on the classpath without a bridge.
 *
 * <p>Only load this class when {@code io.micrometer:micrometer-tracing} is on the classpath.
 */
public final class MicrometerTracingSpanContext implements SpanContext {

    private final ObjectProvider<Tracer> tracerProvider;

    public MicrometerTracingSpanContext(ObjectProvider<Tracer> tracerProvider) {
        this.tracerProvider = tracerProvider;
    }

    public static MicrometerTracingSpanContext create(BeanFactory beanFactory) {
        return new MicrometerTracingSpanContext(beanFactory.getBeanProvider(Tracer.class));
    }

    private Span currentSpan() {
        Tracer tracer = tracerProvider.getIfAvailable();
        if (tracer == null || tracer == Tracer.NOOP) {
            return null;
        }
        Span span = tracer.currentSpan();
        if (span == null) {
            return null;
        }
        return span;
    }

    private TraceContext currentTraceContext() {
        Span span = currentSpan();
        if (span == null) {
            return null;
        }
        TraceContext context = span.context();
        if (context == null || isBlank(context.traceId()) || isBlank(context.spanId())) {
            return null;
        }
        return context;
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    @Override
    public String getCurrentTraceId() {
        TraceContext context = currentTraceContext();
        return context != null ? context.traceId() : null;
    }

    @Override
    public String getCurrentSpanId() {
        TraceContext context = currentTraceContext();
        return context != null ? context.spanId() : null;
    }

    @Override
    public boolean isCurrentSpanSampled() {
        TraceContext context = currentTraceContext();
        return context != null && Boolean.TRUE.equals(context.sampled());
    }

    @Override
    public void markCurrentSpanAsExemplar() {
        Span span = currentSpan();
        if (span != null) {
            span.tag("exemplar", "true");
        }
    }
}
