package no.entur.logging.cloud.gcp.spring.ai.test;

import static com.google.common.truth.Truth.assertThat;
import static org.mockito.Mockito.mock;

import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.autoconfigure.AutoConfigureAfter;
import org.springframework.boot.autoconfigure.AutoConfigureBefore;
import org.springframework.boot.test.context.assertj.AssertableApplicationContext;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.test.context.runner.ContextConsumer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.zalando.logbook.Sink;

import ch.qos.logback.classic.LoggerContext;
import ch.qos.logback.classic.encoder.PatternLayoutEncoder;
import no.entur.logging.cloud.gcp.spring.ai.test.logbook.AiLogLevelLogstashLogbackSink;
import no.entur.logging.cloud.gcp.spring.ai.test.logbook.AiOndemandLogLevelLogstashLogbackSink;
import no.entur.logging.cloud.logback.logstash.test.ai.AiFileAppender;
import no.entur.logging.cloud.logback.logstash.test.ai.AiLoggingControl;
import no.entur.logging.cloud.logbook.logbook.test.CompositeSink;
import no.entur.logging.cloud.logbook.ondemand.state.HttpMessageState;
import no.entur.logging.cloud.logbook.ondemand.state.RequestHttpMessageStateSupplierSource;
import no.entur.logging.cloud.logbook.ondemand.state.ResponseHttpMessageStateSupplierSource;
import no.entur.logging.cloud.spring.logbook.LogbookLoggingAutoConfiguration;
import no.entur.logging.cloud.spring.logbook.LogbookLoggingCloudProperties;
import no.entur.logging.cloud.spring.logbook.test.LogbookLoggingTestAutoConfiguration;

/**
 * The sink of AI mode, with the auto-configurations in the order they have in an application: the on-demand state suppliers are
 * registered after the AI configuration, as LogbookWebAutoConfiguration does.
 */
class AiLogbookTestAutoConfigurationTest {

    private static final String AI_ENABLED = "entur.logging.ai.enabled";

    /**
     * Registers the on-demand state suppliers in the order LogbookWebAutoConfiguration has with on-demand logging: after the test
     * auto-configurations (it sorts later), before LogbookLoggingAutoConfiguration (which registers the RemoteHttpMessageContextSupplier).
     */
    @Configuration(proxyBeanMethods = false)
    @AutoConfigureAfter(LogbookLoggingTestAutoConfiguration.class)
    @AutoConfigureBefore(LogbookLoggingAutoConfiguration.class)
    static class OndemandStateSuppliers {

        @Bean
        RequestHttpMessageStateSupplierSource requestHttpMessageStateSupplierSource() {
            return () -> () -> HttpMessageState.UNKNOWN;
        }

        @Bean
        ResponseHttpMessageStateSupplierSource responseHttpMessageStateSupplierSource() {
            return () -> () -> HttpMessageState.UNKNOWN;
        }
    }

    private static ApplicationContextRunner runner(boolean ondemand) {
        AutoConfigurations configurations = ondemand
                ? AutoConfigurations.of(AiLogbookTestAutoConfiguration.class, LogbookLoggingTestAutoConfiguration.class, OndemandStateSuppliers.class,
                        LogbookLoggingAutoConfiguration.class)
                : AutoConfigurations.of(AiLogbookTestAutoConfiguration.class, LogbookLoggingTestAutoConfiguration.class,
                        LogbookLoggingAutoConfiguration.class);
        return new ApplicationContextRunner()
                // provided by the GCP modules
                .withBean(LogbookLoggingCloudProperties.class, LogbookLoggingCloudProperties::new)
                .withConfiguration(configurations);
    }

    /** Runs with AI mode on or off: the property, and an AI file written by the logging of this JVM. */
    private static void run(boolean ai, Path directory, ApplicationContextRunner runner, ContextConsumer<AssertableApplicationContext> consumer) {
        String enabled = System.getProperty(AI_ENABLED);
        AiFileAppender appender = null;
        try {
            System.setProperty(AI_ENABLED, Boolean.toString(ai));
            if (ai) {
                LoggerContext context = (LoggerContext) LoggerFactory.getILoggerFactory();
                appender = new AiFileAppender();
                appender.setContext(context);
                appender.setFile(directory.resolve("test.full").toString());
                PatternLayoutEncoder encoder = new PatternLayoutEncoder();
                encoder.setContext(context);
                encoder.setPattern("%msg%n");
                encoder.start();
                appender.setEncoder(encoder);
                appender.start();
            }
            assertThat(AiLoggingControl.isAiActive()).isEqualTo(ai);
            runner.run(consumer);
        } finally {
            if (appender != null) {
                appender.stop();
            }
            if (enabled == null) {
                System.clearProperty(AI_ENABLED);
            } else {
                System.setProperty(AI_ENABLED, enabled);
            }
        }
    }

    private static Sink sink(AssertableApplicationContext context) {
        assertThat(context.getStartupFailure()).isNull();
        assertThat(context.getBeansOfType(Sink.class)).hasSize(1);
        return context.getBean(Sink.class);
    }

    @Test
    void onDemandLoggingUsesTheAiOnDemandSink(@TempDir Path directory) {
        run(true, directory, runner(true), context -> assertThat(sink(context)).isInstanceOf(AiOndemandLogLevelLogstashLogbackSink.class));
    }

    @Test
    void withoutOnDemandLoggingTheAiSinkWritesAtOnce(@TempDir Path directory) {
        run(true, directory, runner(false), context -> {
            assertThat(sink(context)).isInstanceOf(AiLogLevelLogstashLogbackSink.class);
            assertThat(sink(context)).isNotInstanceOf(AiOndemandLogLevelLogstashLogbackSink.class);
        });
    }

    @Test
    void withoutAiModeTheTestStarterSinkIsKept(@TempDir Path directory) {
        run(false, directory, runner(true), context -> assertThat(sink(context)).isInstanceOf(CompositeSink.class));
    }

    @Test
    void aSinkOfTheProjectIsKept(@TempDir Path directory) {
        Sink custom = mock(Sink.class);
        run(true, directory, runner(true).withBean(Sink.class, () -> custom), context -> assertThat(sink(context)).isSameInstanceAs(custom));
    }
}
