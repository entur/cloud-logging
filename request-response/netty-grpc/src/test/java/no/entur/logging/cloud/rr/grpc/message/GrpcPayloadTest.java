package no.entur.logging.cloud.rr.grpc.message;

import com.google.protobuf.InvalidProtocolBufferException;
import no.entur.logging.cloud.appender.SuppressLoggingTurboFilter;
import no.entur.logging.cloud.rr.grpc.filter.NoneGrpcBodyFilter;
import no.entur.logging.cloud.rr.grpc.mapper.GrpcPayloadJsonMapper;
import org.entur.oidc.grpc.test.GreetingRequest;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

import static com.google.common.truth.Truth.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

public class GrpcPayloadTest {

    private final GreetingRequest request = GreetingRequest.newBuilder().setMessage("Hello").build();

    @Test
    public void mapsMessageOnlyOnce() {
        AtomicInteger count = new AtomicInteger();
        GrpcPayloadJsonMapper mapper = (m, filter) -> {
            count.incrementAndGet();
            return "{\"message\":\"Hello\"}";
        };

        GrpcPayload payload = new GrpcPayload(request, NoneGrpcBodyFilter.getInstance(), mapper);
        assertThat(payload.isMapped()).isFalse();
        assertThat(count.get()).isEqualTo(0);

        assertThat(payload.getBody()).isEqualTo("{\"message\":\"Hello\"}");
        assertThat(payload.getBody()).isEqualTo("{\"message\":\"Hello\"}");

        assertThat(payload.isMapped()).isTrue();
        assertThat(count.get()).isEqualTo(1);
    }

    @Test
    public void mapRethrowsMappingFailure() {
        GrpcPayloadJsonMapper mapper = (m, filter) -> {
            throw new InvalidProtocolBufferException("Cannot find type");
        };

        GrpcPayload payload = new GrpcPayload(request, NoneGrpcBodyFilter.getInstance(), mapper);

        assertThrows(InvalidProtocolBufferException.class, payload::map);
        assertThat(payload.isMapped()).isTrue();
        assertThat(payload.getBody()).isNull();
    }

    @Test
    public void bodyDescribesMappingFailure() {
        GrpcPayloadJsonMapper mapper = (m, filter) -> {
            throw new InvalidProtocolBufferException("Cannot find type \"x\"");
        };

        GrpcPayload payload = new GrpcPayload(request, NoneGrpcBodyFilter.getInstance(), mapper);

        String body = payload.getBody();

        // body is a well-formed JSON string
        String value = JsonMapper.builder().build().readTree(body).asString();
        assertThat(value).isEqualTo("Unable to format message: Cannot find type \"x\"");
    }

    @Test
    public void suppressesLoggingWhileMapping() {
        AtomicBoolean suppressedWhileMapping = new AtomicBoolean();
        GrpcPayload payload = new GrpcPayload(request, NoneGrpcBodyFilter.getInstance(), (m, filter) -> {
            suppressedWhileMapping.set(SuppressLoggingTurboFilter.isSuppressed());
            return "{}";
        });

        payload.getBody();

        assertThat(suppressedWhileMapping.get()).isTrue();
        assertThat(SuppressLoggingTurboFilter.isSuppressed()).isFalse();
    }

    @Test
    public void restoresLoggingAfterMappingFailure() {
        GrpcPayload payload = new GrpcPayload(request, NoneGrpcBodyFilter.getInstance(), (m, filter) -> {
            throw new InvalidProtocolBufferException("Cannot find type");
        });

        assertThrows(InvalidProtocolBufferException.class, payload::map);

        assertThat(SuppressLoggingTurboFilter.isSuppressed()).isFalse();
    }

    @Test
    public void bodyCutsLongMappingFailureDescription() {
        GrpcPayloadJsonMapper mapper = (m, filter) -> {
            throw new InvalidProtocolBufferException("x".repeat(100_000));
        };

        GrpcPayload payload = new GrpcPayload(request, NoneGrpcBodyFilter.getInstance(), mapper);

        String value = JsonMapper.builder().build().readTree(payload.getBody()).asString();
        assertThat(value).isEqualTo("Unable to format message: " + "x".repeat(GrpcPayload.MAX_FAILURE_DESCRIPTION_LENGTH) + "...");
    }

    @Test
    public void bodyDescribesMappingFailureWithoutExceptionMessage() {
        GrpcPayloadJsonMapper mapper = (m, filter) -> {
            throw new IllegalStateException();
        };

        GrpcPayload payload = new GrpcPayload(request, NoneGrpcBodyFilter.getInstance(), mapper);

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
        GrpcPayload payload = new GrpcPayload(request, NoneGrpcBodyFilter.getInstance(), (m, filter) -> "{}");
        assertThat(payload.getMessage()).isSameInstanceAs(request);

        payload.getBody();

        assertThat(payload.getMessage()).isNull();
    }

    @Test
    public void releasesMessageAfterMappingFailure() {
        GrpcPayload payload = new GrpcPayload(request, NoneGrpcBodyFilter.getInstance(), (m, filter) -> {
            throw new InvalidProtocolBufferException("fail");
        });

        assertThrows(InvalidProtocolBufferException.class, payload::map);

        assertThat(payload.getMessage()).isNull();
    }

    @Test
    public void snapshotsBuilder() {
        GreetingRequest.Builder builder = GreetingRequest.newBuilder().setMessage("Hello");
        // map the message which was passed to the mapper
        GrpcPayload payload = new GrpcPayload(builder, NoneGrpcBodyFilter.getInstance(), (m, filter) -> ((GreetingRequest) m).getMessage());

        builder.setMessage("Changed");

        assertThat(payload.getBody()).isEqualTo("Hello");
    }

    @Test
    public void prepareForWriteMapsMessageByDefault() {
        GrpcPayload payload = new GrpcPayload(request, NoneGrpcBodyFilter.getInstance(), (m, filter) -> "{}");
        assertThat(payload.isDeferredToEncoder()).isFalse();

        payload.prepareForWrite();

        assertThat(payload.isMapped()).isTrue();
    }

    @Test
    public void prepareForWriteLeavesMessageForEncoderWhenDeferred() {
        AtomicInteger count = new AtomicInteger();
        GrpcPayload payload = new GrpcPayload(request, NoneGrpcBodyFilter.getInstance(), (m, filter) -> {
            count.incrementAndGet();
            return "{}";
        }, true);
        assertThat(payload.isDeferredToEncoder()).isTrue();

        payload.prepareForWrite();

        assertThat(payload.isMapped()).isFalse();
        assertThat(payload.getMessage()).isSameInstanceAs(request);
        assertThat(count.get()).isEqualTo(0);

        // i.e. when encoded
        assertThat(payload.getBody()).isEqualTo("{}");
        assertThat(payload.isMapped()).isTrue();
        assertThat(count.get()).isEqualTo(1);
    }

    @Test
    public void prepareForWriteDoesNotMapTwice() {
        AtomicInteger count = new AtomicInteger();
        GrpcPayload payload = new GrpcPayload(request, NoneGrpcBodyFilter.getInstance(), (m, filter) -> {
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
}
