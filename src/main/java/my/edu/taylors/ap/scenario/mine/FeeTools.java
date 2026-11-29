package my.edu.taylors.ap.scenario.mine;

import dev.langchain4j.agent.tool.P;
import dev.langchain4j.agent.tool.Tool;
import dev.langchain4j.agent.tool.ToolMemoryId;
import my.edu.taylors.ap.data.DataAccessException;
import my.edu.taylors.ap.scenario.common.RuleViolationException;

/**
 * LangChain4j read-only tool for previewing M4 late fees on one of the active member's loans.
 */
public class FeeTools {

    private final MakerspaceService service;

    public FeeTools(MakerspaceService service) {
        this.service = service;
    }

    @Tool("Estimate the current M4 late fee (45 sen per started hour overdue, capped at RM30.00) for one of the active member's loans without returning it.")
    public String estimateLateFee(
            @ToolMemoryId Object memoryId,
            @P("Loan ID to check, e.g. LN-0006") String loanId)
            throws DataAccessException, RuleViolationException {
        String memberId = String.valueOf(memoryId);
        MakerspaceService.ReturnReceipt estimate = service.estimateLateFee(memberId, loanId);
        Loan loan = estimate.loan();
        String status = loan.isActive() ? "Active" : "Already Returned (" + loan.returnedAt() + ")";

        return "Loan " + loan.loanId() + " (" + loan.equipmentCode() + ") — Status: " + status + "\n"
                + "Due time: " + loan.due() + "\n"
                + "Started hours overdue: " + estimate.startedLateHours() + "\n"
                + "Estimated late fee (M4): " + MakerspaceService.formatRm(estimate.lateFeeSen());
    }
}