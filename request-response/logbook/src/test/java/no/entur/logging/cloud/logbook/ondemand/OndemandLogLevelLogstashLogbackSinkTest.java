package no.entur.logging.cloud.logbook.ondemand;

import static com.google.common.truth.Truth.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.slf4j.event.Level;
import org.zalando.logbook.Correlation;
import org.zalando.logbook.HttpRequest;
import org.zalando.logbook.HttpResponse;
import org.zalando.logbook.Origin;

import no.entur.logging.cloud.logbook.ondemand.state.HttpMessageState;
import tools.jackson.core.JsonGenerator;
import tools.jackson.databind.json.JsonMapper;

public class OndemandLogLevelLogstashLogbackSinkTest {

    private static final JsonMapper MAPPER = JsonMapper.builder().build();

    private static OndemandLogLevelLogstashLogbackSink sink(int maxBodySize, int maxSize) {
        return OndemandLogLevelLogstashLogbackSink.newBuilder()
                .withLogger(LoggerFactory.getLogger(OndemandLogLevelLogstashLogbackSinkTest.class))
                .withLogLevel(Level.INFO)
                .withMaxBodySize(maxBodySize)
                .withMaxSize(maxSize)
                .withValidateRequestJsonBodyWellformed(() -> () -> HttpMessageState.UNKNOWN)
                .withValidateResponseJsonBodyWellformed(() -> () -> HttpMessageState.UNKNOWN)
                .build();
    }

    private static HttpRequest request(Origin origin, String body) throws IOException {
        HttpRequest request = mock(HttpRequest.class);
        when(request.getContentType()).thenReturn("application/json");
        when(request.getOrigin()).thenReturn(origin);
        when(request.getBody()).thenReturn(body.getBytes(StandardCharsets.UTF_8));
        return request;
    }

    private static HttpResponse response(Origin origin, String body) throws IOException {
        HttpResponse response = mock(HttpResponse.class);
        when(response.getContentType()).thenReturn("application/json");
        when(response.getOrigin()).thenReturn(origin);
        when(response.getBody()).thenReturn(body.getBytes(StandardCharsets.UTF_8));
        return response;
    }

    /** The body as the marker writes it, in an object of its own, after on-demand post-processing. */
    private static String body(AbstractOndemandSingleFieldAppendingMarker<?> marker) {
        marker.performPostProcessing();
        StringWriter out = new StringWriter();
        try (JsonGenerator generator = MAPPER.createGenerator(out)) {
            generator.writeStartObject();
            marker.writeBody(generator);
            generator.writeEndObject();
        }
        return out.toString();
    }

    private static String bodyField(String json) {
        return MAPPER.readTree(json).get("body").toString();
    }

    @Test
    public void remoteRequestBodiesAreCutAtTheMaxBodySizeAsResponses() throws IOException {
        int maxBodySize = 1024;
        int maxSize = 50 * 1024;
        OndemandLogLevelLogstashLogbackSink sink = sink(maxBodySize, maxSize);
        StringBuilder json = new StringBuilder("[");
        for (int i = 0; i < 1000; i++) {
            json.append(i == 0 ? "" : ",").append("\"value number ").append(i).append('"');
        }
        String body = json.append(']').toString();
        assertThat(body.length()).isGreaterThan(10 * maxBodySize);

        AbstractOndemandSingleFieldAppendingMarker<?> request = (AbstractOndemandSingleFieldAppendingMarker<?>) sink
                .createRequestMarker(request(Origin.REMOTE, body));
        AbstractOndemandSingleFieldAppendingMarker<?> response = (AbstractOndemandSingleFieldAppendingMarker<?>) sink
                .createResponseMarker(mock(Correlation.class), response(Origin.REMOTE, body));

        String requestBody = bodyField(body(request));
        assertThat(requestBody.length()).isAtMost(2 * maxBodySize);
        assertThat(requestBody).isEqualTo(bodyField(body(response)));
        assertThat(request.getTruncated()).isEqualTo(body.length() - maxBodySize);
    }
}
