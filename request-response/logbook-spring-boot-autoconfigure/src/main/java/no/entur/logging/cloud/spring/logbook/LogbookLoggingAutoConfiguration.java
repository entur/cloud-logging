package no.entur.logging.cloud.spring.logbook;

import no.entur.logging.cloud.logbook.DefaultRemoteHttpMessageContextSupplier;
import no.entur.logging.cloud.logbook.RemoteHttpMessageContextSupplier;
import no.entur.logging.cloud.logbook.ondemand.state.RequestHttpMessageStateSupplierSource;
import no.entur.logging.cloud.logbook.ondemand.state.ResponseHttpMessageStateSupplierSource;
import no.entur.logging.cloud.spring.logbook.properties.FormatProperties;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.event.Level;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.AutoConfigureBefore;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.zalando.logbook.HeaderFilter;
import org.zalando.logbook.Sink;
import org.zalando.logbook.autoconfigure.LogbookAutoConfiguration;
import org.zalando.logbook.autoconfigure.LogbookProperties;
import org.zalando.logbook.autoconfigure.LogbookProperties.LogbookPredicate;
import org.zalando.logbook.core.HeaderFilters;

import java.util.List;
import java.util.Set;
import java.util.TreeSet;

@AutoConfigureBefore(value = {
        LogbookAutoConfiguration.class
})

@Configuration
@EnableConfigurationProperties(value = { FormatProperties.class, LogbookProperties.class})
public class LogbookLoggingAutoConfiguration extends AbstractLogbookLoggingAutoConfiguration {

    private static final List<String> DEFAULT_OBFUSCATE_HEADERS = List.of("Authorization", "Cookie", "Set-Cookie", "X-CSRF-Token");

    public LogbookLoggingAutoConfiguration(LogbookProperties properties, @Value("${entur.logging.request-response.logbook.default-excludes:true}") boolean defaultExcludes) {
        // this somewhat of a hack for getting default excludes appended to the app configuration

        if(defaultExcludes) {
            // these paths only ever exist on the server side of this application, so only exclude
            // them from server (incoming request) logging; outgoing client requests are unaffected.
            List<LogbookPredicate> excludes = properties.getServer().getPredicate().getExclude();

            excludes.add(pathPredicate("/actuator/health"));
            excludes.add(pathPredicate("/actuator/health/liveness"));
            excludes.add(pathPredicate("/actuator/health/readiness"));
            excludes.add(pathPredicate("/actuator/prometheus"));
            excludes.add(pathPredicate("/actuator/info"));
            excludes.add(pathPredicate("/actuator/env"));
            excludes.add(pathPredicate("/actuator/metrics"));
            excludes.add(pathPredicate("/actuator/loggers"));
            // swagger-related
            excludes.add(pathPredicate("/favicon.*"));
            excludes.add(pathPredicate("/v2/api-docs"));
            excludes.add(pathPredicate("/v2/api-docs/**"));
            excludes.add(pathPredicate("/v3/api-docs"));
            excludes.add(pathPredicate("/v3/api-docs/**"));
            excludes.add(pathPredicate("/swagger"));
            excludes.add(pathPredicate("/metrics"));
        }
    }

    private static LogbookPredicate pathPredicate(String path) {
        LogbookPredicate predicate = new LogbookPredicate();
        predicate.setPath(path);
        return predicate;
    }

    // Logbook only obfuscates Authorization by default, and configured headers replace that default.
    // Always obfuscate the default headers (cookies and CSRF tokens included), and append any configured headers.
    // Provided as a bean (replacing Logbook's own headerFilter) rather than by appending to the properties,
    // as Logbook may create its header filter before this configuration is instantiated.
    @Bean
    @ConditionalOnMissingBean(HeaderFilter.class)
    public HeaderFilter headerFilter(LogbookProperties properties) {
        Set<String> headers = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        headers.addAll(DEFAULT_OBFUSCATE_HEADERS);
        headers.addAll(properties.getObfuscate().getHeaders());
        return HeaderFilters.replaceHeaders(headers, properties.getObfuscate().getReplacement());
    }

    @Bean
    @ConditionalOnMissingBean(RemoteHttpMessageContextSupplier.class)
    public RemoteHttpMessageContextSupplier remoteHttpMessageContextSupplier() {
        // by default, verify syntax of all remote JSON payloads
        return new DefaultRemoteHttpMessageContextSupplier();
    }

    @Bean
    @ConditionalOnMissingBean(Sink.class)
    @ConditionalOnBean({ RequestHttpMessageStateSupplierSource.class, ResponseHttpMessageStateSupplierSource.class,
            RemoteHttpMessageContextSupplier.class })
    public Sink asyncSink(RequestHttpMessageStateSupplierSource requestHttpMessageStateSupplierSource,
            ResponseHttpMessageStateSupplierSource responseHttpMessageStateSupplierSource,
            RemoteHttpMessageContextSupplier remoteHttpMessageContextSupplier) {
        Logger logger = LoggerFactory.getLogger(loggerName);
        Level level = LogbookLoggingAutoConfiguration.parseLevel(loggerLevel);

        return createAsyncMachineReadableSink(logger, level, requestHttpMessageStateSupplierSource,
                responseHttpMessageStateSupplierSource, remoteHttpMessageContextSupplier);
    }

    // ignore HttpLogFormatter and HttpLogWriter
    @Bean
    @ConditionalOnMissingBean(Sink.class)
    public Sink sink(RemoteHttpMessageContextSupplier remoteHttpMessageContextSupplier) {
        Logger logger = LoggerFactory.getLogger(loggerName);
        Level level = parseLevel(loggerLevel);

        // externalized decision on whether to trust incoming JSON is well-formed
        // for example an authorized client could be trusted

        return createMachineReadbleSink(logger, level, remoteHttpMessageContextSupplier);
    }

}
