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

    @Test
    public void anEmptyFileNameIsUnsetInTheLogFilesAsInTheSummary() {
        String before = System.getProperty(AiLoggingControl.AI_FILE_PROPERTY);
        try {
            String defaultFile = System.getProperty("java.io.tmpdir") + "/entur-logging-ai";
            System.setProperty(AiLoggingControl.AI_FILE_PROPERTY, "");
            assertThat(AiLoggingControl.aiFile()).isEqualTo(defaultFile);
            assertThat(fileOf(new LoggerContext())).isEqualTo(defaultFile);

            System.setProperty(AiLoggingControl.AI_FILE_PROPERTY, "/tmp/build/test");
            assertThat(fileOf(new LoggerContext())).isEqualTo("/tmp/build/test");

            // a property of the logger context comes first, as in logback's own lookup
            LoggerContext context = new LoggerContext();
            context.putProperty(AiLoggingControl.AI_FILE_PROPERTY, "/tmp/context/test");
            assertThat(fileOf(context)).isEqualTo("/tmp/context/test");
            context.putProperty(AiLoggingControl.AI_FILE_PROPERTY, "");
            assertThat(fileOf(context)).isEqualTo("/tmp/build/test");
        } finally {
            if (before == null) {
                System.clearProperty(AiLoggingControl.AI_FILE_PROPERTY);
            } else {
                System.setProperty(AiLoggingControl.AI_FILE_PROPERTY, before);
            }
        }
    }

    private static String fileOf(LoggerContext context) {
        AiFilePropertyDefiner definer = new AiFilePropertyDefiner();
        definer.setContext(context);
        return definer.getPropertyValue();
    }
}
