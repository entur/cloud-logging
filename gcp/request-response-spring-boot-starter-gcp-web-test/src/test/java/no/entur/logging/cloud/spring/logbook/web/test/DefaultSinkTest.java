package no.entur.logging.cloud.spring.logbook.web.test;

import static com.google.common.truth.Truth.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.zalando.logbook.Sink;

import no.entur.logging.cloud.logbook.LogLevelLogstashLogbackSink;
import no.entur.logging.cloud.logbook.logbook.test.CompositeSink;
import no.entur.logging.cloud.logbook.logbook.test.PrettyPrintingLogLevelLogstashLogbackSink;

/**
 * Without on-demand logging, the sinks write at once.
 */
@SpringBootTest
public class DefaultSinkTest {

    @Autowired
    private ApplicationContext context;

    @Test
    public void sinksWriteAtOnce() {
        assertThat(context.getBeansOfType(Sink.class)).hasSize(1);
        CompositeSink sink = (CompositeSink) context.getBean(Sink.class);
        assertThat(sink.getMachineReadableJsonSink()).isInstanceOf(LogLevelLogstashLogbackSink.class);
        assertThat(sink.getHumanReadableJsonSink()).isInstanceOf(PrettyPrintingLogLevelLogstashLogbackSink.class);
    }
}
