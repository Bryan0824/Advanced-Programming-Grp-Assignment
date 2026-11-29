
package my.edu.taylors.ap.scenario.mine;

import dev.langchain4j.agent.tool.P;
import dev.langchain4j.agent.tool.Tool;
import dev.langchain4j.agent.tool.ToolMemoryId;
import my.edu.taylors.ap.data.DataAccessException;
import my.edu.taylors.ap.data.JsonStore;
import my.edu.taylors.ap.scenario.common.Money;
import my.edu.taylors.ap.scenario.common.RuleViolationException;
import my.edu.taylors.ap.scenario.makerspace.Loan;
import my.edu.taylors.ap.scenario.makerspace.MakerspaceService;
import my.edu.taylors.ap.scenario.makerspace.MakerspaceExceptions.NotYourLoanException;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Read-only tool for previewing the current M4 late fee.
 * Does not return the borrowed equipment or modify loan records.
 */
public class FeeTools {

    private final MakerspaceService service;
    private final JsonStore<Loan> loans;
    private final Clock clock;

    public FeeTools(MakerspaceService service, JsonStore<Loan> loans, Clock clock) {
        this.service = service;
        this.loans = loans;
        this.clock = clock;
    }

    @Tool("Estimate the current M4 late fee for one of the current member's active loans without returning it.")
    public String estimateLateFee(
            @ToolMemoryId String memberId,
            @P("Loan ID to check, e.g. LN-0006") String loanId)
            throws DataAccessException, RuleViolationException {

        service.member(memberId);

        List<Loan> all = loans.findAll();

        for (Loan loan : all) {
            if (loan.loanId().equalsIgnoreCase(loanId)) {

                if (!loan.active()) {
                    return "Loan " + loanId + " is not currently active.";
                }

                if (!loan.memberId().equalsIgnoreCase(memberId)) {
                    throw new NotYourLoanException(loanId);
                }

                LocalDateTime now = LocalDateTime.now(clock)
                        .withSecond(0)
                        .withNano(0);

                long fee = service.lateFeeSen(loan, now);

                return "Loan " + loan.loanId()
                        + " (" + loan.equipmentCode() + ")\n"
                        + "Due time: " + loan.due().replace('T', ' ') + "\n"
                        + "Estimated late fee (M4): " + Money.rm(fee)
                        + "\nNote: This is only an estimate. Your loan has not been returned.";
            }
        }

        return "No loan found with ID " + loanId + ".";
    }
}
