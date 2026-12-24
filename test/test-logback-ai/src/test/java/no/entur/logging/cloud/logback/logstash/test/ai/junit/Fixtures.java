package no.entur.logging.cloud.logback.logstash.test.ai.junit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.TimeUnit;
import java.util.stream.IntStream;

import no.entur.logging.cloud.appender.scope.DefaultLoggingScope;
import no.entur.logging.cloud.appender.scope.LoggingScopeAsyncAppender;
import no.entur.logging.cloud.appender.scope.LoggingScopeFlushMode;
import no.entur.logging.cloud.appender.scope.LoggingScopeProvider;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.junit.jupiter.api.extension.ConditionEvaluationResult;
import org.junit.jupiter.api.extension.ExecutionCondition;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.slf4j.Logger;

/**
 * Test classes which {@link AiTestExecutionListenerTest} runs with its own launcher. They fail on purpose, so they are disabled in the
 * test run of the build.
 */
public class Fixtures {

    /** Configuration parameter set by the launcher of {@link AiTestExecutionListenerTest}. */
    static final String ENABLED = "entur.logging.ai.test.fixtures";

    /** Logs to the files of the test, not to the logging of the build. */
    static volatile Logger logger;

    @Target(ElementType.TYPE)
    @Retention(RetentionPolicy.RUNTIME)
    @ExtendWith(FixtureCondition.class)
    @interface Fixture {
    }

    static class FixtureCondition implements ExecutionCondition {
        @Override
        public ConditionEvaluationResult evaluateExecutionCondition(ExtensionContext context) {
            return context.getConfigurationParameter(ENABLED).isPresent() ? ConditionEvaluationResult.enabled("fixture")
                    : ConditionEvaluationResult.disabled("only run by AiTestExecutionListenerTest");
        }
    }

    @Fixture
    @TestMethodOrder(MethodOrderer.MethodName.class)
    public static class MixedFixture {

        @Test
        public void a_passesWithoutLogging() {
        }

        @Test
        public void b_logsAndFails() {
            logger.info("loading document");
            logger.warn("document service is slow");
            assertEquals(404, 500);
        }

        @Test
        public void c_logsAndPasses() {
            logger.warn("document service is slow");
            logger.warn("document service is slow");
        }

        @Test
        public void d_failsWithoutLogging() {
            throw new IllegalStateException("outer\nsecond line", new IllegalArgumentException("the root"));
        }

        @Test
        @Disabled
        public void e_disabled() {
        }

        @Test
        public void f_aborted() {
            assumeTrue(false);
        }

        @ParameterizedTest
        @ValueSource(ints = { 1, 2 })
        public void g_parameterized(int value) {
            assertEquals(1, value);
        }

        @Test
        @DisplayName("returns not found")
        public void h_displayName() {
            helper();
        }

        @Test
        public void i_sameFailure() {
            helper();
        }

        private static void helper() {
            throw new UnsupportedOperationException("not yet");
        }
    }

    @Fixture
    public static class ScopedWarningFixture {

        @Test
        public void unexpectedResponse() {
            var context = ((ch.qos.logback.classic.Logger) logger).getLoggerContext();
            var appenders = context.getLogger(Logger.ROOT_LOGGER_NAME).iteratorForAppenders();
            LoggingScopeAsyncAppender appender = null;
            while (appender == null && appenders.hasNext()) {
                if (appenders.next() instanceof LoggingScopeAsyncAppender scoped) {
                    appender = scoped;
                }
            }
            assertNotNull(appender, "no LoggingScopeAsyncAppender on the root logger");
            var scope = new DefaultLoggingScope(event -> true, event -> false, LoggingScopeFlushMode.LAZY, appender);
            // as a request scope: for the events of this thread only
            Thread thread = Thread.currentThread();
            LoggingScopeProvider provider = () -> Thread.currentThread() == thread ? scope : null;
            appender.addScopeProvider(provider);
            try {
                logger.warn("warning inside successful request");
            } finally {
                appender.getScopeProviders().remove(provider);
                scope.write();
            }
            logger.warn("unexpected response");
            assertEquals(404, 200);
        }
    }

    @Fixture
    public static class BrokenSetUpFixture {

        @BeforeAll
        public static void setUp() {
            logger.error("unable to start");
            throw new IllegalStateException("no database");
        }

        @Test
        public void first() {
        }

        @Test
        public void second() {
        }
    }

    /** Two tests which run at the same time: each waits until the other has started, logs, and waits until the other has logged. */
    @Fixture
    @Execution(ExecutionMode.CONCURRENT)
    public static class ParallelFixture {

        private static final CyclicBarrier STARTED = new CyclicBarrier(2);
        private static final CyclicBarrier LOGGED = new CyclicBarrier(2);

        @Test
        public void fails() throws Exception {
            STARTED.await(30, TimeUnit.SECONDS);
            logger.warn("the failing test");
            // an executor of the code under test, for example
            Thread thread = new Thread(() -> logger.warn("from another thread"));
            thread.start();
            thread.join();
            LOGGED.await(30, TimeUnit.SECONDS);
            throw new IllegalStateException("failed");
        }

        @Test
        public void passes() throws Exception {
            STARTED.await(30, TimeUnit.SECONDS);
            logger.warn("the other test");
            LOGGED.await(30, TimeUnit.SECONDS);
        }
    }

    /** Seven tests which fail for the same reason, which is only in the log, and two which pass; all log the same unrelated warning. */
    @Fixture
    public static class SharedCauseFixture {

        private static void store(int document) {
            try {
                throw new IllegalStateException("no connection");
            } catch (IllegalStateException e) {
                logger.warn("Unable to store document " + document, e);
            }
        }

        private static void lookup(int document, boolean stored) {
            logger.warn("Slow response");
            if (stored) {
                return;
            }
            store(document);
            assertEquals("document " + document, null);
        }

        @ParameterizedTest
        @ValueSource(ints = { 1, 2, 3, 4, 5, 6, 7 })
        public void missing(int document) {
            lookup(document, false);
        }

        @ParameterizedTest
        @ValueSource(ints = { 8, 9 })
        public void present(int document) {
            lookup(document, true);
        }
    }

    /** A test whose wrong value is only reported by the class which checks it, without an exception. */
    @Fixture
    public static class CallerFixture {

        @Test
        public void passesAWrongValue() {
            long now = -5;
            assertEquals(true, FixtureChecks.isInRange(now));
        }
    }

    /** Four tests with the same assertion message: two fail after one error, two after another. */
    @Fixture
    @TestMethodOrder(MethodOrderer.MethodName.class)
    public static class SameMessageFixture {

        @Test
        public void a_databaseDown() {
            logger.error("Database is down");
            logger.error("Database is down");
            assertEquals(200, 500);
        }

        @Test
        public void b_databaseDownToo() {
            logger.error("Database is down");
            assertEquals(200, 500);
        }

        @Test
        public void c_cacheFull() {
            logger.error("Cache is full");
            assertEquals(200, 500);
        }

        @Test
        public void d_cacheFullToo() {
            logger.error("Cache is full");
            assertEquals(200, 500);
        }
    }

    /** Logs a warning during its set-up, as a framework does at every Spring context start, and passes. */
    @Fixture
    public static class NoisySetUpFixture {

        @BeforeAll
        public static void setUp() {
            logger.warn("Using a deprecated filter");
        }

        @Test
        public void passes() {
        }
    }

    /** Logs the warning of {@link NoisySetUpFixture} and one of its own during its set-up; its test fails without logging. */
    @Fixture
    public static class NoisySetUpFailingFixture {

        @BeforeAll
        public static void setUp() {
            logger.warn("Using a deprecated filter");
            logger.warn("Cache directory is missing");
        }

        @Test
        public void fails() {
            assertEquals(1, 2);
        }
    }

    /** Logs only the warning of {@link NoisySetUpFixture} during its set-up; its test fails without logging. */
    @Fixture
    public static class OnlyNoisySetUpFailingFixture {

        @BeforeAll
        public static void setUp() {
            logger.warn("Using a deprecated filter");
        }

        @Test
        public void fails() {
            assertEquals(1, 2);
        }
    }

    /** Fifteen tests which fail the same way, and forty which fail each in its own way. */
    @Fixture
    @TestMethodOrder(MethodOrderer.MethodName.class)
    public static class ManyFailuresFixture {

        @ParameterizedTest
        @ValueSource(ints = { 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15 })
        public void a_same(int value) {
            assertEquals(-1, 1);
        }

        @ParameterizedTest
        @MethodSource("values")
        public void b_distinct(int value) {
            assertEquals(0, value);
        }

        static IntStream values() {
            return IntStream.rangeClosed(1, 40);
        }
    }

    /** Fails in the class it calls, as {@link OtherFileFixture} does in another file. */
    @Fixture
    public static class SameCauseFixture {

        @Test
        public void callsBroken() {
            FixtureChecks.broken();
        }
    }

    @Fixture
    public static class PassingFixture {

        @Test
        public void passes() {
        }
    }

    /** Runs a test plan of its own, as a test of a JUnit extension does; the plan is set by {@link AiTestExecutionListenerTest}. */
    @Fixture
    public static class NestedPlanFixture {

        static volatile Runnable nestedPlan;

        @Test
        public void runsAPlanAndFails() {
            logger.warn("before the nested plan");
            nestedPlan.run();
            logger.warn("after the nested plan");
            assertEquals(1, 2);
        }
    }
}
