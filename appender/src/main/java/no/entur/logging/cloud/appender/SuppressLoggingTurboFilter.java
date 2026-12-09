package no.entur.logging.cloud.appender;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.turbo.TurboFilter;
import ch.qos.logback.core.spi.FilterReply;
import org.slf4j.Marker;

/**
 * Drops log statements made on a thread while logging is suppressed for it, see {@linkplain #suppress()}.
 * <br><br>
 * For code which might run inside the logging framework, i.e. on an async appender's worker thread: the worker is the
 * only thread which empties the appender's queue, so a log statement made there while the queue is full would block
 * the worker for good, and then every thread which logs.
 * <br><br>
 * Registered in the starters' Logback configuration; a log statement is only dropped if this filter is registered.
 */

public class SuppressLoggingTurboFilter extends TurboFilter {

    private static final ThreadLocal<Boolean> SUPPRESSED = new ThreadLocal<>();

    /**
     * Suppress logging on the current thread, until {@linkplain #restore(boolean)}.
     *
     * @return whether logging was already suppressed, to pass on to {@linkplain #restore(boolean)}
     */

    public static boolean suppress() {
        if (SUPPRESSED.get() != null) {
            return true;
        }
        SUPPRESSED.set(Boolean.TRUE);
        return false;
    }

    /**
     * Restore logging on the current thread, as it was before {@linkplain #suppress()}.
     *
     * @param suppressed whether logging was already suppressed, as returned by {@linkplain #suppress()}
     */

    public static void restore(boolean suppressed) {
        if (!suppressed) {
            SUPPRESSED.remove();
        }
    }

    public static boolean isSuppressed() {
        return SUPPRESSED.get() != null;
    }

    @Override
    public FilterReply decide(Marker marker, Logger logger, Level level, String format, Object[] params, Throwable t) {
        return SUPPRESSED.get() != null ? FilterReply.DENY : FilterReply.NEUTRAL;
    }
}
