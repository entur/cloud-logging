package no.entur.logging.cloud.logback.logstash.test.ai;

import ch.qos.logback.core.Context;
import ch.qos.logback.core.PropertyDefinerBase;

/**
 * The AI files without pid and extension, for <code>logback-ai.xml</code>: <code>entur.logging.ai.file</code>, a property of the logger
 * context or else the JVM system property, or <code>entur-logging-ai</code> in the temp directory if it is not set or empty, as for the
 * summary file (see {@link AiLoggingControl#aiFile()}).
 */
public class AiFilePropertyDefiner extends PropertyDefinerBase {

    @Override
    public String getPropertyValue() {
        Context context = getContext();
        String file = context == null ? null : context.getProperty(AiLoggingControl.AI_FILE_PROPERTY);
        return file != null && !file.isEmpty() ? file : AiLoggingControl.aiFile();
    }
}
