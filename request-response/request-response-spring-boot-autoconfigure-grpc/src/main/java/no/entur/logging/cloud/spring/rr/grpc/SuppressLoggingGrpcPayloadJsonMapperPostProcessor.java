package no.entur.logging.cloud.spring.rr.grpc;

import no.entur.logging.cloud.appender.SuppressLoggingTurboFilter;
import no.entur.logging.cloud.rr.grpc.mapper.GrpcPayloadJsonMapper;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.core.env.Environment;

/**
 * If body mapping is deferred, registers {@linkplain SuppressLoggingTurboFilter} with Logback and wraps
 * {@linkplain GrpcPayloadJsonMapper} beans (including custom ones) so that they cannot log while mapping.
 * <br><br>
 * Logback is configured before Spring creates beans, so the filter is not reset by the configuration.
 */

public class SuppressLoggingGrpcPayloadJsonMapperPostProcessor implements BeanPostProcessor {

    private final boolean deferredBodyMapping;

    public SuppressLoggingGrpcPayloadJsonMapperPostProcessor(Environment environment) {
        // leaving mapping to the encoder implies deferring it
        this.deferredBodyMapping = environment.getProperty("entur.logging.grpc.ondemand.enabled", Boolean.class, false)
                || environment.getProperty("entur.logging.request-response.grpc.defer-body-mapping-to-encoder", Boolean.class, false);
    }

    @Override
    public Object postProcessAfterInitialization(Object bean, String beanName) {
        if (deferredBodyMapping && bean instanceof GrpcPayloadJsonMapper mapper && !(bean instanceof SuppressLoggingGrpcPayloadJsonMapper)) {
            SuppressLoggingTurboFilter.register();
            return new SuppressLoggingGrpcPayloadJsonMapper(mapper);
        }
        return bean;
    }
}
