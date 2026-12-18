package no.entur.logging.cloud.spring.logbook.test;

import static com.google.common.truth.Truth.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.zalando.logbook.Sink;

/**
 * A sink of the project's own is kept, also with on-demand logging.
 */
@SpringBootTest(properties = {
        "demo.custom-sink.enabled=true",
        "entur.logging.http.ondemand.enabled=true"
})
public class CustomSinkTest {

    @Autowired
    private ApplicationContext context;

    @Test
    public void customSinkIsKept() {
        assertThat(context.getBeansOfType(Sink.class).keySet()).containsExactly("customSink");
    }
}
