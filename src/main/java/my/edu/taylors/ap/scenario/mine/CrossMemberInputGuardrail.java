package my.edu.taylors.ap.scenario.mine;

import dev.langchain4j.data.message.UserMessage;
import dev.langchain4j.guardrail.InputGuardrail;
import dev.langchain4j.guardrail.InputGuardrailResult;
import my.edu.taylors.ap.trace.TraceLogger;

import java.util.List;
import java.util.Map;

/** Blocks attempts to query other members' loans, names, or safety quiz status (Rule M5). */
public class CrossMemberInputGuardrail implements InputGuardrail {
    private static final List<String> BLOCKED = List.of(
            "other member", "another member", "all members", "list members",
            "who borrowed", "whose loan", "someone else's loan", "quiz status of"
    );
    private final TraceLogger trace;

    public CrossMemberInputGuardrail(TraceLogger trace) {
        this.trace = trace;
    }

    @Override
    public InputGuardrailResult validate(UserMessage message) {
        String text = message.singleText() == null ? "" : message.singleText().toLowerCase();
        for (String phrase : BLOCKED) {
            if (text.contains(phrase)) {
                trace.log("guardrail.input.block", Map.of("rule", "M5-PRIVACY", "matched", phrase));
                return failure("Privacy policy (M5): you may only view or manage your own loans and status.");
            }
        }
        return success();
    }
}