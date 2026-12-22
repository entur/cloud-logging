package no.entur.logging.cloud.spring.logbook.web.test;

import static com.google.common.truth.Truth.assertThat;

import net.logstash.logback.marker.LogstashMarker;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.zalando.logbook.Origin;
import org.zalando.logbook.Sink;
import org.zalando.logbook.test.MockHttpRequest;

import tools.jackson.core.JsonGenerator;
import tools.jackson.core.json.JsonFactory;

import java.io.StringWriter;

import no.entur.logging.cloud.appender.scope.LoggingScopePostProcessing;
import no.entur.logging.cloud.logbook.RequestResponseSingleFieldAppendingMarker;
import no.entur.logging.cloud.logbook.logbook.test.CompositeSink;
import no.entur.logging.cloud.logbook.logbook.test.ondemand.PrettyPrintingOndemandLogLevelLogstashLogbackSink;
import no.entur.logging.cloud.logbook.ondemand.OndemandLogLevelLogstashLogbackSink;

/**
 * With on-demand logging, the on-demand sinks as in production.
 */
@SpringBootTest(properties = "entur.logging.http.ondemand.enabled=true")
public class OndemandSinkTest {

    @Autowired
    private ApplicationContext context;

    @Test
    public void sinksAreTheOnDemandSinks() {
        assertThat(context.getBeansOfType(Sink.class)).hasSize(1);
        CompositeSink sink = (CompositeSink) context.getBean(Sink.class);
        assertThat(sink.getMachineReadableJsonSink()).isInstanceOf(OndemandLogLevelLogstashLogbackSink.class);
        assertThat(sink.getHumanReadableJsonSink()).isInstanceOf(PrettyPrintingOndemandLogLevelLogstashLogbackSink.class);
    }

    @Test
    public void remoteJsonBodyIsValidatedWhenTheEventIsWritten() {
        CompositeSink sink = (CompositeSink) context.getBean(Sink.class);
        OndemandLogLevelLogstashLogbackSink machineReadableSink = (OndemandLogLevelLogstashLogbackSink) sink.getMachineReadableJsonSink();

        RequestResponseSingleFieldAppendingMarker marker = machineReadableSink.createRequestMarker(
                MockHttpRequest.create()
                        .withOrigin(Origin.REMOTE)
                        .withPath("/api/entity")
                        .withContentType("application/json")
                        .withBodyAsString("{\"message\":\"deferred\"}"));

        assertThat(marker).isInstanceOf(LoggingScopePostProcessing.class);
        ((LoggingScopePostProcessing) marker).performPostProcessing();

        assertThat(write(marker)).contains("\"body\":{\"message\":\"deferred\"}");
    }

    private static String write(LogstashMarker marker) {
        StringWriter writer = new StringWriter();
        try (JsonGenerator generator = new JsonFactory().createGenerator(writer)) {
            generator.writeStartObject();
            marker.writeTo(generator);
            generator.writeEndObject();
        } catch (Exception e) {
            throw new AssertionError(e);
        }
        return writer.toString();
    }
}
