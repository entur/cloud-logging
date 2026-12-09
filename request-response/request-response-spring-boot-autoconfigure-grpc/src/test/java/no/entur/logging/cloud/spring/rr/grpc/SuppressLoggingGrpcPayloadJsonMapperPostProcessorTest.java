package no.entur.logging.cloud.spring.rr.grpc;

import ch.qos.logback.classic.LoggerContext;
import no.entur.logging.cloud.appender.SuppressLoggingTurboFilter;
import no.entur.logging.cloud.rr.grpc.mapper.GrpcPayloadJsonMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.mock.env.MockEnvironment;

import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class SuppressLoggingGrpcPayloadJsonMapperPostProcessorTest {

    private final LoggerContext context = (LoggerContext) LoggerFactory.getILoggerFactory();

    private final GrpcPayloadJsonMapper mapper = (m, filter) -> "{}";

    @AfterEach
    public void cleanup() {
        context.getTurboFilterList().removeIf(SuppressLoggingTurboFilter.class::isInstance);
    }

    @Test
    public void leavesMapperAloneUnlessBodyMappingIsDeferred() {
        context.getTurboFilterList().removeIf(SuppressLoggingTurboFilter.class::isInstance);

        Object bean = new SuppressLoggingGrpcPayloadJsonMapperPostProcessor(new MockEnvironment()).postProcessAfterInitialization(mapper, "mapper");

        assertSame(mapper, bean);
        assertFalse(SuppressLoggingTurboFilter.isRegistered(context));
    }

    @Test
    public void wrapsMapperIfBodyMappingIsDeferred() throws Exception {
        for (String property : new String[]{"entur.logging.grpc.ondemand.enabled", "entur.logging.request-response.grpc.defer-body-mapping-to-encoder"}) {
            context.getTurboFilterList().removeIf(SuppressLoggingTurboFilter.class::isInstance);

            AtomicBoolean suppressedWhileMapping = new AtomicBoolean();
            GrpcPayloadJsonMapper custom = (m, filter) -> {
                suppressedWhileMapping.set(SuppressLoggingTurboFilter.isSuppressed());
                return "{}";
            };
            var processor = new SuppressLoggingGrpcPayloadJsonMapperPostProcessor(new MockEnvironment().withProperty(property, "true"));

            GrpcPayloadJsonMapper wrapped = (GrpcPayloadJsonMapper) processor.postProcessAfterInitialization(custom, "mapper");
            wrapped.map(null, null);

            assertTrue(SuppressLoggingTurboFilter.isRegistered(context));
            assertTrue(suppressedWhileMapping.get());
            assertFalse(SuppressLoggingTurboFilter.isSuppressed());
            assertSame(wrapped, processor.postProcessAfterInitialization(wrapped, "mapper"));
        }
    }

    @Test
    public void restoresLoggingAfterMappingFailure() {
        var processor = new SuppressLoggingGrpcPayloadJsonMapperPostProcessor(new MockEnvironment().withProperty("entur.logging.grpc.ondemand.enabled", "true"));
        GrpcPayloadJsonMapper wrapped = (GrpcPayloadJsonMapper) processor.postProcessAfterInitialization((GrpcPayloadJsonMapper) (m, filter) -> {
            throw new IllegalStateException();
        }, "mapper");

        try {
            wrapped.map(null, null);
        } catch (Exception expected) {
            // ignore
        }

        assertFalse(SuppressLoggingTurboFilter.isSuppressed());
    }
}
