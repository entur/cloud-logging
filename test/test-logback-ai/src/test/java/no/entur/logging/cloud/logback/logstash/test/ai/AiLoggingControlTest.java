package no.entur.logging.cloud.logback.logstash.test.ai;

import static com.google.common.truth.Truth.assertThat;

import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import ch.qos.logback.classic.LoggerContext;
import ch.qos.logback.classic.encoder.PatternLayoutEncoder;

public class AiLoggingControlTest {

    @Test
    public void aiFilesAreWrittenWhileTheirAppenderRuns(@TempDir Path directory) {
        LoggerContext context = new LoggerContext();
        AiFileAppender appender = new AiFileAppender();
        appender.setContext(context);
        appender.setFile(directory.resolve("ai.compact").toString());
        PatternLayoutEncoder encoder = new PatternLayoutEncoder();
        encoder.setContext(context);
        encoder.setPattern("%msg%n");
        encoder.start();
        appender.setEncoder(encoder);

        assertThat(AiLoggingControl.isAiFileRunning(context)).isFalse();
        appender.start();
        assertThat(AiLoggingControl.isAiFileRunning(context)).isTrue();
        assertThat(AiLoggingControl.isAiFileRunning(new LoggerContext())).isFalse();

        // as when logging is configured again without the AI files, for example by Spring Boot with logging.config
        appender.stop();
        assertThat(AiLoggingControl.isAiFileRunning(context)).isFalse();
    }
}
