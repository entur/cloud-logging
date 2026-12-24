package no.entur.logging.cloud.gcp.spring.ai.test;

import no.entur.logging.cloud.gcp.spring.gcp.grpc.spring.test.RequestResponseGcpGrpcSpringTestAutoConfiguration;
import no.entur.logging.cloud.rr.grpc.GrpcSink;
import no.entur.logging.cloud.spring.rr.grpc.AbstractRequestResponseGrpcSinkAutoConfiguration;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.AutoConfigureBefore;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Conditional;
import org.springframework.context.annotation.Configuration;

/**
 * AI mode, for projects which log gRPC requests and responses: the machine-readable sink (same message and JSON fields as without AI
 * mode); the AI files render headers and body from its marker. Takes the place of the human-readable sinks of
 * {@link RequestResponseGcpGrpcSpringTestAutoConfiguration}, which steps aside as a sink exists.
 * <p>
 * The bean is in a nested class, as its superclass is only on the classpath of projects which use gRPC.
 */
@AutoConfigureBefore(RequestResponseGcpGrpcSpringTestAutoConfiguration.class)
@ConditionalOnClass(RequestResponseGcpGrpcSpringTestAutoConfiguration.class)
@Conditional(AiActiveCondition.class)
@Configuration(proxyBeanMethods = false)
public class AiGrpcTestAutoConfiguration {

    @Configuration(proxyBeanMethods = false)
    static class AiGrpcSink extends AbstractRequestResponseGrpcSinkAutoConfiguration {

        @Bean
        @ConditionalOnMissingBean(GrpcSink.class)
        public GrpcSink aiGrpcSink() {
            return createMachineReadbleSink(LoggerFactory.getLogger(loggerName), parseLevel(loggerLevel));
        }
    }
}
