package no.entur.logging.cloud.logback.logstash.test.ai.compact;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.classic.spi.IThrowableProxy;
import ch.qos.logback.classic.spi.LoggingEvent;
import no.entur.logging.cloud.api.DevOpsMarker;
import no.entur.logging.cloud.logback.logstash.test.ai.AiTestMarker;
import no.entur.logging.cloud.logback.logstash.test.ai.ForwardingAppender;
import no.entur.logging.cloud.logback.logstash.test.ai.common.AiAliases;
import no.entur.logging.cloud.logback.logstash.test.ai.common.AiEventId;
import no.entur.logging.cloud.logback.logstash.test.ai.common.AiLevelConverter;
import no.entur.logging.cloud.logback.logstash.test.ai.common.AiText;

import java.nio.CharBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Collapses repeated WARN (and above) events before they reach the attached appenders: the first occurrence is forwarded,
 * later identical ones are dropped and counted, and a single line
 * <code>repeated N more times, N+1 in total (first #id, last #id): message</code> is forwarded when a test starts or ends (a test
 * marker, see {@link AiTestMarker}), when the entry is evicted or when the appender stops. Events are collapsed between test markers only,
 * so that the lines of a test show its own events, with the <code>repeated</code> line within them.
 * The total includes the first occurrence (printed earlier), so that readers do not have to work out whether to add it.
 * <p>
 * Events are identical if level (including the DevOpsLogger error severity, see {@link AiLevelConverter}), logger, message and root
 * cause (if there is an exception) are equal.
 * Memory is bounded: at most {@link #setMaxEntries(int) maxEntries} small entries are kept (least recently used evicted,
 * summary written first, so no counts are lost); for a long message, an entry keeps its start and a SHA-256 hash of the whole. Lower levels are always forwarded.
 * Disable with <code>-Dentur.logging.ai.dedupe=false</code>.
 */
public class DeduplicatingAppender extends ForwardingAppender {

    private static final int MAX_SUMMARY_MESSAGE = 200;

    // longer keys are replaced by their start, length and hash, so that the entries do not keep whole long messages
    static final int MAX_KEY_LENGTH = 1024;

    private static class Entry {
        final Level level;
        final DevOpsMarker devOpsMarker;
        final String loggerName;
        final String message;
        final String firstId;
        String lastId;
        long suppressed;

        Entry(ILoggingEvent event, String id) {
            this.level = event.getLevel();
            this.devOpsMarker = AiLevelConverter.devOpsMarker(event);
            this.loggerName = event.getLoggerName();
            this.message = abbreviate(describe(event));
            this.firstId = id;
            this.lastId = id;
        }
    }

    private int maxEntries = 500;

    private Map<String, Entry> entries;

    private boolean enabled;

    public void setMaxEntries(int maxEntries) {
        this.maxEntries = maxEntries;
    }

    @Override
    public void start() {
        enabled = CompactSettings.isDedupeEnabled();
        entries = new LinkedHashMap<>(16, 0.75f, true) {
            @Override
            protected boolean removeEldestEntry(Map.Entry<String, Entry> eldest) {
                if (size() > maxEntries) {
                    writeSummary(eldest.getValue());
                    return true;
                }
                return false;
            }
        };
        super.start();
    }

    @Override
    protected void append(ILoggingEvent event) {
        if (AiTestMarker.of(event) != null) {
            // a test starts or ends: the repeated events so far are counted before it, and the test shows its own events
            synchronized (this) {
                writeSummaries();
            }
            appenders.appendLoopOnAppenders(event);
            return;
        }
        if (!enabled || !event.getLevel().isGreaterOrEqual(Level.WARN)) {
            appenders.appendLoopOnAppenders(event);
            return;
        }
        String key = key(event);
        String id = AiEventId.idOf(event);
        synchronized (this) {
            Entry entry = entries.get(key);
            if (entry != null) {
                entry.suppressed++;
                entry.lastId = id;
                return;
            }
            entries.put(key, new Entry(event, id));
            appenders.appendLoopOnAppenders(event);
        }
    }

    @Override
    public void stop() {
        synchronized (this) {
            writeSummaries();
        }
        super.stop();
    }

    private void writeSummaries() {
        if (entries != null) {
            entries.values().forEach(this::writeSummary);
            entries.clear();
        }
    }

    private void writeSummary(Entry entry) {
        if (entry.suppressed == 0) {
            return;
        }
        String message = "repeated " + entry.suppressed + " more times, " + (entry.suppressed + 1) + " in total (first #" + entry.firstId + ", last #" + entry.lastId + "): " + entry.message;
        Logger logger = ((ch.qos.logback.classic.LoggerContext) getContext()).getLogger(entry.loggerName);
        LoggingEvent summary = new LoggingEvent(DeduplicatingAppender.class.getName(), logger, entry.level, message, null, null);
        if (entry.devOpsMarker != null) {
            summary.addMarker(entry.devOpsMarker);
        }
        appenders.appendLoopOnAppenders(summary);
        entry.suppressed = 0;
    }

    static String key(ILoggingEvent event) {
        StringBuilder key = new StringBuilder().append(AiLevelConverter.levelOf(event)).append('|').append(event.getLoggerName()).append('|')
                .append(event.getFormattedMessage());
        IThrowableProxy root = rootCause(event.getThrowableProxy());
        if (root != null) {
            key.append('|').append(root.getClassName()).append(':').append(root.getMessage());
        }
        if (key.length() <= MAX_KEY_LENGTH) {
            return key.toString();
        }
        try {
            MessageDigest sha256 = MessageDigest.getInstance("SHA-256");
            sha256.update(StandardCharsets.UTF_8.encode(CharBuffer.wrap(key)));
            return key.substring(0, MAX_KEY_LENGTH) + '|' + key.length() + '|' + HexFormat.of().formatHex(sha256.digest());
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e); // every Java platform has SHA-256
        }
    }

    private static String describe(ILoggingEvent event) {
        IThrowableProxy root = rootCause(event.getThrowableProxy());
        String message = event.getFormattedMessage();
        return root == null ? message : message + " | " + root.getClassName() + ": " + root.getMessage();
    }

    private static IThrowableProxy rootCause(IThrowableProxy throwable) {
        while (throwable != null && throwable.getCause() != null) {
            throwable = throwable.getCause();
        }
        return throwable;
    }

    private static String abbreviate(String message) {
        if (message == null) {
            return "";
        }
        // alias before cutting, so that a UUID is not cut in half (and cut so that an alias is not cut either)
        String singleLine = AiText.squeezeIfLonger(AiAliases.aliasUuids(AiText.singleLine(message)), MAX_SUMMARY_MESSAGE);
        return singleLine.length() > MAX_SUMMARY_MESSAGE ? AiText.cut(singleLine, MAX_SUMMARY_MESSAGE) + "..." : singleLine;
    }
}
