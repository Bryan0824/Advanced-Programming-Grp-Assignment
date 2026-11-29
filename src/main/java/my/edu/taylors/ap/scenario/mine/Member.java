package my.edu.taylors.ap.scenario.mine;

public record Member(
        String memberId,
        String name,
        boolean safetyQuizPassed
) {
    /** Strips prefix (e.g. "MKR-0113" -> 113) and checks if the numeric ID is odd (AMB-3). */
    public boolean hasOddNumericId() {
        String digits = memberId.replaceAll("\\D+", "");
        if (digits.isEmpty()) {
            return false;
        }
        return Integer.parseInt(digits) % 2 != 0;
    }
}