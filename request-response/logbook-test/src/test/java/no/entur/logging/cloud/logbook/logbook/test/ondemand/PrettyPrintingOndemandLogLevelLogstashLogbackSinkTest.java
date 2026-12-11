package no.entur.logging.cloud.logbook.logbook.test.ondemand;

import no.entur.logging.cloud.logbook.MessageComposer;
import no.entur.logging.cloud.logbook.ondemand.state.HttpMessageState;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.slf4j.LoggerFactory;
import org.slf4j.event.Level;
import org.zalando.logbook.Correlation;
import org.zalando.logbook.HttpResponse;
import org.zalando.logbook.Origin;
import tools.jackson.core.JsonGenerator;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;

import static com.google.common.truth.Truth.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class PrettyPrintingOndemandLogLevelLogstashLogbackSinkTest {

    private static final String BODY = "{\"kept\":1,\"omitted\":\"" + "x".repeat(256) + "\"}";

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void remoteResponseIsFilteredAtTheBodyLimit(boolean prettyPrint) throws IOException {
        var body = loggedBody(128, prettyPrint);
        assertThat(body.path("kept").asInt()).isEqualTo(1);
        assertThat(body.has("omitted")).isFalse();
    }

    @Test
    void bodyTooSmallForTheTruncationNoticeIsWrittenAsText() throws IOException {
        assertThat(loggedBody(8, true).asString()).isEqualTo(BODY.substring(0, 8));
    }

    private JsonNode loggedBody(int maxBodySize, boolean prettyPrint) throws IOException {
        var composer = new MessageComposer(false, false, false, true, false);
        var sink = PrettyPrintingOndemandLogLevelLogstashLogbackSink.newBuilder()
                .withLogger(LoggerFactory.getLogger(getClass())).withLogLevel(Level.INFO)
                .withMaxBodySize(maxBodySize).withMaxSize(1024)
                .withValidateResponseJsonBodyWellformed(() -> () -> HttpMessageState.VALID)
                .withMessageComposers(composer, composer).build();
        HttpResponse response = mock(HttpResponse.class);
        when(response.getOrigin()).thenReturn(Origin.REMOTE);
        when(response.getContentType()).thenReturn("application/json");
        when(response.getBody()).thenReturn(BODY.getBytes(StandardCharsets.UTF_8));

        var marker = sink.createResponseMarker(mock(Correlation.class), response);
        JsonMapper mapper = JsonMapper.builder().build();
        var writer = prettyPrint ? mapper.writerWithDefaultPrettyPrinter() : mapper.writer();
        StringWriter output = new StringWriter();
        try (JsonGenerator generator = writer.createGenerator(output)) {
            generator.writeStartObject();
            marker.writeTo(generator);
            generator.writeEndObject();
        }
        return mapper.readTree(output.toString()).at("/http/body");
    }
}
