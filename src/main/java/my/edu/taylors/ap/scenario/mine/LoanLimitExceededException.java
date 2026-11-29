package my.edu.taylors.ap.scenario.mine;

import my.edu.taylors.ap.scenario.common.RuleViolationException;

public class LoanLimitExceededException extends RuleViolationException {
    public LoanLimitExceededException(String memberId, int maxActiveLoans) {
        super("M3", "Member " + memberId + " already holds the maximum of "
                + maxActiveLoans + " active loans.");
    }
}