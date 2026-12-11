package no.entur.logging.cloud.spring.logbook.test;

import static com.google.common.truth.Truth.assertThat;
import static org.mockito.Mockito.mock;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import net.logstash.logback.marker.LogstashMarker;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.autoconfigure.AutoConfigureAfter;
import org.springframework.boot.autoconfigure.AutoConfigureBefore;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.zalando.logbook.Sink;
import org.zalando.logbook.Origin;
import org.zalando.logbook.test.MockHttpRequest;

import tools.jackson.core.JsonGenerator;
import tools.jackson.core.json.JsonFactory;

import java.io.StringWriter;

import no.entur.logging.cloud.appender.scope.LoggingScopePostProcessing;
import no.entur.logging.cloud.logbook.LogLevelLogstashLogbackSink;
import no.entur.logging.cloud.logbook.RequestResponseSingleFieldAppendingMarker;
import no.entur.logging.cloud.logbook.logbook.test.CompositeSink;
import no.entur.logging.cloud.logbook.logbook.test.PrettyPrintingLogLevelLogstashLogbackSink;
import no.entur.logging.cloud.logbook.logbook.test.ondemand.PrettyPrintingOndemandLogLevelLogstashLogbackSink;
import no.entur.logging.cloud.logbook.ondemand.OndemandLogLevelLogstashLogbackSink;
import no.entur.logging.cloud.logbook.ondemand.state.HttpMessageState;
import no.entur.logging.cloud.logbook.ondemand.state.RequestHttpMessageStateSupplierSource;
import no.entur.logging.cloud.logbook.ondemand.state.ResponseHttpMessageStateSupplierSource;
import no.entur.logging.cloud.spring.logbook.LogbookLoggingAutoConfiguration;
import no.entur.logging.cloud.spring.logbook.LogbookLoggingCloudProperties;
import no.entur.logging.cloud.spring.logbook.web.LogbookWebAutoConfiguration;
import no.entur.logging.cloud.spring.ondemand.web.properties.OndemandProperties;

public class LogbookLoggingTestAutoConfigurationTest {

    /**
     * Registers the on-demand state suppliers in the order LogbookWebAutoConfiguration has with on-demand logging: after this test
     * auto-configuration (it sorts later), before LogbookLoggingAutoConfiguration (which registers the RemoteHttpMessageContextSupplier).
     */
    @Configuration(proxyBeanMethods = false)
    @AutoConfigureAfter(LogbookLoggingTestAutoConfiguration.class)
    @AutoConfigureBefore(LogbookLoggingAutoConfiguration.class)
    static class OndemandStateSuppliers {

        @Bean
        RequestHttpMessageStateSupplierSource requestHttpMessageStateSupplierSource() {
            return () -> () -> HttpMessageState.UNKNOWN;
        }

        @Bean
        ResponseHttpMessageStateSupplierSource responseHttpMessageStateSupplierSource() {
            return () -> () -> HttpMessageState.UNKNOWN;
        }
    }

    @Configuration(proxyBeanMethods = false)
    @EnableConfigurationProperties(OndemandProperties.class)
    static class OndemandPropertiesConfiguration {
    }

    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            // provided by the GCP modules
            .withBean(LogbookLoggingCloudProperties.class, LogbookLoggingCloudProperties::new);

    @Test
    public void onDemandLoggingUsesTheOnDemandSinksAsInProduction() {
        contextRunner
                .withConfiguration(AutoConfigurations.of(LogbookLoggingTestAutoConfiguration.class, OndemandStateSuppliers.class,
                        LogbookLoggingAutoConfiguration.class))
                .run(context -> {
                    assertThat(context.getBeansOfType(Sink.class)).hasSize(1);
                    CompositeSink sink = (CompositeSink) context.getBean(Sink.class);
                    assertThat(sink.getMachineReadableJsonSink()).isInstanceOf(OndemandLogLevelLogstashLogbackSink.class);
                    assertThat(sink.getHumanReadableJsonSink()).isInstanceOf(PrettyPrintingOndemandLogLevelLogstashLogbackSink.class);
                });
    }

    @Test
    public void onDemandWebAutoConfigurationDefersAndValidatesRemoteJsonBody() {
        contextRunner
                .withPropertyValues("entur.logging.http.ondemand.enabled=true")
                .withBean(HttpServletRequest.class, () -> mock(HttpServletRequest.class))
                .withBean(HttpServletResponse.class, () -> mock(HttpServletResponse.class))
                .withUserConfiguration(OndemandPropertiesConfiguration.class)
                .withConfiguration(AutoConfigurations.of(LogbookLoggingTestAutoConfiguration.class, LogbookWebAutoConfiguration.class,
                        LogbookLoggingAutoConfiguration.class))
                .run(context -> {
                    CompositeSink sink = (CompositeSink) context.getBean(Sink.class);
                    OndemandLogLevelLogstashLogbackSink machineReadableSink =
                            (OndemandLogLevelLogstashLogbackSink) sink.getMachineReadableJsonSink();

                    RequestResponseSingleFieldAppendingMarker marker = machineReadableSink.createRequestMarker(
                            MockHttpRequest.create()
                                    .withOrigin(Origin.REMOTE)
                                    .withPath("/api/entity")
                                    .withContentType("application/json")
                                    .withBodyAsString("{\"message\":\"deferred\"}"));

                    assertThat(marker).isInstanceOf(LoggingScopePostProcessing.class);
                    ((LoggingScopePostProcessing) marker).performPostProcessing();

                    assertThat(write(marker)).contains("\"body\":{\"message\":\"deferred\"}");
                });
    }

    @Test
    public void withoutOnDemandLoggingTheSinksWriteAtOnce() {
        contextRunner
                .withConfiguration(AutoConfigurations.of(LogbookLoggingTestAutoConfiguration.class, LogbookLoggingAutoConfiguration.class))
                .run(context -> {
                    CompositeSink sink = (CompositeSink) context.getBean(Sink.class);
                    assertThat(sink.getMachineReadableJsonSink()).isInstanceOf(LogLevelLogstashLogbackSink.class);
                    assertThat(sink.getHumanReadableJsonSink()).isInstanceOf(PrettyPrintingLogLevelLogstashLogbackSink.class);
                });
    }

    @Test
    public void aSinkOfTheProjectIsKept() {
        Sink custom = mock(Sink.class);
        contextRunner
                .withBean(Sink.class, () -> custom)
                .withConfiguration(AutoConfigurations.of(LogbookLoggingTestAutoConfiguration.class, OndemandStateSuppliers.class,
                        LogbookLoggingAutoConfiguration.class))
                .run(context -> assertThat(context.getBean(Sink.class)).isSameInstanceAs(custom));
    }

    private static String write(LogstashMarker marker) {
        StringWriter writer = new StringWriter();
        try (JsonGenerator generator = new JsonFactory().createGenerator(writer)) {
            generator.writeStartObject();
            marker.writeTo(generator);
            generator.writeEndObject();
        } catch (Exception e) {
            throw new AssertionError(e);
        }
        return writer.toString();
    }
}
