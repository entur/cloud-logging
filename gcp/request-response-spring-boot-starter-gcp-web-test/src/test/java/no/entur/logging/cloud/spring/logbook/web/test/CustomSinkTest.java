package no.entur.logging.cloud.spring.logbook.web.test;

import static com.google.common.truth.Truth.assertThat;
import static org.mockito.Mockito.mock;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Bean;
import org.zalando.logbook.Sink;

/**
 * A sink of the project's own is kept, also with on-demand logging.
 */
@SpringBootTest(properties = "entur.logging.http.ondemand.enabled=true")
public class CustomSinkTest {

    @TestConfiguration
    static class CustomSinkConfiguration {

        @Bean
        Sink customSink() {
            return mock(Sink.class);
        }
    }

    @Autowired
    private ApplicationContext context;

    @Test
    public void customSinkIsKept() {
        assertThat(context.getBeansOfType(Sink.class).keySet()).containsExactly("customSink");
    }
}
