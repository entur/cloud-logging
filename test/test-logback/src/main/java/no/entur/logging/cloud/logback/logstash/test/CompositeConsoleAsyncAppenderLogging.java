package no.entur.logging.cloud.logback.logstash.test;

import ch.qos.logback.classic.spi.ILoggingEvent;
import no.entur.logging.cloud.appender.scope.LoggingScopeAsyncAppender;

public class CompositeConsoleAsyncAppenderLogging extends LoggingScopeAsyncAppender {

    private CompositeConsoleLoggingEventListener listener;

    public void setListener(CompositeConsoleLoggingEventListener listener) {
        this.listener = listener;
    }

    @Override
    protected void append(ILoggingEvent eventObject) {
        CompositeConsoleOutputType output = CompositeConsoleOutputControl.getOutput();

        super.append(newEvent(eventObject, output));
    }

    /**
     * Wraps a logged event together with the console output chosen for it. Called on the thread which logged the event, so a subclass
     * can take more state of that thread along with the event.
     */
    protected ILoggingEvent newEvent(ILoggingEvent eventObject, CompositeConsoleOutputType output) {
        return new DefaultCompositeConsoleOutputLoggingEvent(eventObject, output);
    }

    /**
     * Queues an event for the attached appender without offering it to the listener, so that it is written in order with the other
     * events but is not seen by logging assertions.
     */
    public void putUnobserved(ILoggingEvent eventObject) {
        super.put(eventObject);
    }

    @Override
    public void put(ILoggingEvent eventObject) {
        super.put(eventObject);

        CompositeConsoleLoggingEventListener listener = this.listener; // defensive copy
        if(listener != null) {
            listener.put(eventObject);
        }
    }
}
