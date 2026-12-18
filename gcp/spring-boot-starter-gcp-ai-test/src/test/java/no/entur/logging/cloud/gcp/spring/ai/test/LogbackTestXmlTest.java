package no.entur.logging.cloud.gcp.spring.ai.test;

import ch.qos.logback.classic.LoggerContext;
import ch.qos.logback.classic.joran.JoranConfigurator;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.classic.util.LogbackMDCAdapter;
import ch.qos.logback.core.Appender;
import ch.qos.logback.core.status.Status;
import ch.qos.logback.core.status.StatusUtil;
import net.logstash.logback.encoder.CompositeJsonEncoder;
import no.entur.logging.cloud.appender.scope.DefaultLoggingScope;
import no.entur.logging.cloud.appender.scope.LoggingScopeAsyncAppender;
import no.entur.logging.cloud.appender.scope.LoggingScopeFlushMode;
import no.entur.logging.cloud.appender.scope.LoggingScopeProvider;
import no.entur.logging.cloud.gcp.logback.logstash.StackdriverLogstashEncoder;
import no.entur.logging.cloud.gcp.spring.ai.test.logbook.AiOndemandLogLevelLogstashLogbackSink;
import no.entur.logging.cloud.logback.logstash.test.CompositeConsoleAsyncAppenderLogging;
import no.entur.logging.cloud.logback.logstash.test.ai.AiCompositeConsoleAsyncAppenderLogging;
import no.entur.logging.cloud.logback.logstash.test.ai.AiJsonEncoderAppender;
import no.entur.logging.cloud.logback.logstash.test.junit.LogbackTestExtension;
import no.entur.logging.cloud.logbook.MessageComposer;
import no.entur.logging.cloud.logbook.ondemand.state.HttpMessageState;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.slf4j.event.Level;
import org.zalando.logbook.Origin;
import org.zalando.logbook.Sink;
import org.zalando.logbook.test.MockHttpRequest;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

import static com.google.common.truth.Truth.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

/** The starter's logback-test.xml with this artifact on the classpath: AI mode only with the flag. */
public class LogbackTestXmlTest {

    /** Finds the encoder as the logging assertions do. */
    private static class EncoderSearch extends LogbackTestExtension {
        CompositeJsonEncoder search(Iterator<Appender<ILoggingEvent>> appenders) {
            return searchCompositeJsonEncoder(appenders);
        }
    }

    @Test
    public void aiModeWithTheFlag(@TempDir Path directory) throws Exception {
        LoggerContext context = configure("true", directory);
        try {
            List<Appender<ILoggingEvent>> appenders = rootAppenders(context);
            assertThat(appenders).hasSize(2);
            assertThat(appenders.get(0)).isInstanceOf(AiCompositeConsoleAsyncAppenderLogging.class);
            assertThat(appenders.get(1)).isInstanceOf(AiJsonEncoderAppender.class);

            assertThat(new EncoderSearch().search(appenders.iterator())).isInstanceOf(StackdriverLogstashEncoder.class);

            context.getLogger(LogbackTestXmlTest.class).warn("Written to the compact file");
            assertThat(new StatusUtil(context).getHighestLevel(0)).isLessThan(Status.ERROR);
        } finally {
            context.stop();
        }
        Path compact = directory.resolve("test." + ProcessHandle.current().pid() + ".compact");
        assertThat(Files.readString(compact, StandardCharsets.UTF_8)).contains("Written to the compact file");
    }

    @Test
    public void frameworkFramesAreLeftOutOfTheCompactFileByPackage(@TempDir Path directory) throws Exception {
        // a frame of the JDK as the JVM gives it, with its module name (java.base/java.util.ArrayList.forEach)
        List<StackTraceElement> trace = new ArrayList<>();
        new ArrayList<>(List.of(1)).forEach(i -> trace.addAll(List.of(new Throwable().getStackTrace())));
        StackTraceElement jdk = trace.stream().filter(frame -> frame.getClassName().equals("java.util.ArrayList")).findFirst().orElseThrow();
        IllegalStateException exception = new IllegalStateException("failed");
        exception.setStackTrace(new StackTraceElement[] { jdk,
                new StackTraceElement("io.grpc.stub.ClientCalls", "blockingUnaryCall", "ClientCalls.java", 2),
                new StackTraceElement("no.entur.portfolio.grpc.PortfolioService", "get", "PortfolioService.java", 3),
                new StackTraceElement("no.entur.portfolio.App", "main", "App.java", 4) });

        LoggerContext context = configure("true", directory);
        try {
            context.getLogger(LogbackTestXmlTest.class).error("Call failed", exception);
        } finally {
            context.stop();
        }
        Path compact = directory.resolve("test." + ProcessHandle.current().pid() + ".compact");
        String line = Files.readAllLines(compact, StandardCharsets.UTF_8).stream().filter(l -> l.contains("Call failed")).findFirst().orElseThrow();
        // the frames of the project, although its package contains 'io.grpc'; not those of the JDK and gRPC
        assertThat(line).endsWith("| java.lang.IllegalStateException: failed"
                + " | at no.entur.portfolio.grpc.PortfolioService.get(PortfolioService.java:3) | at no.entur.portfolio.App.main(App.java:4)");
    }

    @Test
    public void onlyReleasedRequestsAreValidatedAndWrittenToTheFullFile(@TempDir Path directory) throws Exception {
        LoggerContext context = configure("true", directory);
        JsonMapper mapper = spy(JsonMapper.builder().build());
        try {
            MessageComposer composer = new MessageComposer(false, false, false, true, false);
            Sink sink = AiOndemandLogLevelLogstashLogbackSink.newBuilder()
                    .withLogger(context.getLogger("http")).withLogLevel(Level.INFO)
                    .withJsonFactory(mapper).withMaxSize(1024).withMaxBodySize(1024)
                    .withValidateRequestJsonBodyWellformed(() -> () -> HttpMessageState.UNKNOWN)
                    .withMessageComposers(composer, composer).build();
            var async = (LoggingScopeAsyncAppender) context.getLogger(org.slf4j.Logger.ROOT_LOGGER_NAME).getAppender("AI_FILE_ASYNC");

            logScopedRequest(sink, async, "discarded", false);
            verifyNoInteractions(mapper);
            logScopedRequest(sink, async, "released", true);
            verify(mapper).createParser(any(InputStream.class));
        } finally {
            context.stop();
        }
        String full = Files.readString(directory.resolve("test." + ProcessHandle.current().pid() + ".full"));
        assertThat(full).doesNotContain("discarded");
        assertThat(full).contains("body: {\"id\":\"released\"}");
    }

    private static void logScopedRequest(Sink sink, LoggingScopeAsyncAppender async, String id, boolean release) throws IOException {
        var scope = new DefaultLoggingScope(event -> true, event -> false, LoggingScopeFlushMode.LAZY, async);
        LoggingScopeProvider provider = () -> scope;
        async.addScopeProvider(provider);
        try {
            sink.write(null, MockHttpRequest.create().withOrigin(Origin.REMOTE).withMethod("POST").withPath("/" + id)
                    .withContentType("application/json").withBodyAsString("{\"id\":\"" + id + "\"}"));
            if (release) {
                scope.failure();
            }
            scope.write();
        } finally {
            async.getScopeProviders().remove(provider);
        }
    }

    @Test
    public void consoleWithoutTheFlag(@TempDir Path directory) throws Exception {
        LoggerContext context = configure("false", directory);
        try {
            List<Appender<ILoggingEvent>> appenders = rootAppenders(context);
            assertThat(appenders).hasSize(1);
            assertThat(appenders.get(0).getName()).isEqualTo("STDOUT_ASYNC");
            assertThat(appenders.get(0).getClass()).isEqualTo(CompositeConsoleAsyncAppenderLogging.class);
        } finally {
            context.stop();
        }
        try (var files = Files.list(directory)) {
            assertThat(files.toList()).isEmpty();
        }
    }

    private LoggerContext configure(String enabled, Path directory) throws Exception {
        LoggerContext context = new LoggerContext();
        context.setMDCAdapter(new LogbackMDCAdapter());
        // context properties take precedence over system properties
        context.putProperty("entur.logging.ai.enabled", enabled);
        context.putProperty("entur.logging.ai.file", directory.resolve("test").toString());

        JoranConfigurator configurator = new JoranConfigurator();
        configurator.setContext(context);
        configurator.doConfigure(getClass().getResource("/logback-test.xml"));

        assertThat(new StatusUtil(context).getHighestLevel(0)).isLessThan(Status.ERROR);
        return context;
    }

    private static List<Appender<ILoggingEvent>> rootAppenders(LoggerContext context) {
        List<Appender<ILoggingEvent>> appenders = new ArrayList<>();
        context.getLogger(org.slf4j.Logger.ROOT_LOGGER_NAME).iteratorForAppenders().forEachRemaining(appenders::add);
        return appenders;
    }
}
