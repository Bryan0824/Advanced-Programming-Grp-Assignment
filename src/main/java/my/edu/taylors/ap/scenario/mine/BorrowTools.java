package my.edu.taylors.ap.scenario.mine;

import dev.langchain4j.agent.tool.P;
import dev.langchain4j.agent.tool.Tool;
import dev.langchain4j.agent.tool.ToolMemoryId;
import my.edu.taylors.ap.data.DataAccessException;
import my.edu.taylors.ap.scenario.common.RuleViolationException;

/**
 * LangChain4j tool for borrowing Makerspace equipment (enforces M1, M2, M3, and M5).
 */
public class BorrowTools {

    private final MakerspaceService service;

    public BorrowTools(MakerspaceService service) {
        this.service = service;
    }

    @Tool("Borrow a piece of Makerspace equipment by equipmentCode for the active member. Enforces M1 safety quiz, M2 loan duration, M3 active loan cap, stock availability, and M5 privacy.")
    public String borrowEquipment(@ToolMemoryId Object memoryId,
                                  @P("Equipment code to borrow, e.g. PRN-01 or SLD-01") String equipmentCode)
            throws DataAccessException, RuleViolationException {
        String memberId = String.valueOf(memoryId);
        Loan loan = service.borrowEquipment(memberId, equipmentCode);
        return "Loan approved: " + loan.loanId()
                + " | Member: " + loan.memberId()
                + " | Equipment: " + loan.equipmentCode()
                + " | Start: " + loan.start()
                + " | Due: " + loan.due();
    }
}