package no.entur.logging.cloud.logback.logstash.test.ai;

import static com.google.common.truth.Truth.assertThat;
import static org.mockito.ArgumentMatchers.any;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.LoggerContext;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.classic.spi.LoggingEvent;
import ch.qos.logback.classic.util.LogbackMDCAdapter;
import ch.qos.logback.core.AppenderBase;

public class AiCompositeConsoleAsyncAppenderLoggingTest {

    private final List<String> written = new CopyOnWriteArrayList<>();

    private AiCompositeConsoleAsyncAppenderLogging appender(LoggerContext context) {
        context.setMDCAdapter(new LogbackMDCAdapter());
        AppenderBase<ILoggingEvent> collector = new AppenderBase<>() {
            @Override
            protected void append(ILoggingEvent event) {
                written.add(event.getFormattedMessage());
            }
        };
        collector.setContext(context);
        collector.start();
        AiCompositeConsoleAsyncAppenderLogging async = new AiCompositeConsoleAsyncAppenderLogging();
        async.setContext(context);
        async.setDiscardingThreshold(0);
        async.setMaxFlushTime(0);
        async.addAppender(collector);
        async.start();
        return async;
    }

    @Test
    public void anErrorWhileKeepingTheEventForTheSummaryLosesNoEvent() {
        LoggerContext context = new LoggerContext();
        AiCompositeConsoleAsyncAppenderLogging async = appender(context);

        try (MockedStatic<AiTestEvents> events = Mockito.mockStatic(AiTestEvents.class)) {
            events.when(() -> AiTestEvents.logged(any())).thenThrow(new IllegalStateException("a bug"));
            async.doAppend(new LoggingEvent("f", context.getLogger("x"), Level.WARN, "still written", null, null));
        }
        // writes the queued events
        async.stop();

        assertThat(written).containsExactly("still written");
    }

    @Test
    public void anEventWithoutLoggerNameIsKeptForTheSummary() {
        LoggerContext context = new LoggerContext();
        AiCompositeConsoleAsyncAppenderLogging async = appender(context);
        LoggingEvent event = new LoggingEvent("f", context.getLogger("x"), Level.WARN, "without logger name", null, null);
        event.setLoggerName(null);

        AiTestEvents.enable();
        String previous = AiTestThread.set("t-without-logger-name");
        try {
            async.doAppend(event);
        } finally {
            AiTestThread.restore(previous);
        }
        // writes the queued events
        async.stop();

        assertThat(written).containsExactly("without logger name");
        List<AiTestEvents.Line> lines = AiTestEvents.of("t-without-logger-name", true).lines();
        assertThat(lines).hasSize(1);
        assertThat(lines.get(0).toString()).contains("without logger name");
    }
}
