package no.entur.logging.cloud.logback.logstash.test.ai.compact;

import static com.google.common.truth.Truth.assertThat;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.LoggerContext;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.AppenderBase;
import no.entur.logging.cloud.api.DevOpsMarker;
import no.entur.logging.cloud.logback.logstash.test.ai.AiTestMarker;
import no.entur.logging.cloud.logback.logstash.test.ai.common.AiLevelConverter;

public class DeduplicatingAppenderTest {

    private static class Collector extends AppenderBase<ILoggingEvent> {
        final List<String> lines = new ArrayList<>();

        @Override
        protected void append(ILoggingEvent event) {
            lines.add(AiLevelConverter.levelOf(event) + " " + event.getFormattedMessage());
        }
    }

    @Test
    public void repeatedErrorsAreCollapsedAndCountedOnStop() {
        LoggerContext context = new LoggerContext();
        Collector collector = new Collector();
        collector.setContext(context);
        collector.start();
        DeduplicatingAppender dedup = new DeduplicatingAppender();
        dedup.setContext(context);
        dedup.addAppender(collector);
        dedup.start();
        Logger logger = context.getLogger("test");

        for (int i = 0; i < 5; i++) {
            dedup.doAppend(new ch.qos.logback.classic.spi.LoggingEvent(Logger.class.getName(), logger, Level.ERROR, "failed", new IllegalStateException("x", new NumberFormatException("C")), null));
            dedup.doAppend(new ch.qos.logback.classic.spi.LoggingEvent(Logger.class.getName(), logger, Level.INFO, "info", null, null));
        }
        dedup.doAppend(new ch.qos.logback.classic.spi.LoggingEvent(Logger.class.getName(), logger, Level.WARN, "other", null, null));
        dedup.stop();

        assertThat(collector.lines.stream().filter(l -> l.equals("INFO info")).count()).isEqualTo(5);
        assertThat(collector.lines.stream().filter(l -> l.equals("ERROR failed")).count()).isEqualTo(1);
        assertThat(collector.lines.stream().filter(l -> l.equals("WARN other")).count()).isEqualTo(1);
        assertThat(collector.lines.stream().anyMatch(l -> l.startsWith("ERROR repeated 4 more times, 5 in total (first #") && l.endsWith("failed | java.lang.NumberFormatException: C"))).isTrue();
    }

    @Test
    public void testMarkersWriteTheRepeatedLinesAndStartAgain() {
        LoggerContext context = new LoggerContext();
        Collector collector = new Collector();
        collector.setContext(context);
        collector.start();
        DeduplicatingAppender dedup = new DeduplicatingAppender();
        dedup.setContext(context);
        dedup.addAppender(collector);
        dedup.start();
        Logger logger = context.getLogger("test");

        // during the set-up of the class, then twice in a test, then after it
        dedup.doAppend(new ch.qos.logback.classic.spi.LoggingEvent(Logger.class.getName(), logger, Level.ERROR, "failed", null, null));
        dedup.doAppend(marker(logger, AiTestMarker.start("t2", "T")));
        dedup.doAppend(new ch.qos.logback.classic.spi.LoggingEvent(Logger.class.getName(), logger, Level.ERROR, "failed", null, null));
        dedup.doAppend(new ch.qos.logback.classic.spi.LoggingEvent(Logger.class.getName(), logger, Level.ERROR, "failed", null, null));
        dedup.doAppend(marker(logger, AiTestMarker.end("t2", "T", "FAILED", true)));
        dedup.doAppend(new ch.qos.logback.classic.spi.LoggingEvent(Logger.class.getName(), logger, Level.ERROR, "failed", null, null));
        dedup.stop();

        // the test shows its own event and the repeated line, within its markers
        assertThat(collector.lines.get(0)).isEqualTo("ERROR failed");
        assertThat(collector.lines.get(1)).isEqualTo("INFO ---- #t2 start: T ----");
        assertThat(collector.lines.get(2)).isEqualTo("ERROR failed");
        assertThat(collector.lines.get(3)).matches("ERROR repeated 1 more times, 2 in total \\(first #\\S+, last #\\S+\\): failed");
        assertThat(collector.lines.get(4)).isEqualTo("INFO ---- #t2 end (FAILED): T ----");
        assertThat(collector.lines.get(5)).isEqualTo("ERROR failed");
        assertThat(collector.lines).hasSize(6);
    }

    private static ch.qos.logback.classic.spi.LoggingEvent marker(Logger logger, AiTestMarker marker) {
        ch.qos.logback.classic.spi.LoggingEvent event = new ch.qos.logback.classic.spi.LoggingEvent(Logger.class.getName(), logger, Level.INFO, marker.getLine(), null, null);
        event.addMarker(marker);
        return event;
    }

    @Test
    public void devOpsSeveritiesAreKeptApartAndShown() {
        LoggerContext context = new LoggerContext();
        Collector collector = new Collector();
        collector.setContext(context);
        collector.start();
        DeduplicatingAppender dedup = new DeduplicatingAppender();
        dedup.setContext(context);
        dedup.addAppender(collector);
        dedup.start();
        Logger logger = context.getLogger("test");

        for (int i = 0; i < 2; i++) {
            ch.qos.logback.classic.spi.LoggingEvent tomorrow = new ch.qos.logback.classic.spi.LoggingEvent(Logger.class.getName(), logger, Level.ERROR, "payment failed", null, null);
            tomorrow.addMarker(DevOpsMarker.errorTellMeTomorrow());
            dedup.doAppend(tomorrow);
            ch.qos.logback.classic.spi.LoggingEvent now = new ch.qos.logback.classic.spi.LoggingEvent(Logger.class.getName(), logger, Level.ERROR, "payment failed", null, null);
            now.addMarker(DevOpsMarker.errorWakeMeUpRightNow());
            dedup.doAppend(now);
        }
        dedup.stop();

        assertThat(collector.lines).contains("ERROR(TELL_ME_TOMORROW) payment failed");
        assertThat(collector.lines).contains("ERROR(WAKE_ME_UP_RIGHT_NOW) payment failed");
        assertThat(collector.lines.stream().filter(l -> l.startsWith("ERROR(WAKE_ME_UP_RIGHT_NOW) repeated 1 more times, 2 in total")).count()).isEqualTo(1);
        assertThat(collector.lines.stream().filter(l -> l.startsWith("ERROR(TELL_ME_TOMORROW) repeated 1 more times, 2 in total")).count()).isEqualTo(1);
    }

    @Test
    public void differentMessagesWithTheSameRootCauseAreKept() {
        LoggerContext context = new LoggerContext();
        Collector collector = new Collector();
        collector.setContext(context);
        collector.start();
        DeduplicatingAppender dedup = new DeduplicatingAppender();
        dedup.setContext(context);
        dedup.addAppender(collector);
        dedup.start();
        Logger logger = context.getLogger("test");

        dedup.doAppend(new ch.qos.logback.classic.spi.LoggingEvent(Logger.class.getName(), logger, Level.ERROR, "Could not publish event", new IllegalStateException("refused"), null));
        dedup.doAppend(new ch.qos.logback.classic.spi.LoggingEvent(Logger.class.getName(), logger, Level.ERROR, "Could not update cache", new IllegalStateException("refused"), null));
        dedup.stop();

        assertThat(collector.lines).containsExactly("ERROR Could not publish event", "ERROR Could not update cache");
    }

    @Test
    public void evictedEntriesWriteTheirSummary() {
        LoggerContext context = new LoggerContext();
        Collector collector = new Collector();
        collector.setContext(context);
        collector.start();
        DeduplicatingAppender dedup = new DeduplicatingAppender();
        dedup.setContext(context);
        dedup.setMaxEntries(2);
        dedup.addAppender(collector);
        dedup.start();
        Logger logger = context.getLogger("test");

        for (String message : new String[] { "a", "a", "a", "b", "c" }) {
            dedup.doAppend(new ch.qos.logback.classic.spi.LoggingEvent(Logger.class.getName(), logger, Level.WARN, message, null, null));
        }

        assertThat(collector.lines.stream().anyMatch(l -> l.startsWith("WARN repeated 2 more times, 3 in total (first #") && l.endsWith(": a"))).isTrue();
    }

    @Test
    public void longMessagesAreKeptApartByTheirWholeTextButNotKept() {
        LoggerContext context = new LoggerContext();
        Collector collector = new Collector();
        collector.setContext(context);
        collector.start();
        DeduplicatingAppender dedup = new DeduplicatingAppender();
        dedup.setContext(context);
        dedup.addAppender(collector);
        dedup.start();
        Logger logger = context.getLogger("test");
        String start = "x".repeat(100_000);

        ch.qos.logback.classic.spi.LoggingEvent a = new ch.qos.logback.classic.spi.LoggingEvent(Logger.class.getName(), logger, Level.WARN, start + "a", null, null);
        ch.qos.logback.classic.spi.LoggingEvent b = new ch.qos.logback.classic.spi.LoggingEvent(Logger.class.getName(), logger, Level.WARN, start + "b", null, null);
        dedup.doAppend(a);
        dedup.doAppend(b);
        dedup.doAppend(new ch.qos.logback.classic.spi.LoggingEvent(Logger.class.getName(), logger, Level.WARN, start + "a", null, null));
        dedup.stop();

        // differ only after the start which an entry keeps
        assertThat(collector.lines.stream().filter(l -> l.startsWith("WARN xxx")).count()).isEqualTo(2);
        assertThat(collector.lines.stream().filter(l -> l.startsWith("WARN repeated 1 more times, 2 in total")).count()).isEqualTo(1);

        String key = DeduplicatingAppender.key(a);
        assertThat(key.length()).isLessThan(DeduplicatingAppender.MAX_KEY_LENGTH + 100);
        assertThat(key).isNotEqualTo(DeduplicatingAppender.key(b));
    }
}
