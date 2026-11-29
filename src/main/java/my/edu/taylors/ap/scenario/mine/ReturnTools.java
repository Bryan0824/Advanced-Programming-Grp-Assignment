package my.edu.taylors.ap.scenario.mine;

import dev.langchain4j.agent.tool.P;
import dev.langchain4j.agent.tool.Tool;
import dev.langchain4j.agent.tool.ToolMemoryId;
import my.edu.taylors.ap.data.DataAccessException;
import my.edu.taylors.ap.scenario.common.RuleViolationException;

public class ReturnTools {
    private final MakerspaceService service;

    public ReturnTools(MakerspaceService service) {
        this.service = service;
    }

    @Tool("Return an active loan by loanId and calculate late fee.")
    public String returnEquipment(@ToolMemoryId Object memoryId, @P("Loan ID") String loanId)
            throws DataAccessException, RuleViolationException {
        String memberId = String.valueOf(memoryId);
        MakerspaceService.ReturnReceipt receipt = service.returnEquipment(memberId, loanId);
        Loan loan = receipt.loan();
        return "Returned " + loan.loanId() + ". Fee: " + MakerspaceService.formatRm(receipt.lateFeeSen());
    }
}