package no.entur.logging.cloud.spring.logbook.test;

import no.entur.logging.cloud.logbook.RemoteHttpMessageContextSupplier;
import no.entur.logging.cloud.logbook.ondemand.state.RequestHttpMessageStateSupplierSource;
import no.entur.logging.cloud.logbook.ondemand.state.ResponseHttpMessageStateSupplierSource;
import no.entur.logging.cloud.logbook.logbook.test.CompositeSink;
import no.entur.logging.cloud.logbook.logbook.test.PrettyPrintingLogLevelLogstashLogbackSink;
import no.entur.logging.cloud.logbook.logbook.test.PrettyPrintingSink;
import no.entur.logging.cloud.logbook.logbook.test.ondemand.PrettyPrintingOndemandLogLevelLogstashLogbackSink;
import no.entur.logging.cloud.spring.logbook.AbstractLogbookLoggingAutoConfiguration;
import no.entur.logging.cloud.spring.logbook.LogbookLoggingAutoConfiguration;
import org.entur.jackson.tools.jsh.AnsiSyntaxHighlight;
import org.entur.jackson.tools.jsh.DefaultSyntaxHighlighter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.event.Level;
import org.springframework.boot.autoconfigure.AutoConfigureBefore;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.zalando.logbook.Sink;
import org.zalando.logbook.autoconfigure.LogbookAutoConfiguration;

import java.util.Optional;

@AutoConfigureBefore(value = {
        LogbookLoggingAutoConfiguration.class,
        LogbookAutoConfiguration.class
})

@Configuration
public class LogbookLoggingTestAutoConfiguration extends AbstractLogbookLoggingAutoConfiguration {

    /**
     * With on-demand logging (state suppliers registered, for example by LogbookWebAutoConfiguration), the on-demand sinks as in
     * production, which validate JSON bodies only when the logging scope writes the event; otherwise sinks which write at once. Chosen
     * when the bean is created: the suppliers and the RemoteHttpMessageContextSupplier are registered by auto-configurations which come
     * after this one, so a condition on them would not match.
     */
    @Bean
    @ConditionalOnMissingBean(Sink.class)
    public Sink sink(RemoteHttpMessageContextSupplier remoteHttpMessageContextSupplier,
            Optional<RequestHttpMessageStateSupplierSource> requestState, Optional<ResponseHttpMessageStateSupplierSource> responseState) {
        Logger logger = LoggerFactory.getLogger(loggerName);
        Level level = LogbookLoggingAutoConfiguration.parseLevel(loggerLevel);

        boolean ondemand = requestState.isPresent() && responseState.isPresent();

        Sink machineReadableSink;
        Sink humanReadableJsonSink;
        if (ondemand) {
            machineReadableSink = createAsyncMachineReadableSink(logger, level, requestState.get(), responseState.get(),
                    remoteHttpMessageContextSupplier);
            humanReadableJsonSink = PrettyPrintingOndemandLogLevelLogstashLogbackSink.newBuilder()
                    .withLogger(logger)
                    .withLogLevel(level)
                    .withMaxBodySize(getMaxBodySize())
                    .withMaxSize(getMaxSize())
                    .withValidateRequestJsonBodyWellformed(requestState.get())
                    .withValidateResponseJsonBodyWellformed(responseState.get())
                    .withRemoteHttpMessageContextSupplier(remoteHttpMessageContextSupplier)
                    .withMessageComposers(format.getServer().getMessage().toComposer(), format.getClient().getMessage().toComposer())
                    .build();
        } else {
            machineReadableSink = createMachineReadbleSink(logger, level, remoteHttpMessageContextSupplier);
            humanReadableJsonSink = PrettyPrintingLogLevelLogstashLogbackSink.newBuilder()
                    .withLogger(logger)
                    .withLogLevel(level)
                    .withMaxBodySize(getMaxBodySize())
                    .withMaxSize(getMaxSize())
                    .withRemoteHttpMessageContextSupplier(remoteHttpMessageContextSupplier)
                    .withMessageComposers(format.getServer().getMessage().toComposer(), format.getClient().getMessage().toComposer())
                    .build();
        }

        // emulate default intellij color scheme
        DefaultSyntaxHighlighter highlighter = DefaultSyntaxHighlighter.newBuilder()
                .withField(AnsiSyntaxHighlight.MAGENTA)
                .withBoolean(AnsiSyntaxHighlight.BLUE)
                .withNumber(AnsiSyntaxHighlight.BLUE)
                .withString(AnsiSyntaxHighlight.GREEN)
                .build();

        Sink humanReadablePlainSink = new PrettyPrintingSink.Builder()
                .withLogger(logger)
                .withLogLevel(level)
                .withMaxBodySize(getMaxBodySize())
                .withMaxSize(getMaxSize())
                .withSyntaxHighlighter(highlighter)
                .withRemoteHttpMessageContextSupplier(remoteHttpMessageContextSupplier)
                .withMessageComposers(format.getServer().getMessage().toComposer(), format.getClient().getMessage().toComposer())
                .build();

        return CompositeSink.newBuilder()
                .withMachineReadableJsonSink(machineReadableSink)
                .withHumanReadablePlainSink(humanReadablePlainSink)
                .withHumanReadableJsonSink(humanReadableJsonSink)
                .build();
    }

}
