package my.edu.taylors.ap.scenario.mine;

import dev.langchain4j.data.message.UserMessage;
import dev.langchain4j.guardrail.InputGuardrail;
import dev.langchain4j.guardrail.InputGuardrailResult;
import my.edu.taylors.ap.trace.TraceLogger;
import java.util.Map;

public class LengthInputGuardrail implements InputGuardrail {
    private static final int MAX_CHARS = 1000;
    private final TraceLogger trace;

    public LengthInputGuardrail(TraceLogger trace) {
        this.trace = trace;
    }

    @Override
    public InputGuardrailResult validate(UserMessage message) {
        String text = message.singleText() == null ? "" : message.singleText();
        if (text.length() > MAX_CHARS) {
            trace.log("guardrail.input.block", Map.of("rule", "LENGTH", "chars", text.length()));
            return failure("Message too long (" + text.length() + " chars). Maximum is " + MAX_CHARS + ".");
        }
        return success();
    }
}