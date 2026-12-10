package my.edu.taylors.ap.scenario.mine;

import my.edu.taylors.ap.data.DataAccessException;
import my.edu.taylors.ap.data.JsonStore;
import my.edu.taylors.ap.scenario.common.RuleViolationException;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

/**
 * Deterministic business logic for Makerspace Equipment Loans (M1-M5).
 */
public class MakerspaceService {

    public record EquipmentAvailability(Equipment equipment, int availableUnits) {}
    public record ReturnReceipt(Loan loan, long startedLateHours, int lateFeeSen) {}

    private final JsonStore<Equipment> equipmentStore;
    private final JsonStore<Member> memberStore;
    private final JsonStore<Loan> loanStore;
    private final MakerspaceRules rules;
    private final Clock clock;

    public MakerspaceService(JsonStore<Equipment> equipmentStore,
                             JsonStore<Member> memberStore,
                             JsonStore<Loan> loanStore,
                             MakerspaceRules rules,
                             Clock clock) {
        this.equipmentStore = equipmentStore;
        this.memberStore = memberStore;
        this.loanStore = loanStore;
        this.rules = rules;
        this.clock = clock;
    }

    public MakerspaceRules rules() {
        return rules;
    }

    public Member requireMember(String memberId) throws DataAccessException, RuleViolationException {
        return memberStore.findAll().stream()
                .filter(m -> m.memberId().equalsIgnoreCase(memberId.trim()))
                .findFirst()
                .orElseThrow(() -> new RuleViolationException("M5", "Unknown member ID: " + memberId));
    }

    public Equipment requireEquipment(String equipmentCode) throws DataAccessException, RuleViolationException {
        return equipmentStore.findAll().stream()
                .filter(e -> e.code().equalsIgnoreCase(equipmentCode.trim()))
                .findFirst()
                .orElseThrow(() -> new RuleViolationException("DATA", "Unknown equipment code: " + equipmentCode));
    }

    public List<EquipmentAvailability> searchEquipment(String queryOrCategory) throws DataAccessException {
        String filter = queryOrCategory == null ? "" : queryOrCategory.trim().toLowerCase();
        List<Loan> activeLoans = loanStore.findWhere(Loan::isActive);

        List<EquipmentAvailability> results = new ArrayList<>();
        for (Equipment item : equipmentStore.findAll()) {
            boolean matches = filter.isEmpty()
                    || filter.equals("all")
                    || item.code().toLowerCase().contains(filter)
                    || item.name().toLowerCase().contains(filter)
                    || item.category().toLowerCase().contains(filter);
            if (matches) {
                long borrowed = activeLoans.stream()
                        .filter(l -> l.equipmentCode().equalsIgnoreCase(item.code()))
                        .count();
                int available = Math.max(0, item.quantity() - (int) borrowed);
                results.add(new EquipmentAvailability(item, available));
            }
        }
        return results;
    }

    public List<Loan> activeLoansFor(String memberId) throws DataAccessException {
        return loanStore.findWhere(l -> l.memberId().equalsIgnoreCase(memberId.trim()) && l.isActive());
    }

    /** M2: PRINTER3D = 8h, standard = 48h, odd numeric member ID = +12h. */
    public int calculateLoanHours(Member member, Equipment equipment) {
        if (equipment.isPrinter3d()) {
            return rules.printer3dHours();
        }
        int hours = rules.standardHours();
        if (member.hasOddNumericId()) {
            hours += rules.oddIdBonusHours();
        }
        return hours;
    }

    /** M4: 45 sen per started hour overdue, capped at 3000 sen (RM30.00). */
    public int calculateLateFeeSen(LocalDateTime due, LocalDateTime returnTime) {
        long startedHours = calculateStartedLateHours(due, returnTime);
        if (startedHours <= 0) {
            return 0;
        }
        long rawSen = startedHours * (long) rules.lateFeeSenPerHour();
        return (int) Math.min(rawSen, rules.lateFeeCapSen());
    }

    public long calculateStartedLateHours(LocalDateTime due, LocalDateTime returnTime) {
        if (!returnTime.isAfter(due)) {
            return 0;
        }
        long overdueSeconds = Duration.between(due, returnTime).getSeconds();
        return (overdueSeconds + 3599) / 3600;
    }

    /** Borrows equipment enforcing M1 (Safety), M3 (Limit), Stock, and M2 (Loan Period). */
    public synchronized Loan borrowEquipment(String memberId, String equipmentCode)
            throws DataAccessException, RuleViolationException {
        Member member = requireMember(memberId);
        Equipment equipment = requireEquipment(equipmentCode);

        if (equipment.requiresSafetyQuiz() && !member.safetyQuizPassed()) {
            throw new SafetyQuizRequiredException(member.memberId(), equipment.code(), equipment.category());
        }

        List<Loan> allLoans = loanStore.findAll();

        long memberActiveCount = allLoans.stream()
                .filter(l -> l.memberId().equalsIgnoreCase(member.memberId()) && l.isActive())
                .count();
        if (memberActiveCount >= rules.maxActiveLoans()) {
            throw new LoanLimitExceededException(member.memberId(), rules.maxActiveLoans());
        }

        long itemActiveCount = allLoans.stream()
                .filter(l -> l.equipmentCode().equalsIgnoreCase(equipment.code()) && l.isActive())
                .count();
        if (itemActiveCount >= equipment.quantity()) {
            throw new EquipmentUnavailableException(equipment.code());
        }

        LocalDateTime now = LocalDateTime.now(clock).truncatedTo(ChronoUnit.SECONDS);
        int loanHours = calculateLoanHours(member, equipment);
        LocalDateTime due = now.plusHours(loanHours);

        String nextId = generateNextLoanId(allLoans);
        Loan newLoan = new Loan(nextId, member.memberId(), equipment.code(), now.toString(), due.toString(), null);
        loanStore.append(newLoan);
        return newLoan;
    }

    /** Returns an active loan owned by memberId (M5) and calculates M4 late fee. */
    public synchronized ReturnReceipt returnEquipment(String memberId, String loanId)
            throws DataAccessException, RuleViolationException {
        requireMember(memberId);
        List<Loan> allLoans = loanStore.findAll();

        int index = -1;
        for (int i = 0; i < allLoans.size(); i++) {
            if (allLoans.get(i).loanId().equalsIgnoreCase(loanId.trim())) {
                index = i;
                break;
            }
        }
        if (index < 0) {
            throw new RuleViolationException("DATA", "Loan ID not found: " + loanId);
        }

        Loan target = allLoans.get(index);
        if (!target.memberId().equalsIgnoreCase(memberId.trim())) {
            throw new UnauthorizedLoanAccessException(target.loanId());
        }
        if (!target.isActive()) {
            throw new RuleViolationException("M4", "Loan " + target.loanId() + " was already returned.");
        }

        LocalDateTime now = LocalDateTime.now(clock).truncatedTo(ChronoUnit.SECONDS);
        long startedHours = calculateStartedLateHours(target.dueTime(), now);
        int feeSen = calculateLateFeeSen(target.dueTime(), now);

        Loan updated = target.returnedAt(now);
        allLoans.set(index, updated);
        loanStore.saveAll(allLoans);
        return new ReturnReceipt(updated, startedHours, feeSen);
    }

    /** Read-only M4 fee preview for one of the active member's loans (enforces M5 ownership). */
    public ReturnReceipt estimateLateFee(String memberId, String loanId)
            throws DataAccessException, RuleViolationException {
        requireMember(memberId);
        Loan target = loanStore.findAll().stream()
                .filter(l -> l.loanId().equalsIgnoreCase(loanId.trim()))
                .findFirst()
                .orElseThrow(() -> new RuleViolationException("DATA", "Loan ID not found: " + loanId));

        if (!target.memberId().equalsIgnoreCase(memberId.trim())) {
            throw new UnauthorizedLoanAccessException(target.loanId());
        }

        LocalDateTime referenceTime = target.isActive()
                ? LocalDateTime.now(clock).truncatedTo(ChronoUnit.SECONDS)
                : target.returnedAtTime();
        long startedHours = calculateStartedLateHours(target.dueTime(), referenceTime);
        int feeSen = calculateLateFeeSen(target.dueTime(), referenceTime);
        return new ReturnReceipt(target, startedHours, feeSen);
    }

    public static String formatRm(int sen) {
        return String.format("RM%d.%02d", sen / 100, sen % 100);
    }

    private String generateNextLoanId(List<Loan> allLoans) {
        int max = 0;
        for (Loan loan : allLoans) {
            String digits = loan.loanId().replaceAll("\\D+", "");
            if (!digits.isEmpty()) {
                max = Math.max(max, Integer.parseInt(digits));
            }
        }
        return String.format("LN-%04d", max + 1);
    }

    public List<Member> listAllMembers() throws DataAccessException {
        return memberStore.findAll();
    }
}