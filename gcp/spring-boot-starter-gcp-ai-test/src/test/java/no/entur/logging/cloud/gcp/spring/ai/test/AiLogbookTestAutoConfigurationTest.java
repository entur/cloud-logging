package no.entur.logging.cloud.gcp.spring.ai.test;

import no.entur.logging.cloud.gcp.spring.ai.test.logbook.AiLogLevelLogstashLogbackSink;
import no.entur.logging.cloud.logbook.DefaultRemoteHttpMessageContextSupplier;
import no.entur.logging.cloud.logbook.ondemand.state.HttpMessageState;
import no.entur.logging.cloud.logbook.ondemand.state.RequestHttpMessageStateSupplierSource;
import no.entur.logging.cloud.logbook.ondemand.state.ResponseHttpMessageStateSupplierSource;
import no.entur.logging.cloud.spring.logbook.LogbookLoggingCloudProperties;
import no.entur.logging.cloud.spring.logbook.properties.FormatProperties;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.zalando.logbook.Sink;

import static com.google.common.truth.Truth.assertThat;
import static org.mockito.Mockito.mock;

class AiLogbookTestAutoConfigurationTest {

    private AnnotationConfigApplicationContext onDemandContext() {
        AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext();
        context.register(DefaultRemoteHttpMessageContextSupplier.class, LogbookLoggingCloudProperties.class, FormatProperties.class);
        context.registerBean(RequestHttpMessageStateSupplierSource.class, () -> () -> () -> HttpMessageState.UNKNOWN);
        context.registerBean(ResponseHttpMessageStateSupplierSource.class, () -> () -> () -> HttpMessageState.UNKNOWN);
        context.register(AiLogbookTestAutoConfiguration.AiSinks.class);
        return context;
    }

    @Test
    void usesTheSameSinkWhenOnDemandSuppliersArePresent() {
        try (var context = onDemandContext()) {
            context.refresh();
            assertThat(context.getBean(Sink.class)).isInstanceOf(AiLogLevelLogstashLogbackSink.class);
        }
    }

    @Test
    void keepsTheUserProvidedSink() {
        try (var context = onDemandContext()) {
            Sink custom = mock(Sink.class);
            context.registerBean(Sink.class, () -> custom);
            context.refresh();
            assertThat(context.getBean(Sink.class)).isSameInstanceAs(custom);
        }
    }
}
