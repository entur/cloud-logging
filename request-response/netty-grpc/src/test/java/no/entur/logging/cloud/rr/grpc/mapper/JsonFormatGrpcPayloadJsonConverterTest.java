package no.entur.logging.cloud.rr.grpc.mapper;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.LoggerContext;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.google.protobuf.Any;
import com.google.protobuf.ByteString;
import com.google.protobuf.InvalidProtocolBufferException;
import com.google.protobuf.Message;
import com.google.protobuf.util.JsonFormat;
import no.entur.logging.cloud.rr.grpc.filter.GrpcBodyFilterCapability;
import no.entur.logging.cloud.rr.grpc.filter.GrpcBodyFilterDefinition;
import org.entur.oidc.grpc.test.GreetingRequest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;

import static com.google.common.truth.Truth.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;

/**
 * The converter might run on the async appender's worker thread, where logging could hang the application, so it must never log.
 */

public class JsonFormatGrpcPayloadJsonConverterTest {

    private final JsonFormatGrpcPayloadJsonConverter converter = new JsonFormatGrpcPayloadJsonConverter(
            JsonFormat.printer().usingTypeRegistry(JsonFormat.TypeRegistry.getEmptyTypeRegistry()), 1000, 1000);

    private ListAppender<ILoggingEvent> appender;
    private Logger root;
    private Level rootLevel;

    @BeforeEach
    public void captureLogging() {
        root = ((LoggerContext) LoggerFactory.getILoggerFactory()).getLogger(Logger.ROOT_LOGGER_NAME);
        rootLevel = root.getLevel();
        root.setLevel(Level.ALL);
        appender = new ListAppender<>();
        appender.setContext(root.getLoggerContext());
        appender.start();
        root.addAppender(appender);
    }

    @AfterEach
    public void restoreLogging() {
        root.detachAppender(appender);
        root.setLevel(rootLevel);
    }

    @Test
    public void doesNotLogWhenConversionFails() {
        // the type of an Any must be in the type registry
        Any unknownType = Any.newBuilder().setTypeUrl("type.googleapis.com/unknown.Type").setValue(ByteString.copyFromUtf8("x")).build();

        assertThrows(InvalidProtocolBufferException.class, () -> converter.convert(unknownType));

        assertThat(appender.list).isEmpty();
    }

    @Test
    public void doesNotLogWhenMessageIsTooLarge() throws Exception {
        GreetingRequest large = GreetingRequest.newBuilder().setMessage("x".repeat(2000)).build();

        // too large as binary
        assertThat(converter.convert(large)).contains("Omitted binary message size");

        // too large as JSON
        JsonFormatGrpcPayloadJsonConverter jsonLimited = new JsonFormatGrpcPayloadJsonConverter(JsonFormat.printer(), 16, 10_000);
        assertThat(jsonLimited.convert(large)).contains("Omitted JSON message size");
        assertThat(jsonLimited.convert(large)).contains("Omitted binary message size");

        assertThat(appender.list).isEmpty();
    }

    @Test
    public void defersOnlyMessagesOfBoundedSize() {
        assertThat(converter.isDeferrable(GreetingRequest.newBuilder().setMessage("small").build())).isTrue();
        assertThat(converter.isDeferrable(GreetingRequest.newBuilder().setMessage("x".repeat(2000)).build())).isFalse();

        // size cannot be bounded
        assertThat(converter.isDeferrable(mock(Message.class))).isFalse();
    }

    @Test
    public void convertsUsingJsonFormat() throws Exception {
        GreetingRequest request = GreetingRequest.newBuilder().setMessage("Hello").setReturnMessageSize(5).build();

        assertThat(converter.convert(request)).isEqualTo(JsonFormat.printer().print(request));
        assertThat(converter.convert(request.toBuilder())).isEqualTo(JsonFormat.printer().print(request));
    }

    @Test
    public void doesNotFilter() {
        for (GrpcBodyFilterCapability capability : GrpcBodyFilterCapability.values()) {
            assertThat(converter.supports(capability)).isFalse();
        }
        assertThrows(UnsupportedOperationException.class, () -> converter.withDefinition(GrpcBodyFilterDefinition.newBuilder().withAnonymizeKeys("message").build()));
    }

    @Test
    public void doesNotUseSlf4jLogbackOrDevOpsLogger() throws IOException {
        for (Field field : JsonFormatGrpcPayloadJsonConverter.class.getDeclaredFields()) {
            assertThat(field.getType().getName()).doesNotContain("slf4j");
            assertThat(field.getType().getName()).doesNotContain("logback");
            assertThat(field.getType().getName()).doesNotContain("DevOpsLogger");
        }

        // no reference to the logger factory (or any other logging class) anywhere in the class, including method bodies
        String className = JsonFormatGrpcPayloadJsonConverter.class.getName().replace('.', '/') + ".class";
        try (InputStream in = JsonFormatGrpcPayloadJsonConverter.class.getClassLoader().getResourceAsStream(className)) {
            String bytecode = new String(in.readAllBytes(), StandardCharsets.ISO_8859_1);
            assertThat(bytecode).doesNotContain("org/slf4j");
            assertThat(bytecode).doesNotContain("ch/qos/logback");
            assertThat(bytecode).doesNotContain("DevOpsLogger");
            assertThat(bytecode).doesNotContain("no/entur/logging/cloud/api");
        }
    }
}
