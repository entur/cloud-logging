package no.entur.logging.cloud.logback.logstash.test.ai;

import ch.qos.logback.classic.spi.ILoggingEvent;
import no.entur.logging.cloud.logback.logstash.test.CompositeConsoleAsyncAppenderLogging;
import no.entur.logging.cloud.logback.logstash.test.CompositeConsoleOutputType;

/**
 * AI mode: the async appender of <code>logback-ai.xml</code>. As the console's, so that on-demand logging and the logging assertions
 * ({@code LogbackTestExtension}) work as without AI mode; in addition it collects the WARN/ERROR events of each test for the summary
 * file and tags every event with the test which logged it.
 */
public class AiCompositeConsoleAsyncAppenderLogging extends CompositeConsoleAsyncAppenderLogging {

    @Override
    protected void append(ILoggingEvent eventObject) {
        // the WARN/ERROR events of a failed test are shown in the summary file; never at the cost of the event itself
        try {
            AiTestEvents.logged(eventObject);
        } catch (RuntimeException e) {
            addWarn("Unable to keep the event for the summary file", e);
        }

        super.append(eventObject);
    }

    @Override
    protected ILoggingEvent newEvent(ILoggingEvent eventObject, CompositeConsoleOutputType output) {
        // the test running on the logging thread, taken now: the files are written on the thread of this appender
        return new AiCompositeConsoleOutputLoggingEvent(eventObject, output, AiTestThread.tag());
    }
}
