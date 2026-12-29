package no.entur.logging.cloud.rr.grpc.message;

import com.google.protobuf.InvalidProtocolBufferException;
import no.entur.logging.cloud.rr.grpc.filter.NoneGrpcBodyFilter;
import no.entur.logging.cloud.rr.grpc.mapper.GrpcPayloadJsonConverter;
import org.entur.oidc.grpc.test.GreetingRequest;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.util.concurrent.atomic.AtomicInteger;

import static com.google.common.truth.Truth.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

public class GrpcPayloadTest {

    private final GreetingRequest request = GreetingRequest.newBuilder().setMessage("Hello").build();

    @Test
    public void mapsMessageOnlyOnce() {
        AtomicInteger count = new AtomicInteger();
        GrpcPayloadJsonConverter converter = m -> {
            count.incrementAndGet();
            return "{\"message\":\"Hello\"}";
        };

        GrpcPayload payload = new GrpcPayload(request, NoneGrpcBodyFilter.getInstance(), converter);
        assertThat(payload.isMapped()).isFalse();
        assertThat(count.get()).isEqualTo(0);

        assertThat(payload.getBody()).isEqualTo("{\"message\":\"Hello\"}");
        assertThat(payload.getBody()).isEqualTo("{\"message\":\"Hello\"}");

        assertThat(payload.isMapped()).isTrue();
        assertThat(count.get()).isEqualTo(1);
    }

    @Test
    public void mapRethrowsMappingFailure() {
        GrpcPayloadJsonConverter converter = m -> {
            throw new InvalidProtocolBufferException("Cannot find type");
        };

        GrpcPayload payload = new GrpcPayload(request, NoneGrpcBodyFilter.getInstance(), converter);

        assertThrows(InvalidProtocolBufferException.class, payload::map);
        assertThat(payload.isMapped()).isTrue();
        assertThat(payload.getBody()).isNull();
    }

    @Test
    public void bodyDescribesMappingFailure() {
        GrpcPayloadJsonConverter converter = m -> {
            throw new InvalidProtocolBufferException("Cannot find type \"x\"");
        };

        GrpcPayload payload = new GrpcPayload(request, NoneGrpcBodyFilter.getInstance(), converter);

        String body = payload.getBody();

        // body is a well-formed JSON string
        String value = JsonMapper.builder().build().readTree(body).asString();
        assertThat(value).isEqualTo("Unable to format message: Cannot find type \"x\"");
    }

    @Test
    public void bodyCutsLongMappingFailureDescription() {
        GrpcPayloadJsonConverter converter = m -> {
            throw new InvalidProtocolBufferException("x".repeat(100_000));
        };

        GrpcPayload payload = new GrpcPayload(request, NoneGrpcBodyFilter.getInstance(), converter);

        String value = JsonMapper.builder().build().readTree(payload.getBody()).asString();
        assertThat(value).isEqualTo("Unable to format message: " + "x".repeat(GrpcPayload.MAX_FAILURE_DESCRIPTION_LENGTH) + "...");
    }

    @Test
    public void bodyDescribesMappingFailureWithoutExceptionMessage() {
        GrpcPayloadJsonConverter converter = m -> {
            throw new IllegalStateException();
        };

        GrpcPayload payload = new GrpcPayload(request, NoneGrpcBodyFilter.getInstance(), converter);

        String value = JsonMapper.builder().build().readTree(payload.getBody()).asString();
        assertThat(value).isEqualTo("Unable to format message: java.lang.IllegalStateException");
    }

    @Test
    public void createFromMappedBody() {
        GrpcPayload payload = GrpcPayload.of("{\"message\":\"Hello\"}");

        assertThat(payload.isMapped()).isTrue();
        assertThat(payload.getMessage()).isNull();
        assertThat(payload.getBody()).isEqualTo("{\"message\":\"Hello\"}");
    }

    @Test
    public void releasesMessageAfterMapping() {
        GrpcPayload payload = new GrpcPayload(request, NoneGrpcBodyFilter.getInstance(), m -> "{}");
        assertThat(payload.getMessage()).isSameInstanceAs(request);

        payload.getBody();

        assertThat(payload.getMessage()).isNull();
    }

    @Test
    public void releasesMessageAfterMappingFailure() {
        GrpcPayload payload = new GrpcPayload(request, NoneGrpcBodyFilter.getInstance(), m -> {
            throw new InvalidProtocolBufferException("fail");
        });

        assertThrows(InvalidProtocolBufferException.class, payload::map);

        assertThat(payload.getMessage()).isNull();
    }

    @Test
    public void snapshotsBuilder() {
        GreetingRequest.Builder builder = GreetingRequest.newBuilder().setMessage("Hello");
        // map the message which was passed to the converter
        GrpcPayload payload = new GrpcPayload(builder, NoneGrpcBodyFilter.getInstance(), m -> ((GreetingRequest) m).getMessage());

        builder.setMessage("Changed");

        assertThat(payload.getBody()).isEqualTo("Hello");
    }

    @Test
    public void prepareForWriteMapsMessageByDefault() {
        GrpcPayload payload = new GrpcPayload(request, NoneGrpcBodyFilter.getInstance(), m -> "{}");
        assertThat(payload.isDeferredToEncoder()).isFalse();

        payload.prepareForWrite();

        assertThat(payload.isMapped()).isTrue();
    }

    @Test
    public void prepareForWriteLeavesMessageForEncoderWhenDeferred() {
        AtomicInteger count = new AtomicInteger();
        GrpcPayload payload = new GrpcPayload(request, NoneGrpcBodyFilter.getInstance(), m -> {
            count.incrementAndGet();
            return "{\"a\":1}";
        }, true);
        assertThat(payload.isDeferredToEncoder()).isTrue();

        payload.prepareForWrite();

        assertThat(payload.isMapped()).isFalse();
        assertThat(payload.getMessage()).isSameInstanceAs(request);
        assertThat(count.get()).isEqualTo(0);

        // i.e. when encoded
        assertThat(payload.getBody()).isEqualTo("{\"a\":1}");
        assertThat(payload.isMapped()).isTrue();
        assertThat(count.get()).isEqualTo(1);
    }

    @Test
    public void prepareForWriteDoesNotMapTwice() {
        AtomicInteger count = new AtomicInteger();
        GrpcPayload payload = new GrpcPayload(request, NoneGrpcBodyFilter.getInstance(), m -> {
            count.incrementAndGet();
            return "{}";
        });

        payload.prepareForWrite();
        payload.prepareForWrite();
        payload.getBody();

        assertThat(count.get()).isEqualTo(1);
    }

    @Test
    public void prepareForWriteIgnoresMappedBody() {
        GrpcPayload payload = GrpcPayload.of("{}");

        payload.prepareForWrite();

        assertThat(payload.getBody()).isEqualTo("{}");
    }

    @Test
    public void filtersConvertedBody() {
        assertThat(new GrpcPayload(request, body -> body.replace("Hello", "filtered"), m -> "{\"message\":\"Hello\"}").getBody()).isEqualTo("{\"message\":\"filtered\"}");
        assertThat(new GrpcPayload(request, body -> null, m -> "{\"message\":\"Hello\"}").getBody()).isEqualTo("\"Unable to format message\"");
    }

    @Test
    public void emptyBodyIsNull() {
        assertThat(new GrpcPayload(request, NoneGrpcBodyFilter.getInstance(), m -> "{}").getBody()).isNull();
        assertThat(new GrpcPayload(request, NoneGrpcBodyFilter.getInstance(), m -> null).getBody()).isNull();
        assertThat(new GrpcPayload(null, NoneGrpcBodyFilter.getInstance(), m -> "not invoked").getBody()).isNull();
    }

    @Test
    public void bodyDescribesOtherIOException() {
        String body = new GrpcPayload(request, NoneGrpcBodyFilter.getInstance(), m -> {
            throw new IOException("fail");
        }).getBody();

        assertThat(body).startsWith("\"Unable to format message: ");
    }
}
