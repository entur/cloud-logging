package no.entur.logging.cloud.logbook;

import no.entur.logging.cloud.logbook.ondemand.OndemandLogLevelLogstashLogbackSink;
import org.junit.jupiter.api.Test;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.event.Level;

import static com.google.common.truth.Truth.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

public class SinkBuilderMaxSizeTest {

    private static final Logger LOGGER = LoggerFactory.getLogger(SinkBuilderMaxSizeTest.class);

    private static final MessageComposer COMPOSER = new MessageComposer(false, false, false, true, false);

    @Test
    public void testMaxBodySizeAboveMaxSizeIsRejected() {
        IllegalStateException e = assertThrows(IllegalStateException.class, () -> LogLevelLogstashLogbackSink.newBuilder()
                .withLogger(LOGGER).withLogLevel(Level.INFO).withMessageComposers(COMPOSER, COMPOSER)
                .withMaxBodySize(1025).withMaxSize(1024).build());
        assertThat(e).hasMessageThat().isEqualTo("Expected max body size (1025) <= max size (1024)");

        e = assertThrows(IllegalStateException.class, () -> OndemandLogLevelLogstashLogbackSink.newBuilder()
                .withLogger(LOGGER).withLogLevel(Level.INFO).withMessageComposers(COMPOSER, COMPOSER)
                .withMaxBodySize(1025).withMaxSize(1024).build());
        assertThat(e).hasMessageThat().isEqualTo("Expected max body size (1025) <= max size (1024)");
    }

    @Test
    public void testMaxBodySizeEqualToMaxSizeIsAccepted() {
        assertThat(LogLevelLogstashLogbackSink.newBuilder()
                .withLogger(LOGGER).withLogLevel(Level.INFO).withMessageComposers(COMPOSER, COMPOSER)
                .withMaxBodySize(1024).withMaxSize(1024).build()).isNotNull();

        assertThat(OndemandLogLevelLogstashLogbackSink.newBuilder()
                .withLogger(LOGGER).withLogLevel(Level.INFO).withMessageComposers(COMPOSER, COMPOSER)
                .withMaxBodySize(1024).withMaxSize(1024).build()).isNotNull();
    }
}
