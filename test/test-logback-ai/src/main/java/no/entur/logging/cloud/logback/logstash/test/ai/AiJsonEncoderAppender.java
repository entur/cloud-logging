package no.entur.logging.cloud.logback.logstash.test.ai;

import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.ConsoleAppender;

/**
 * AI mode: writes nothing. Holds the JSON encoder of the console, which the logging assertions ({@code LogbackTestExtension},
 * {@code LogStatements}) use to evaluate log statements: they look for a console appender with a JSON encoder on the root logger,
 * which is why this is a {@link ConsoleAppender}.
 */
public class AiJsonEncoderAppender extends ConsoleAppender<ILoggingEvent> {

    @Override
    protected void append(ILoggingEvent event) {
        // intentionally empty: in AI mode, nothing goes to the console
    }
}
