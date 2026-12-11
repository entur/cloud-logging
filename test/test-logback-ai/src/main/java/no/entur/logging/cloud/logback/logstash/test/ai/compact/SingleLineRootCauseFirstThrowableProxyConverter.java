package no.entur.logging.cloud.logback.logstash.test.ai.compact;

import ch.qos.logback.classic.pattern.RootCauseFirstThrowableProxyConverter;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.CoreConstants;
import no.entur.logging.cloud.logback.logstash.test.ai.common.AiText;

import java.util.List;
import java.util.regex.Pattern;

/**
 * Root-cause-first stack trace rendered on a single line, so that a trace can be found and read with grep.
 * Options: depth followed by packages whose frames are left out. A package matches the start of a frame's class name, after a class
 * loader or module name ({@code at java.base/java.util.ArrayList.forEach(..)} is in {@code java.util}), so {@code io.grpc} does not leave
 * out {@code no.entur.portfolio.grpc}. Unlike {@code %rEx}, an option is not matched anywhere in the frame, and is not an evaluator.
 * Frames per exception and the number of exceptions are limited by {@link CompactSettings#stackTraceMaxLines()} and
 * {@link CompactSettings#stackTraceMaxCauses()}; logback's own markers ({@code [N skipped]}, {@code ... N common frames omitted}) are dropped.
 * Output is empty if there is no exception, otherwise it starts with a separator, e.g.
 * {@code  | java.lang.RuntimeException: root | at a.B.c(B.java:1) | [... 3 frames omitted] | Wrapped by: java.lang.IllegalStateException: boom | ...}.
 */
public class SingleLineRootCauseFirstThrowableProxyConverter extends RootCauseFirstThrowableProxyConverter {

    private static final String SEPARATOR = " | ";

    private static final String SKIPPED_SUFFIX = " skipped]";

    // a stack frame, 'at package.Class.method(Source.java:1)'; not a message line such as Jackson's 'at [Source: ...]'
    // class loader and module names may come first, as in at app//com.example.App.run(..) or at com.example.app@1.2.3+4/com.example.App.run(..)
    private static final Pattern FRAME = Pattern.compile("^at [\\w$./<>@+-]+\\(");

    private static final String AT = "at ";

    // the packages of frames to leave out
    private List<String> excludedPackages = List.of();

    @Override
    public void start() {
        List<String> options = getOptionList();
        if (options != null && options.size() > 1) {
            // matched here, not by logback, which leaves out every frame that contains an option anywhere
            excludedPackages = List.copyOf(options.subList(1, options.size()));
            setOptionList(List.copyOf(options.subList(0, 1)));
        }
        super.start();
    }

    @Override
    public String convert(ILoggingEvent event) {
        String multiLine = super.convert(event);
        if (multiLine == null || multiLine.isBlank()) {
            return "";
        }

        int maxFrames = CompactSettings.stackTraceMaxLines();
        int maxCauses = CompactSettings.stackTraceMaxCauses();

        StringBuilder builder = new StringBuilder(multiLine.length() + 16);
        int maxMessage = CompactSettings.messageMax();
        int causes = 0;
        int frames = 0;
        int omittedFrames = 0;
        int messageLength = 0;
        boolean messageCut = false;
        for (String line : multiLine.lines().toList()) {
            String trimmed = AiText.singleLine(line.strip());
            if (trimmed.isEmpty() || isLogbackMarker(trimmed)) {
                continue;
            }
            // logback indents suppressed exceptions and their causes; only the causes of the logged exception are at the start of a line
            boolean nested = Character.isWhitespace(line.charAt(0));
            if (FRAME.matcher(trimmed).lookingAt()) {
                if (isExcluded(trimmed)) {
                    continue;
                }
                frames++;
                if (maxFrames > 0 && frames > maxFrames) {
                    omittedFrames++;
                    continue;
                }
                builder.append(SEPARATOR).append(withoutSkippedNote(trimmed));
            } else if (causes == 0 || isExceptionHeader(trimmed)) {
                appendOmitted(builder, omittedFrames);
                omittedFrames = 0;
                frames = 0;
                // suppressed exceptions (and their causes) are not causes: they do not count, so that the wrapping exceptions are kept
                if (!nested && !trimmed.startsWith(CoreConstants.SUPPRESSED)) {
                    causes++;
                }
                if (maxCauses > 0 && causes > maxCauses) {
                    builder.append(SEPARATOR).append("[... more causes omitted]");
                    return builder.toString();
                }
                // squeezed if too long (table borders and padding), then cut
                builder.append(SEPARATOR).append(CompactSettings.truncateSqueezed(trimmed, maxMessage));
                messageLength = AiText.squeezeIfLonger(trimmed, maxMessage).length();
                messageCut = maxMessage > 0 && messageLength > maxMessage;
            } else if (!messageCut) {
                // continuation of a multi-line exception message, squeezed like the first line once the message gets too long
                String part = maxMessage > 0 && messageLength + 1 + trimmed.length() > maxMessage ? AiText.squeeze(trimmed) : trimmed;
                if (maxMessage > 0 && messageLength + 1 + part.length() > maxMessage) {
                    builder.append(' ').append(AiText.cut(part, Math.max(0, maxMessage - messageLength - 1))).append("...[truncated]");
                    messageCut = true;
                } else {
                    builder.append(' ').append(part);
                    messageLength += 1 + part.length();
                }
            }
        }
        appendOmitted(builder, omittedFrames);
        return builder.toString();
    }

    /** The frame without logback's trailing <code>[N skipped]</code> note (and the whitespace before it). */
    static String withoutSkippedNote(String frame) {
        if (!frame.endsWith(SKIPPED_SUFFIX)) {
            return frame;
        }
        int digitsEnd = frame.length() - SKIPPED_SUFFIX.length();
        int open = digitsEnd;
        while (open > 0 && frame.charAt(open - 1) >= '0' && frame.charAt(open - 1) <= '9') {
            open--;
        }
        if (open == digitsEnd || open == 0 || frame.charAt(open - 1) != '[') {
            return frame;
        }
        int end = open - 1;
        while (end > 0 && Character.isWhitespace(frame.charAt(end - 1))) {
            end--;
        }
        return frame.substring(0, end);
    }

    private static boolean isExceptionHeader(String line) {
        return line.startsWith(CoreConstants.WRAPPED_BY) || line.startsWith(CoreConstants.SUPPRESSED) || line.startsWith(CoreConstants.CAUSED_BY);
    }

    /** Whether the class of the frame is in an excluded package: at the start of its name, or after a class loader or module name. */
    private boolean isExcluded(String frame) {
        if (excludedPackages.isEmpty()) {
            return false;
        }
        String name = frame.substring(AT.length(), frame.indexOf('('));
        for (String excluded : excludedPackages) {
            if (name.startsWith(excluded) || name.contains("/" + excluded)) {
                return true;
            }
        }
        return false;
    }

    private static boolean isLogbackMarker(String line) {
        return (line.startsWith("[") && line.endsWith(" skipped]")) || (line.startsWith("... ") && line.endsWith(" omitted"));
    }

    private static void appendOmitted(StringBuilder builder, int omittedFrames) {
        if (omittedFrames > 0) {
            builder.append(SEPARATOR).append("[... ").append(omittedFrames).append(" frames omitted]");
        }
    }
}
