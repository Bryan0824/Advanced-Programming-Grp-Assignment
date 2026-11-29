package my.edu.taylors.ap.scenario.mine;

import java.time.LocalDateTime;

public record Loan(
        String loanId,
        String memberId,
        String equipmentCode,
        String start,
        String due,
        String returnedAt
) {
    public boolean isActive() {
        return returnedAt == null || returnedAt.isBlank();
    }

    public LocalDateTime startTime() {
        return LocalDateTime.parse(start);
    }

    public LocalDateTime dueTime() {
        return LocalDateTime.parse(due);
    }

    public LocalDateTime returnedAtTime() {
        return isActive() ? null : LocalDateTime.parse(returnedAt);
    }

    public Loan returnedAt(LocalDateTime timestamp) {
        return new Loan(loanId, memberId, equipmentCode, start, due, timestamp.toString());
    }
}