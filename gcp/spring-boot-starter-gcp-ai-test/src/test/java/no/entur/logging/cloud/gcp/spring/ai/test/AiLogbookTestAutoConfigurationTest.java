package no.entur.logging.cloud.gcp.spring.ai.test;

import no.entur.logging.cloud.gcp.spring.ai.test.logbook.AiLogLevelLogstashLogbackSink;
import no.entur.logging.cloud.gcp.spring.ai.test.logbook.AiOndemandLogLevelLogstashLogbackSink;
import no.entur.logging.cloud.logbook.ondemand.state.HttpMessageState;
import no.entur.logging.cloud.logbook.ondemand.state.RequestHttpMessageStateSupplierSource;
import no.entur.logging.cloud.logbook.ondemand.state.ResponseHttpMessageStateSupplierSource;
import no.entur.logging.cloud.spring.logbook.LogbookLoggingAutoConfiguration;
import no.entur.logging.cloud.spring.logbook.LogbookLoggingCloudProperties;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.zalando.logbook.Sink;

import static com.google.common.truth.Truth.assertThat;
import static org.mockito.Mockito.mock;

class AiLogbookTestAutoConfigurationTest {

    private AnnotationConfigApplicationContext context() {
        AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext();
        // The AI sink is registered before Logbook supplies the default RemoteHttpMessageContextSupplier.
        context.register(AiLogbookTestAutoConfiguration.AiSinks.class, LogbookLoggingAutoConfiguration.class,
                LogbookLoggingCloudProperties.class);
        return context;
    }

    @Test
    void usesTheOnDemandSinkWithTheDefaultRemoteContextSupplier() {
        try (var context = context()) {
            context.registerBean(RequestHttpMessageStateSupplierSource.class, () -> () -> () -> HttpMessageState.UNKNOWN);
            context.registerBean(ResponseHttpMessageStateSupplierSource.class, () -> () -> () -> HttpMessageState.UNKNOWN);
            context.refresh();
            assertThat(context.getBean(Sink.class)).isInstanceOf(AiOndemandLogLevelLogstashLogbackSink.class);
        }
    }

    @Test
    void usesTheEagerSinkWithoutOnDemandSuppliers() {
        try (var context = context()) {
            context.refresh();
            assertThat(context.getBean(Sink.class)).isInstanceOf(AiLogLevelLogstashLogbackSink.class);
        }
    }

    @Test
    void keepsTheUserProvidedSink() {
        try (var context = context()) {
            Sink custom = mock(Sink.class);
            context.registerBean(Sink.class, () -> custom);
            context.refresh();
            assertThat(context.getBean(Sink.class)).isSameInstanceAs(custom);
        }
    }
}
