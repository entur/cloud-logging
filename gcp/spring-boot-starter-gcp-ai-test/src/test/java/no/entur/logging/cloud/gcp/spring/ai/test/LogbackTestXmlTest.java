package no.entur.logging.cloud.gcp.spring.ai.test;

import ch.qos.logback.classic.LoggerContext;
import ch.qos.logback.classic.joran.JoranConfigurator;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.classic.util.LogbackMDCAdapter;
import ch.qos.logback.core.Appender;
import ch.qos.logback.core.status.Status;
import ch.qos.logback.core.status.StatusUtil;
import net.logstash.logback.encoder.CompositeJsonEncoder;
import no.entur.logging.cloud.gcp.logback.logstash.StackdriverLogstashEncoder;
import no.entur.logging.cloud.logback.logstash.test.CompositeConsoleAsyncAppenderLogging;
import no.entur.logging.cloud.logback.logstash.test.ai.AiCompositeConsoleAsyncAppenderLogging;
import no.entur.logging.cloud.logback.logstash.test.ai.AiJsonEncoderAppender;
import no.entur.logging.cloud.logback.logstash.test.junit.LogbackTestExtension;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

import static com.google.common.truth.Truth.assertThat;

/** The starter's logback-test.xml with this artifact on the classpath: AI mode only with the flag. */
public class LogbackTestXmlTest {

    /** Finds the encoder as the logging assertions do. */
    private static class EncoderSearch extends LogbackTestExtension {
        CompositeJsonEncoder search(Iterator<Appender<ILoggingEvent>> appenders) {
            return searchCompositeJsonEncoder(appenders);
        }
    }

    @Test
    public void aiModeWithTheFlag(@TempDir Path directory) throws Exception {
        LoggerContext context = configure("true", directory);
        try {
            List<Appender<ILoggingEvent>> appenders = rootAppenders(context);
            assertThat(appenders).hasSize(2);
            assertThat(appenders.get(0)).isInstanceOf(AiCompositeConsoleAsyncAppenderLogging.class);
            assertThat(appenders.get(1)).isInstanceOf(AiJsonEncoderAppender.class);

            assertThat(new EncoderSearch().search(appenders.iterator())).isInstanceOf(StackdriverLogstashEncoder.class);

            context.getLogger(LogbackTestXmlTest.class).warn("Written to the compact file");
            assertThat(new StatusUtil(context).getHighestLevel(0)).isLessThan(Status.ERROR);
        } finally {
            context.stop();
        }
        Path compact = directory.resolve("test." + ProcessHandle.current().pid() + ".compact");
        assertThat(Files.readString(compact, StandardCharsets.UTF_8)).contains("Written to the compact file");
    }

    @Test
    public void consoleWithoutTheFlag(@TempDir Path directory) throws Exception {
        LoggerContext context = configure("false", directory);
        try {
            List<Appender<ILoggingEvent>> appenders = rootAppenders(context);
            assertThat(appenders).hasSize(1);
            assertThat(appenders.get(0).getName()).isEqualTo("STDOUT_ASYNC");
            assertThat(appenders.get(0).getClass()).isEqualTo(CompositeConsoleAsyncAppenderLogging.class);
        } finally {
            context.stop();
        }
        try (var files = Files.list(directory)) {
            assertThat(files.toList()).isEmpty();
        }
    }

    private LoggerContext configure(String enabled, Path directory) throws Exception {
        LoggerContext context = new LoggerContext();
        context.setMDCAdapter(new LogbackMDCAdapter());
        // context properties take precedence over system properties
        context.putProperty("entur.logging.ai.enabled", enabled);
        context.putProperty("entur.logging.ai.file", directory.resolve("test").toString());

        JoranConfigurator configurator = new JoranConfigurator();
        configurator.setContext(context);
        configurator.doConfigure(getClass().getResource("/logback-test.xml"));

        assertThat(new StatusUtil(context).getHighestLevel(0)).isLessThan(Status.ERROR);
        return context;
    }

    private static List<Appender<ILoggingEvent>> rootAppenders(LoggerContext context) {
        List<Appender<ILoggingEvent>> appenders = new ArrayList<>();
        context.getLogger(org.slf4j.Logger.ROOT_LOGGER_NAME).iteratorForAppenders().forEachRemaining(appenders::add);
        return appenders;
    }
}
