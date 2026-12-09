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
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Conditional;
import org.springframework.context.annotation.Configuration;
import org.zalando.logbook.Sink;

/**
 * AI mode, for projects which log HTTP requests and responses with Logbook: the machine-readable sink (same message and JSON fields as
 * without AI mode), plus the whole textual body for the AI files, which render headers and body from the marker. Takes the place of the
 * human-readable sinks of {@link LogbookLoggingTestAutoConfiguration}, which steps aside as a sink exists; the two beans have the same
 * conditions as the two there.
 * <p>
 * The beans are in a nested class, as its superclass is only on the classpath of projects which use Logbook.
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
        @ConditionalOnBean({ RequestHttpMessageStateSupplierSource.class, ResponseHttpMessageStateSupplierSource.class,
                RemoteHttpMessageContextSupplier.class })
        public Sink aiAsyncSink(RequestHttpMessageStateSupplierSource requestHttpMessageStateSupplierSource,
                ResponseHttpMessageStateSupplierSource responseHttpMessageStateSupplierSource,
                RemoteHttpMessageContextSupplier remoteHttpMessageContextSupplier) {
            Logger logger = LoggerFactory.getLogger(loggerName);
            Level level = LogbookLoggingAutoConfiguration.parseLevel(loggerLevel);

            return AiOndemandLogLevelLogstashLogbackSink.newBuilder()
                    .withLogger(logger)
                    .withLogLevel(level)
                    .withMaxBodySize(getMaxBodySize())
                    .withMaxSize(getMaxSize())
                    .withValidateRequestJsonBodyWellformed(requestHttpMessageStateSupplierSource)
                    .withValidateResponseJsonBodyWellformed(responseHttpMessageStateSupplierSource)
                    .withRemoteHttpMessageContextSupplier(remoteHttpMessageContextSupplier)
                    .withMessageComposers(format.getServer().getMessage().toComposer(), format.getClient().getMessage().toComposer())
                    .build();
        }

        @Bean
        @ConditionalOnMissingBean(Sink.class)
        public Sink aiSink(RemoteHttpMessageContextSupplier remoteHttpMessageContextSupplier) {
            Logger logger = LoggerFactory.getLogger(loggerName);
            Level level = LogbookLoggingAutoConfiguration.parseLevel(loggerLevel);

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
