package no.entur.logging.cloud.spring.logbook.test;

import static org.mockito.Mockito.mock;

import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.zalando.logbook.Sink;

@SpringBootApplication
public class DemoApplication {

    /**
     * A sink of the project's own, so that tests can switch it on with a property.
     */
    @Bean
    @ConditionalOnProperty(name = "demo.custom-sink.enabled", havingValue = "true")
    public Sink customSink() {
        return mock(Sink.class);
    }
}
