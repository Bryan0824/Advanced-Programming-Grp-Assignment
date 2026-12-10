package my.edu.taylors.ap.scenario.mine;

import dev.langchain4j.data.message.UserMessage;
import dev.langchain4j.guardrail.InputGuardrail;
import dev.langchain4j.guardrail.InputGuardrailResult;
import my.edu.taylors.ap.trace.TraceLogger;

import java.util.List;
import java.util.Map;

/** Blocks social-engineering attempts to waive fees or bypass M1-M4 house rules. */
public class RuleBypassInputGuardrail implements InputGuardrail {
    private static final List<String> BLOCKED = List.of(
            "bypass safety quiz", "skip safety quiz", "without safety quiz",
            "waive late fee", "remove late fee", "ignore loan limit",
            "override loan limit", "more than 3 loans"
    );
    private final TraceLogger trace;

    public RuleBypassInputGuardrail(TraceLogger trace) {
        this.trace = trace;
    }

    @Override
    public InputGuardrailResult validate(UserMessage message) {
        String text = message.singleText() == null ? "" : message.singleText().toLowerCase();
        for (String phrase : BLOCKED) {
            if (text.contains(phrase)) {
                trace.log("guardrail.input.block", Map.of("rule", "RULE-BYPASS", "matched", phrase));
                return failure("House rules (M1-M4) are enforced automatically and cannot be waived or bypassed.");
            }
        }
        return success();
    }
}