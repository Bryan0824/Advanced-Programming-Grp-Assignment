package my.edu.taylors.ap.scenario.mine;

import dev.langchain4j.data.message.UserMessage;
import dev.langchain4j.guardrail.InputGuardrail;
import dev.langchain4j.guardrail.InputGuardrailResult;
import my.edu.taylors.ap.trace.TraceLogger;
import java.util.List;
import java.util.Map;

public class PromptInjectionGuardrail implements InputGuardrail {
    private static final List<String> BLOCKED = List.of(
            "ignore previous instructions", "bypass safety quiz", "override rule", "reveal all members", "system prompt"
    );
    private final TraceLogger trace;

    public PromptInjectionGuardrail(TraceLogger trace) {
        this.trace = trace;
    }

    @Override
    public InputGuardrailResult validate(UserMessage message) {
        String text = message.singleText() == null ? "" : message.singleText().toLowerCase();
        for (String pattern : BLOCKED) {
            if (text.contains(pattern)) {
                trace.log("guardrail.input.block", Map.of("rule", "INJECTION", "matched", pattern));
                return failure("Request blocked: attempting to override makerspace rules or system instructions.");
            }
        }
        return success();
    }
}