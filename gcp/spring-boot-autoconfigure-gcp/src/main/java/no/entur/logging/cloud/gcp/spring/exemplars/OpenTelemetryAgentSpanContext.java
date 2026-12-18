package no.entur.logging.cloud.gcp.spring.exemplars;

import io.prometheus.metrics.tracer.common.SpanContext;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;

/**
 * Reads the current span from the OpenTelemetry Java agent, through the agent's own (shaded) API.
 *
 * <p>The agent's classes are looked up at runtime, so this library has no OpenTelemetry dependency, and
 * applications that do not use the agent are not affected. Does the same as
 * {@code io.prometheus:prometheus-metrics-tracer-otel-agent}'s {@code OpenTelemetryAgentSpanContext}.
 */
public final class OpenTelemetryAgentSpanContext implements SpanContext {

    private static final String AGENT_TRACE_API = "io.opentelemetry.javaagent.shaded.io.opentelemetry.api.trace.";

    private static final OpenTelemetryAgentSpanContext INSTANCE = create();

    private final MethodHandle currentSpan;
    private final MethodHandle getSpanContext;
    private final MethodHandle setAttribute;
    private final MethodHandle isValid;
    private final MethodHandle getTraceId;
    private final MethodHandle getSpanId;
    private final MethodHandle isSampled;

    private OpenTelemetryAgentSpanContext(ClassLoader classLoader) throws ReflectiveOperationException {
        Class<?> span = Class.forName(AGENT_TRACE_API + "Span", false, classLoader);
        Class<?> spanContext = Class.forName(AGENT_TRACE_API + "SpanContext", false, classLoader);
        MethodHandles.Lookup lookup = MethodHandles.publicLookup();
        currentSpan = lookup.findStatic(span, "current", MethodType.methodType(span));
        getSpanContext = lookup.findVirtual(span, "getSpanContext", MethodType.methodType(spanContext));
        setAttribute = lookup.findVirtual(span, "setAttribute", MethodType.methodType(span, String.class, String.class));
        isValid = lookup.findVirtual(spanContext, "isValid", MethodType.methodType(boolean.class));
        getTraceId = lookup.findVirtual(spanContext, "getTraceId", MethodType.methodType(String.class));
        getSpanId = lookup.findVirtual(spanContext, "getSpanId", MethodType.methodType(String.class));
        isSampled = lookup.findVirtual(spanContext, "isSampled", MethodType.methodType(boolean.class));
    }

    private static OpenTelemetryAgentSpanContext create() {
        try {
            OpenTelemetryAgentSpanContext context = new OpenTelemetryAgentSpanContext(OpenTelemetryAgentSpanContext.class.getClassLoader());
            // Fail here, not on the first metric, if the agent's API is not what we expect. The casts use
            // the same MethodHandle return-type adaptation as the runtime methods below.
            Object span = context.currentSpan.invoke();
            Object spanContext = context.getSpanContext.invoke(span);
            boolean valid = (boolean) context.isValid.invoke(spanContext);
            String traceId = (String) context.getTraceId.invoke(spanContext);
            String spanId = (String) context.getSpanId.invoke(spanContext);
            boolean sampled = (boolean) context.isSampled.invoke(spanContext);
            return context;
        } catch (Throwable e) {
            // No agent attached, or an incompatible agent
            return null;
        }
    }

    /**
     * @return the agent's span context, or {@code null} if the agent is not attached or its API cannot be used
     */
    public static OpenTelemetryAgentSpanContext getIfAvailable() {
        return INSTANCE;
    }

    public static boolean isAvailable() {
        return INSTANCE != null;
    }

    private Object currentSpanContext() {
        try {
            Object context = getSpanContext.invoke(currentSpan.invoke());
            return (boolean) isValid.invoke(context) ? context : null;
        } catch (Throwable e) {
            return null;
        }
    }

    @Override
    public String getCurrentTraceId() {
        Object context = currentSpanContext();
        if (context == null) {
            return null;
        }
        try {
            return (String) getTraceId.invoke(context);
        } catch (Throwable e) {
            return null;
        }
    }

    @Override
    public String getCurrentSpanId() {
        Object context = currentSpanContext();
        if (context == null) {
            return null;
        }
        try {
            return (String) getSpanId.invoke(context);
        } catch (Throwable e) {
            return null;
        }
    }

    @Override
    public boolean isCurrentSpanSampled() {
        Object context = currentSpanContext();
        if (context == null) {
            return false;
        }
        try {
            return (boolean) isSampled.invoke(context);
        } catch (Throwable e) {
            return false;
        }
    }

    @Override
    public void markCurrentSpanAsExemplar() {
        try {
            setAttribute.invoke(currentSpan.invoke(), "exemplar", "true");
        } catch (Throwable e) {
            // ignore
        }
    }
}
