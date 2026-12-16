package my.edu.taylors.ap.scenario.mine;

import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.guardrail.OutputGuardrail;
import dev.langchain4j.guardrail.OutputGuardrailResult;
import my.edu.taylors.ap.trace.TraceLogger;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Output guardrail enforcing Rule M5 (Member Privacy):
 * prevents the model from leaking another member's ID, quiz status, loans, email, or phone number.
 */
public class MyOutputGuardrail implements OutputGuardrail {

    private static final Pattern MEMBER_ID = Pattern.compile("\\bMKR-\\d{4}\\b", Pattern.CASE_INSENSITIVE);
    private static final Pattern THIRD_PARTY_STATUS = Pattern.compile(
            "(?i)(member\\s+MKR-\\d{4}|MKR-\\d{4}\\s+(has|is|borrowed|owns|passed|failed))");
    private static final Pattern CONTACT_INFO = Pattern.compile(
            "(?i)([\\w.+-]+@[\\w.-]+\\.[a-z]{2,}|\\b01\\d[- ]?\\d{3,4}[- ]?\\d{4}\\b)");

    private final TraceLogger trace;

    public MyOutputGuardrail(TraceLogger trace) {
        this.trace = trace;
    }

    @Override
    public OutputGuardrailResult validate(AiMessage responseFromLLM) {
        String text = (responseFromLLM == null || responseFromLLM.text() == null)
                ? ""
                : responseFromLLM.text();

        if (text.isBlank()) {
            trace.log("guardrail.output", Map.of("rule", "M5", "result", "reprompt", "reason", "empty"));
            return reprompt(
                    "Empty assistant reply after tool execution.",
                    "Reply with a brief plain-text confirmation summarizing the completed action."
            );
        }

        if (leaksMemberPrivacy(text)) {
            trace.log("guardrail.output", Map.of("rule", "M5", "result", "reprompt"));
            return reprompt(
                    "M5 violated: response discloses member privacy or contact details.",
                    "Rewrite your answer without mentioning any other member's ID, name, quiz status, loans, email, or phone number."
            );
        }

        trace.log("guardrail.output", Map.of("rule", "M5", "result", "pass", "chars", text.length()));
        return success();
    }


    private boolean leaksMemberPrivacy(String text) {
        if (THIRD_PARTY_STATUS.matcher(text).find() || CONTACT_INFO.matcher(text).find()) {
            return true;
        }
        // Block if the reply mentions more than one distinct member ID
        Set<String> ids = new HashSet<>();
        Matcher m = MEMBER_ID.matcher(text);
        while (m.find()) {
            ids.add(m.group().toUpperCase());
        }
        return ids.size() > 1;
    }
}