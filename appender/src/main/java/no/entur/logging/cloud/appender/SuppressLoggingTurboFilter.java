package no.entur.logging.cloud.appender;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.LoggerContext;
import ch.qos.logback.classic.turbo.TurboFilter;
import ch.qos.logback.core.spi.FilterReply;
import org.slf4j.ILoggerFactory;
import org.slf4j.LoggerFactory;
import org.slf4j.Marker;

/**
 * Drops log statements made on a thread while logging is suppressed for it, see {@linkplain #suppress()}.
 * <br><br>
 * For code which might run inside the logging framework, i.e. on an async appender's worker thread: the worker is the
 * only thread which empties the appender's queue, so a log statement made there while the queue is full would block
 * the worker for good, and then every thread which logs.
 * <br><br>
 * Only drops log statements once registered with Logback, see {@linkplain #register()}, so that code which does not need it
 * does not pay for it: Logback consults turbo filters on every log statement.
 */

public class SuppressLoggingTurboFilter extends TurboFilter {

    private static final ThreadLocal<Boolean> SUPPRESSED = new ThreadLocal<>();

    private static final Object LOCK = new Object();

    /**
     * Register this filter with Logback, unless it is already registered.
     * <br><br>
     * Resetting Logback, i.e. reconfiguring it, removes the filter again, so register it after Logback is configured
     * (Spring Boot configures Logback before it creates beans).
     *
     * @return true if the filter is registered, false if SLF4J does not use Logback
     */

    public static boolean register() {
        ILoggerFactory factory = LoggerFactory.getILoggerFactory();
        if (factory instanceof LoggerContext context) {
            register(context);
            return true;
        }
        return false;
    }

    /**
     * Register this filter with a Logback context, unless it is already registered.
     * <br><br>
     * The filter goes first in the context's turbo filter chain, as the chain stops at the first filter which accepts or
     * denies a log statement.
     *
     * @param context Logback context
     */

    public static void register(LoggerContext context) {
        synchronized (LOCK) {
            if (isRegistered(context)) {
                return;
            }
            SuppressLoggingTurboFilter filter = new SuppressLoggingTurboFilter();
            filter.setContext(context);
            filter.start();
            context.getTurboFilterList().add(0, filter);
        }
    }

    public static boolean isRegistered(LoggerContext context) {
        for (TurboFilter filter : context.getTurboFilterList()) {
            if (filter instanceof SuppressLoggingTurboFilter) {
                return true;
            }
        }
        return false;
    }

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
