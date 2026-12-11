package no.entur.logging.cloud.logbook.logbook.test;

import no.entur.logging.cloud.logbook.AbstractSinkBuilder;
import no.entur.logging.cloud.logbook.LogLevelLogstashLogbackSink;
import no.entur.logging.cloud.logbook.MessageComposer;
import no.entur.logging.cloud.logbook.logbook.test.ondemand.PrettyPrintingOndemandLogLevelLogstashLogbackSink;
import no.entur.logging.cloud.logbook.ondemand.OndemandLogLevelLogstashLogbackSink;
import org.entur.jackson.tools.jsh.DefaultSyntaxHighlighter;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.slf4j.LoggerFactory;
import org.slf4j.event.Level;
import org.zalando.logbook.Sink;

import java.util.function.Supplier;
import java.util.stream.Stream;

import static com.google.common.truth.Truth.assertThat;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

class SinkBuilderSizeTest {

    static Stream<Arguments> builders() {
        var eager = LogLevelLogstashLogbackSink.newBuilder();
        var onDemand = OndemandLogLevelLogstashLogbackSink.newBuilder();
        var pretty = PrettyPrintingLogLevelLogstashLogbackSink.newBuilder();
        var prettyOnDemand = PrettyPrintingOndemandLogLevelLogstashLogbackSink.newBuilder();
        var plain = new PrettyPrintingSink.Builder().withSyntaxHighlighter(DefaultSyntaxHighlighter.newBuilder().build());
        return Stream.of(sink(eager, eager::build), sink(onDemand, onDemand::build), sink(pretty, pretty::build),
                sink(prettyOnDemand, prettyOnDemand::build), sink(plain, plain::build));
    }

    private static Arguments sink(AbstractSinkBuilder<?, ?> builder, Supplier<Sink> build) {
        var composer = new MessageComposer(false, false, false, true, false);
        builder.withLogger(LoggerFactory.getLogger(SinkBuilderSizeTest.class));
        builder.withLogLevel(Level.INFO);
        builder.withMessageComposers(composer, composer);
        return Arguments.of(Named.of(builder.getClass().getEnclosingClass().getSimpleName(), builder), build);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("builders")
    void rejectsLargerBodyLimitAtBuildTimeButAcceptsEquality(AbstractSinkBuilder<?, ?> builder, Supplier<Sink> build) {
        builder.withMaxBodySize(129);
        builder.withMaxSize(128);
        var error = assertThrows(IllegalStateException.class, build::get);
        assertThat(error).hasMessageThat().contains("maxBodySize (129) must not exceed maxSize (128)");

        builder.withMaxSize(129);
        assertDoesNotThrow(build::get);
    }
}
