package no.entur.logging.cloud.gcp.spring.exemplars;

import io.prometheus.metrics.tracer.common.SpanContext;

import java.util.List;

/**
 * Uses the first of several span contexts that has a current span, so that exemplars work with whichever
 * tracer the application uses (Micrometer Tracing or the OpenTelemetry Java agent).
 */
public final class FirstAvailableSpanContext implements SpanContext {

    private final List<SpanContext> delegates;

    public FirstAvailableSpanContext(List<SpanContext> delegates) {
        this.delegates = List.copyOf(delegates);
    }

    public List<SpanContext> getDelegates() {
        return delegates;
    }

    private SpanContext current() {
        for (SpanContext delegate : delegates) {
            if (delegate.getCurrentTraceId() != null) {
                return delegate;
            }
        }
        return null;
    }

    @Override
    public String getCurrentTraceId() {
        SpanContext current = current();
        return current != null ? current.getCurrentTraceId() : null;
    }

    @Override
    public String getCurrentSpanId() {
        SpanContext current = current();
        return current != null ? current.getCurrentSpanId() : null;
    }

    @Override
    public boolean isCurrentSpanSampled() {
        SpanContext current = current();
        return current != null && current.isCurrentSpanSampled();
    }

    @Override
    public void markCurrentSpanAsExemplar() {
        SpanContext current = current();
        if (current != null) {
            current.markCurrentSpanAsExemplar();
        }
    }
}
