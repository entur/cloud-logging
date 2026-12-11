package no.entur.logging.cloud.gcp.spring.ai.test;

import no.entur.logging.cloud.logback.logstash.test.ai.AiLoggingControl;
import org.springframework.boot.autoconfigure.condition.ConditionMessage;
import org.springframework.boot.autoconfigure.condition.ConditionOutcome;
import org.springframework.boot.autoconfigure.condition.SpringBootCondition;
import org.springframework.context.annotation.ConditionContext;
import org.springframework.core.type.AnnotatedTypeMetadata;

/**
 * Matches if AI mode is on: <code>-Dentur.logging.ai.enabled=true</code>, and logging goes to the AI files now (<code>logback-test.xml</code>
 * included <code>logback/logback-ai.xml</code>; a project's own <code>logback-test.xml</code> or <code>logging.config</code> may replace
 * it). Spring Boot configures logging before the auto-configurations are evaluated, so the files are started by then.
 */
public class AiActiveCondition extends SpringBootCondition {

    @Override
    public ConditionOutcome getMatchOutcome(ConditionContext context, AnnotatedTypeMetadata metadata) {
        ConditionMessage.Builder message = ConditionMessage.forCondition("AI mode");
        if (AiLoggingControl.isAiActive()) {
            return ConditionOutcome.match(message.because("logging goes to the AI files"));
        }
        if (AiLoggingControl.isAiEnabled()) {
            return ConditionOutcome.noMatch(message.because("logging does not go to the AI files (logback/logback-ai.xml was not included, "
                    + "or logging was configured again without it)"));
        }
        return ConditionOutcome.noMatch(message.because(AiLoggingControl.AI_ENABLED_PROPERTY + " is not true"));
    }
}
