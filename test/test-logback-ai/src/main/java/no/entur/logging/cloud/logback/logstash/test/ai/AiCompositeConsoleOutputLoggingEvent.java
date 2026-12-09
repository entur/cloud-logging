package no.entur.logging.cloud.logback.logstash.test.ai;

import ch.qos.logback.classic.spi.ILoggingEvent;
import no.entur.logging.cloud.logback.logstash.test.CompositeConsoleOutputType;
import no.entur.logging.cloud.logback.logstash.test.DefaultCompositeConsoleOutputLoggingEvent;

/** A logged event with the test or tests it may belong to, as written to the AI files (see {@link AiTestThread#tag()}). */
public class AiCompositeConsoleOutputLoggingEvent extends DefaultCompositeConsoleOutputLoggingEvent {

    private final String aiTest;

    /** @param aiTest the test or tests the event may belong to, or null */
    public AiCompositeConsoleOutputLoggingEvent(ILoggingEvent event, CompositeConsoleOutputType compositeConsoleOutputType, String aiTest) {
        super(event, compositeConsoleOutputType);
        this.aiTest = aiTest;
    }

    public String getAiTest() {
        return aiTest;
    }
}
