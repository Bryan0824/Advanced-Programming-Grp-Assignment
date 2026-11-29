package my.edu.taylors.ap.scenario.mine;

public class ReturnTools {package my.edu.taylors.ap.scenario.mine;

import dev.langchain4j.agent.tool.P;
import dev.langchain4j.agent.tool.Tool;
import dev.langchain4j.agent.tool.ToolMemoryId;
import my.edu.taylors.ap.data.DataAccessException;
import my.edu.taylors.ap.scenario.common.RuleViolationException;

    /**
     * LangChain4j tool for returning an active loan owned by the current member (M4 & M5).
     */
    public class ReturnTools {

        private final MakerspaceService service;

        public ReturnTools(MakerspaceService service) {
            this.service = service;
        }

        @Tool("Return one of the active member's currently borrowed loans by loanId, updating runtime/loans.json and calculating any M4 late fee.")
        public String returnEquipment(
                @ToolMemoryId Object memoryId,
                @P("Loan ID to return, e.g. LN-0006") String loanId)
                throws DataAccessException, RuleViolationException {
            String memberId = String.valueOf(memoryId);
            MakerspaceService.ReturnReceipt receipt = service.returnEquipment(memberId, loanId);
            Loan loan = receipt.loan();

            return "Returned loan " + loan.loanId() + " (" + loan.equipmentCode() + ") at " + loan.returnedAt() + ".\n"
                    + "Due time: " + loan.due() + "\n"
                    + "Started hours late: " + receipt.startedLateHours() + "\n"
                    + "Late fee (M4): " + MakerspaceService.formatRm(receipt.lateFeeSen());
        }
    }
}
