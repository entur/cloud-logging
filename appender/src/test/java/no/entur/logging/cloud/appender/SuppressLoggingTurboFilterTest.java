package no.entur.logging.cloud.appender;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.LoggerContext;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.classic.turbo.TurboFilter;
import ch.qos.logback.classic.util.LogbackMDCAdapter;
import ch.qos.logback.core.AppenderBase;
import ch.qos.logback.core.read.ListAppender;
import ch.qos.logback.core.spi.FilterReply;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.Marker;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static com.google.common.truth.Truth.assertThat;

public class SuppressLoggingTurboFilterTest {

    private final LoggerContext context = new LoggerContext();

    private final Logger logger = context.getLogger("test");

    @BeforeEach
    public void addFilter() {
        context.setMDCAdapter(new LogbackMDCAdapter());

        SuppressLoggingTurboFilter.register(context);
    }

    @AfterEach
    public void stop() {
        context.stop();
    }

    @Test
    public void dropsLogStatementsWhileSuppressed() {
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.setContext(context);
        appender.start();
        logger.addAppender(appender);

        logger.info("before");
        boolean suppressed = SuppressLoggingTurboFilter.suppress();
        try {
            assertThat(SuppressLoggingTurboFilter.isSuppressed()).isTrue();
            logger.info("while suppressed");
        } finally {
            SuppressLoggingTurboFilter.restore(suppressed);
        }
        logger.info("after");

        assertThat(SuppressLoggingTurboFilter.isSuppressed()).isFalse();
        assertThat(appender.list.stream().map(ILoggingEvent::getFormattedMessage).toList()).containsExactly("before", "after").inOrder();
    }

    @Test
    public void registersOnce() {
        SuppressLoggingTurboFilter.register(context);

        assertThat(context.getTurboFilterList()).hasSize(1);
        assertThat(SuppressLoggingTurboFilter.isRegistered(context)).isTrue();
    }

    @Test
    public void registersFirstSoThatAnEarlierAcceptingFilterDoesNotLetLogStatementsThrough() {
        LoggerContext other = new LoggerContext();
        TurboFilter accepting = new TurboFilter() {
            @Override
            public FilterReply decide(Marker marker, Logger logger, Level level, String format, Object[] params, Throwable t) {
                return FilterReply.ACCEPT;
            }
        };
        accepting.setContext(other);
        accepting.start();
        other.addTurboFilter(accepting);

        SuppressLoggingTurboFilter.register(other);

        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.setContext(other);
        appender.start();
        Logger otherLogger = other.getLogger("test");
        otherLogger.addAppender(appender);

        boolean suppressed = SuppressLoggingTurboFilter.suppress();
        try {
            otherLogger.info("while suppressed");
        } finally {
            SuppressLoggingTurboFilter.restore(suppressed);
        }
        otherLogger.info("after");

        assertThat(other.getTurboFilterList().get(0)).isInstanceOf(SuppressLoggingTurboFilter.class);
        assertThat(appender.list.stream().map(ILoggingEvent::getFormattedMessage).toList()).containsExactly("after");
    }

    @Test
    public void doesNotDropLogStatementsUnlessRegistered() {
        LoggerContext unregistered = new LoggerContext();
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.setContext(unregistered);
        appender.start();
        Logger unregisteredLogger = unregistered.getLogger("test");
        unregisteredLogger.addAppender(appender);

        boolean suppressed = SuppressLoggingTurboFilter.suppress();
        try {
            unregisteredLogger.info("while suppressed");
        } finally {
            SuppressLoggingTurboFilter.restore(suppressed);
        }

        assertThat(appender.list).hasSize(1);
    }

    @Test
    public void nestedRestoreKeepsOuterSuppression() {
        boolean outer = SuppressLoggingTurboFilter.suppress();
        try {
            boolean inner = SuppressLoggingTurboFilter.suppress();
            SuppressLoggingTurboFilter.restore(inner);

            assertThat(SuppressLoggingTurboFilter.isSuppressed()).isTrue();
        } finally {
            SuppressLoggingTurboFilter.restore(outer);
        }
        assertThat(SuppressLoggingTurboFilter.isSuppressed()).isFalse();
    }

    @Test
    public void asyncAppenderWorkerDoesNotWaitForSpaceInItsOwnQueue() throws Exception {
        AsyncAppender asyncAppender = new AsyncAppender();
        asyncAppender.setContext(context);
        asyncAppender.setName("ASYNC");
        asyncAppender.setQueueSize(1);

        List<String> written = new CopyOnWriteArrayList<>();
        CountDownLatch firstWritten = new CountDownLatch(1);

        AppenderBase<ILoggingEvent> delegate = new AppenderBase<>() {
            @Override
            protected void append(ILoggingEvent event) {
                written.add(event.getFormattedMessage());
                if (event.getFormattedMessage().equals("first")) {
                    // i.e. code which runs on the worker while it writes a log statement, and logs more than fits in the queue
                    boolean suppressed = SuppressLoggingTurboFilter.suppress();
                    try {
                        for (int i = 0; i < 3; i++) {
                            logger.info("from worker " + i);
                        }
                    } finally {
                        SuppressLoggingTurboFilter.restore(suppressed);
                    }
                    firstWritten.countDown();
                }
            }
        };
        delegate.setContext(context);
        delegate.start();

        asyncAppender.addAppender(delegate);
        asyncAppender.start();
        context.getLogger(Logger.ROOT_LOGGER_NAME).addAppender(asyncAppender);

        logger.info("first");

        assertThat(firstWritten.await(10, TimeUnit.SECONDS)).isTrue();
        assertThat(written).containsExactly("first");
    }
}
