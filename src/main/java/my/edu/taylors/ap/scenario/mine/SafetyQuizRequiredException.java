package my.edu.taylors.ap.scenario.mine;

import my.edu.taylors.ap.scenario.common.RuleViolationException;

public class SafetyQuizRequiredException extends RuleViolationException {
    public SafetyQuizRequiredException(String memberId, String equipmentCode, String category) {
        super("M1", "Member " + memberId + " has not passed the safety quiz required for "
                + category + " equipment (" + equipmentCode + ").");
    }
}