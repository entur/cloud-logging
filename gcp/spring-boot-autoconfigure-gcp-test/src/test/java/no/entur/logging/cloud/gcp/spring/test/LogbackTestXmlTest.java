package no.entur.logging.cloud.gcp.spring.test;

import ch.qos.logback.classic.LoggerContext;
import ch.qos.logback.classic.joran.JoranConfigurator;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.Appender;
import ch.qos.logback.core.status.Status;
import ch.qos.logback.core.status.StatusUtil;
import no.entur.logging.cloud.logback.logstash.test.CompositeConsoleAsyncAppenderLogging;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static com.google.common.truth.Truth.assertThat;

/** AI mode is opt-in: without its artifact on the classpath, the flag changes nothing. */
public class LogbackTestXmlTest {

    @Test
    public void aiModeFlagChangesNothingWithoutTheAiArtifact() throws Exception {
        assertThat(getClass().getResource("/logback/logback-ai.xml")).isNull();

        LoggerContext context = new LoggerContext();
        context.putProperty("entur.logging.ai.enabled", "true");
        try {
            JoranConfigurator configurator = new JoranConfigurator();
            configurator.setContext(context);
            configurator.doConfigure(getClass().getResource("/logback-test.xml"));

            assertThat(new StatusUtil(context).getHighestLevel(0)).isLessThan(Status.ERROR);

            List<Appender<ILoggingEvent>> appenders = new ArrayList<>();
            context.getLogger(org.slf4j.Logger.ROOT_LOGGER_NAME).iteratorForAppenders().forEachRemaining(appenders::add);
            assertThat(appenders).hasSize(1);
            assertThat(appenders.get(0).getName()).isEqualTo("STDOUT_ASYNC");
            assertThat(appenders.get(0).getClass()).isEqualTo(CompositeConsoleAsyncAppenderLogging.class);
        } finally {
            context.stop();
        }
    }
}
