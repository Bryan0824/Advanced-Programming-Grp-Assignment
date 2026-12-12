package my.edu.taylors.ap.scenario.mine;

import dev.langchain4j.model.output.structured.Description;

public record LoanRequest(
        @Description("Action to perform: BORROW or RETURN") String action,
        @Description("Equipment ID, e.g. EQ-LAS-01 or EQ-3DP-01; empty if returning by loanId") String equipmentId,
        @Description("Loan ID if returning, e.g. LN-0001; empty if borrowing") String loanId,
        @Description("Brief project note or reason") String note
) {}