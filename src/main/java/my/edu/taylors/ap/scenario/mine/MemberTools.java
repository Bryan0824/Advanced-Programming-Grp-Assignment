package my.edu.taylors.ap.scenario.mine;

import dev.langchain4j.agent.tool.Tool;
import dev.langchain4j.agent.tool.ToolMemoryId;
import my.edu.taylors.ap.data.DataAccessException;
import my.edu.taylors.ap.scenario.common.RuleViolationException;

/**
 * LangChain4j tool returning only the active member's own profile and loan eligibility (M5).
 */
public class MemberTools {

    private final MakerspaceService service;

    public MemberTools(MakerspaceService service) {
        this.service = service;
    }

    @Tool("Show the active member's own profile: safety quiz status (M1), odd/even loan period eligibility (M2), and active loan count (M3). Enforces M5 privacy.")
    public String myProfile(@ToolMemoryId Object memoryId)
            throws DataAccessException, RuleViolationException {
        String memberId = String.valueOf(memoryId);
        Member member = service.requireMember(memberId);
        int activeCount = service.activeLoansFor(member.memberId()).size();
        MakerspaceRules rules = service.rules();

        int standardHours = member.hasOddNumericId()
                ? rules.standardHours() + rules.oddIdBonusHours()
                : rules.standardHours();

        return "Member: " + member.memberId() + " (" + member.name() + ")\n"
                + "Safety Quiz (M1): " + (member.safetyQuizPassed() ? "Passed" : "Not Passed") + "\n"
                + "Standard Loan Period (M2): " + standardHours + " hours"
                + (member.hasOddNumericId() ? " (includes +12h odd-ID bonus; PRINTER3D always 8h)" : " (PRINTER3D always 8h)") + "\n"
                + "Active Loans (M3): " + activeCount + " / " + rules.maxActiveLoans();
    }
}