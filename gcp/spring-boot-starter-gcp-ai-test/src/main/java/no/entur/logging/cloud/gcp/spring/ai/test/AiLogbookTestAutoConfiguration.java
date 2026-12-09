package no.entur.logging.cloud.gcp.spring.ai.test;

import no.entur.logging.cloud.gcp.spring.ai.test.logbook.AiLogLevelLogstashLogbackSink;
import no.entur.logging.cloud.gcp.spring.ai.test.logbook.AiOndemandLogLevelLogstashLogbackSink;
import no.entur.logging.cloud.logbook.RemoteHttpMessageContextSupplier;
import no.entur.logging.cloud.logbook.ondemand.state.RequestHttpMessageStateSupplierSource;
import no.entur.logging.cloud.logbook.ondemand.state.ResponseHttpMessageStateSupplierSource;
import no.entur.logging.cloud.spring.logbook.AbstractLogbookLoggingAutoConfiguration;
import no.entur.logging.cloud.spring.logbook.LogbookLoggingAutoConfiguration;
import no.entur.logging.cloud.spring.logbook.test.LogbookLoggingTestAutoConfiguration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.event.Level;
import org.springframework.boot.autoconfigure.AutoConfigureBefore;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Conditional;
import org.springframework.context.annotation.Configuration;
import org.zalando.logbook.Sink;

import java.util.Optional;

/**
 * AI mode, for projects which log HTTP requests and responses with Logbook: the machine-readable sink (same message and JSON fields as
 * without AI mode), plus the whole textual body for the AI files. With on-demand logging, JSON validation is deferred until the
 * scope releases the event for writing.
 * <p>
 * The bean is in a nested class, as its superclass is only on the classpath of projects which use Logbook.
 */
@AutoConfigureBefore(LogbookLoggingTestAutoConfiguration.class)
@ConditionalOnClass(LogbookLoggingTestAutoConfiguration.class)
@Conditional(AiActiveCondition.class)
@Configuration(proxyBeanMethods = false)
public class AiLogbookTestAutoConfiguration {

    @Configuration(proxyBeanMethods = false)
    static class AiSinks extends AbstractLogbookLoggingAutoConfiguration {

        @Bean
        @ConditionalOnMissingBean(Sink.class)
        public Sink aiSink(RemoteHttpMessageContextSupplier remoteHttpMessageContextSupplier,
                Optional<RequestHttpMessageStateSupplierSource> requestState, Optional<ResponseHttpMessageStateSupplierSource> responseState) {
            Logger logger = LoggerFactory.getLogger(loggerName);
            Level level = LogbookLoggingAutoConfiguration.parseLevel(loggerLevel);

            // Select at bean creation: other auto-configurations can register the suppliers after this bean definition.
            if (requestState.isPresent() && responseState.isPresent()) {
                return AiOndemandLogLevelLogstashLogbackSink.newBuilder()
                        .withLogger(logger)
                        .withLogLevel(level)
                        .withMaxBodySize(getMaxBodySize())
                        .withMaxSize(getMaxSize())
                        .withValidateRequestJsonBodyWellformed(requestState.get())
                        .withValidateResponseJsonBodyWellformed(responseState.get())
                        .withRemoteHttpMessageContextSupplier(remoteHttpMessageContextSupplier)
                        .withMessageComposers(format.getServer().getMessage().toComposer(), format.getClient().getMessage().toComposer())
                        .build();
            }
            return AiLogLevelLogstashLogbackSink.newBuilder()
                    .withLogger(logger)
                    .withLogLevel(level)
                    .withMaxBodySize(getMaxBodySize())
                    .withMaxSize(getMaxSize())
                    .withRemoteHttpMessageContextSupplier(remoteHttpMessageContextSupplier)
                    .withMessageComposers(format.getServer().getMessage().toComposer(), format.getClient().getMessage().toComposer())
                    .build();
        }
    }
}
