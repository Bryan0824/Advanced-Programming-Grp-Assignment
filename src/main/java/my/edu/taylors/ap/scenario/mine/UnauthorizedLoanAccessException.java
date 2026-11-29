package my.edu.taylors.ap.scenario.mine;

import my.edu.taylors.ap.scenario.common.RuleViolationException;

public class UnauthorizedLoanAccessException extends RuleViolationException {
    public UnauthorizedLoanAccessException(String loanId) {
        super("M5", "Loan " + loanId + " does not belong to the active member.");
    }
}