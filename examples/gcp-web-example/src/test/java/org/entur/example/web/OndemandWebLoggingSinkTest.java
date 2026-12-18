package org.entur.example.web;

import no.entur.logging.cloud.logbook.logbook.test.CompositeSink;
import no.entur.logging.cloud.logbook.logbook.test.ondemand.PrettyPrintingOndemandLogLevelLogstashLogbackSink;
import no.entur.logging.cloud.logbook.ondemand.OndemandLogLevelLogstashLogbackSink;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestPropertySource;
import org.zalando.logbook.Sink;

import static com.google.common.truth.Truth.assertThat;

/**
 *
 * With the test artifacts and on-demand logging, request-response logging uses the on-demand sinks as in production:
 * JSON bodies are validated only for the log statements which are written.
 *
 */

@SpringBootTest
@TestPropertySource(properties = {"entur.logging.http.ondemand.enabled=true"})
public class OndemandWebLoggingSinkTest {

	@Autowired
	private Sink sink;

	@Test
	public void usesOnDemandSinks() {
		assertThat(sink).isInstanceOf(CompositeSink.class);

		CompositeSink compositeSink = (CompositeSink) sink;
		assertThat(compositeSink.getMachineReadableJsonSink()).isInstanceOf(OndemandLogLevelLogstashLogbackSink.class);
		assertThat(compositeSink.getHumanReadableJsonSink()).isInstanceOf(PrettyPrintingOndemandLogLevelLogstashLogbackSink.class);
	}

}
