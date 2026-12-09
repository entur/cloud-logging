package no.entur.logging.cloud.appender;

import ch.qos.logback.core.AppenderBase;
import ch.qos.logback.core.ContextBase;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static com.google.common.truth.Truth.assertThat;

public class AsyncAppenderBaseTest {

    @Test
    public void workerDoesNotWaitForSpaceInItsOwnQueue() throws Exception {
        AsyncAppenderBase<String> appender = new AsyncAppenderBase<>();
        appender.setContext(new ContextBase());
        appender.setName("test");
        appender.setQueueSize(1);

        List<String> written = new CopyOnWriteArrayList<>();
        CountDownLatch firstWritten = new CountDownLatch(1);

        AppenderBase<String> delegate = new AppenderBase<>() {
            @Override
            protected void append(String event) {
                written.add(event);
                if (event.equals("first")) {
                    // i.e. something logs while the worker writes a log statement, more than fits in the queue
                    for (int i = 0; i < 3; i++) {
                        appender.doAppend("from worker " + i);
                    }
                    firstWritten.countDown();
                }
            }
        };
        delegate.setContext(appender.getContext());
        delegate.start();

        appender.addAppender(delegate);
        appender.start();
        try {
            appender.doAppend("first");

            assertThat(firstWritten.await(10, TimeUnit.SECONDS)).isTrue();
        } finally {
            appender.stop();
        }
        // what does not fit in the queue is dropped
        assertThat(written).containsExactly("first", "from worker 0").inOrder();
    }
}
