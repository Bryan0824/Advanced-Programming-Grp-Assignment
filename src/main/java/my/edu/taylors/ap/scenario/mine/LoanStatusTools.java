package my.edu.taylors.ap.scenario.mine;

import dev.langchain4j.agent.tool.Tool;
import dev.langchain4j.agent.tool.ToolMemoryId;
import my.edu.taylors.ap.data.DataAccessException;
import my.edu.taylors.ap.scenario.common.RuleViolationException;

import java.util.List;

/**
 * LangChain4j tool listing only the active member's own unreturned loans (M5).
 */
public class LoanStatusTools {

    private final MakerspaceService service;

    public LoanStatusTools(MakerspaceService service) {
        this.service = service;
    }

    @Tool("List all currently active (unreturned) loans for the active member, including loan IDs, equipment codes, and due timestamps. Enforces M5 privacy.")
    public String myActiveLoans(@ToolMemoryId Object memoryId)
            throws DataAccessException, RuleViolationException {
        String memberId = String.valueOf(memoryId);
        Member member = service.requireMember(memberId);
        List<Loan> active = service.activeLoansFor(member.memberId());

        if (active.isEmpty()) {
            return member.memberId() + " currently has 0 active loans.";
        }
        StringBuilder sb = new StringBuilder("Active loans for " + member.memberId() + " (" + active.size() + " / " + service.rules().maxActiveLoans() + "):\n");
        for (Loan loan : active) {
            sb.append("- ").append(loan.loanId())
                    .append(" | Equipment: ").append(loan.equipmentCode())
                    .append(" | Borrowed: ").append(loan.start())
                    .append(" | Due: ").append(loan.due())
                    .append("\n");
        }
        return sb.toString().trim();
    }
}