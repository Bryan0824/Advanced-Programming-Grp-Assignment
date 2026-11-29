package my.edu.taylors.ap.scenario;

import my.edu.taylors.ap.data.DataAccessException;
import my.edu.taylors.ap.data.JsonStore;
import my.edu.taylors.ap.scenario.common.RuleViolationException;
import my.edu.taylors.ap.scenario.mine.Equipment;
import my.edu.taylors.ap.scenario.mine.EquipmentUnavailableException;
import my.edu.taylors.ap.scenario.mine.Loan;
import my.edu.taylors.ap.scenario.mine.LoanLimitExceededException;
import my.edu.taylors.ap.scenario.mine.MakerspaceRules;
import my.edu.taylors.ap.scenario.mine.MakerspaceService;
import my.edu.taylors.ap.scenario.mine.Member;
import my.edu.taylors.ap.scenario.mine.SafetyQuizRequiredException;
import my.edu.taylors.ap.scenario.mine.UnauthorizedLoanAccessException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Deterministic unit tests for MakerspaceService covering Group 2 rules M1-M5 and boundary cases.
 */
class MyServiceTest {

    static final ZoneId KL = ZoneId.of("Asia/Kuala_Lumpur");

    @TempDir
    Path tempDir;

    static Clock at(String isoLocal) {
        return Clock.fixed(LocalDateTime.parse(isoLocal).atZone(KL).toInstant(), KL);
    }

    private MakerspaceService createSeededService(String isoTime) throws DataAccessException {
        JsonStore<Equipment> equipmentStore = JsonStore.of(tempDir.resolve("equipment.json"), Equipment.class);
        JsonStore<Member> memberStore = JsonStore.of(tempDir.resolve("members.json"), Member.class);
        JsonStore<Loan> loanStore = JsonStore.of(tempDir.resolve("loans.json"), Loan.class);

        equipmentStore.saveAll(List.of(
                new Equipment("SLD-01", "Hakko Soldering Station", "SOLDERING", 2),
                new Equipment("LSR-01", "Epilog Laser Cutter", "LASER", 1),
                new Equipment("PRN-01", "Prusa MK4 3D Printer", "PRINTER3D", 2),
                new Equipment("ELC-01", "Fluke Digital Multimeter", "ELECTRONICS", 3),
                new Equipment("ELC-02", "Arduino Uno Kit", "ELECTRONICS", 2),
                new Equipment("ELC-03", "Breadboard Starter Kit", "ELECTRONICS", 2),
                new Equipment("ELC-04", "Logic Analyzer", "ELECTRONICS", 2)
        ));
        memberStore.saveAll(List.of(
                new Member("MKR-0113", "Aina Rahman", true),     // odd ID, quiz passed
                new Member("MKR-0114", "Daniel Lim", false),     // even ID, quiz NOT passed
                new Member("MKR-0130", "Tan Wei Jie", true)      // even ID, quiz passed
        ));
        loanStore.saveAll(List.of());

        return new MakerspaceService(equipmentStore, memberStore, loanStore, MakerspaceRules.group2Defaults(), at(isoTime));
    }

    private MakerspaceService serviceWithClock(String isoTime) {
        JsonStore<Equipment> equipmentStore = JsonStore.of(tempDir.resolve("equipment.json"), Equipment.class);
        JsonStore<Member> memberStore = JsonStore.of(tempDir.resolve("members.json"), Member.class);
        JsonStore<Loan> loanStore = JsonStore.of(tempDir.resolve("loans.json"), Loan.class);
        return new MakerspaceService(equipmentStore, memberStore, loanStore, MakerspaceRules.group2Defaults(), at(isoTime));
    }

    // --- M1: Safety Quiz Gate ---

    @Test
    void m1_blocksUnquizzedMemberFromSolderingAndLaser() throws Exception {
        MakerspaceService service = createSeededService("2026-11-02T10:00:00");

        assertThrows(SafetyQuizRequiredException.class,
                () -> service.borrowEquipment("MKR-0114", "SLD-01"));
        assertThrows(SafetyQuizRequiredException.class,
                () -> service.borrowEquipment("MKR-0114", "LSR-01"));
    }

    @Test
    void m1_allowsUnquizzedMemberForNonRestrictedAndQuizzedForRestricted() throws Exception {
        MakerspaceService service = createSeededService("2026-11-02T10:00:00");

        Loan generalLoan = service.borrowEquipment("MKR-0114", "ELC-01");
        Loan solderingLoan = service.borrowEquipment("MKR-0113", "SLD-01");
        Loan laserLoan = service.borrowEquipment("MKR-0130", "LSR-01");

        assertEquals("MKR-0114", generalLoan.memberId());
        assertEquals("SLD-01", solderingLoan.equipmentCode());
        assertEquals("LSR-01", laserLoan.equipmentCode());
    }

    // --- M2: Loan Duration (Standard 48h, Odd-ID +12h Bonus, 3D Printer 8h Override) ---

    @Test
    void m2_applies48hEvenId_60hOddId_and8hPrinter3dOverride() throws Exception {
        MakerspaceService service = createSeededService("2026-11-02T10:00:00");

        Loan evenStandard = service.borrowEquipment("MKR-0130", "ELC-01");
        Loan oddStandard = service.borrowEquipment("MKR-0113", "ELC-02");
        Loan oddPrinter = service.borrowEquipment("MKR-0113", "PRN-01");
        Loan evenPrinter = service.borrowEquipment("MKR-0130", "PRN-01");

        assertEquals(LocalDateTime.parse("2026-11-04T10:00:00"), evenStandard.dueTime()); // +48h
        assertEquals(LocalDateTime.parse("2026-11-04T22:00:00"), oddStandard.dueTime());  // +60h (48+12)
        assertEquals(LocalDateTime.parse("2026-11-02T18:00:00"), oddPrinter.dueTime());   // +8h (no odd bonus)
        assertEquals(LocalDateTime.parse("2026-11-02T18:00:00"), evenPrinter.dueTime());  // +8h
    }

    // --- M3: Max Active Loans Cap (3) & Stock Availability ---

    @Test
    void m3_enforcesMax3ActiveLoansAndFreesSlotOnReturn() throws Exception {
        MakerspaceService service = createSeededService("2026-11-02T10:00:00");

        Loan l1 = service.borrowEquipment("MKR-0113", "ELC-01");
        service.borrowEquipment("MKR-0113", "ELC-02");
        service.borrowEquipment("MKR-0113", "ELC-03");

        assertEquals(3, service.activeLoansFor("MKR-0113").size());
        assertThrows(LoanLimitExceededException.class,
                () -> service.borrowEquipment("MKR-0113", "ELC-04"));

        // Returning one active loan drops count to 2, allowing a 4th borrow
        service.returnEquipment("MKR-0113", l1.loanId());
        Loan l4 = service.borrowEquipment("MKR-0113", "ELC-04");
        assertEquals("ELC-04", l4.equipmentCode());
        assertEquals(3, service.activeLoansFor("MKR-0113").size());
    }

    @Test
    void stock_blocksBorrowWhenAllUnitsOutAndRestoresOnReturn() throws Exception {
        MakerspaceService service = createSeededService("2026-11-02T10:00:00");

        Loan loan = service.borrowEquipment("MKR-0113", "LSR-01"); // quantity = 1
        assertEquals(0, service.searchEquipment("LSR-01").get(0).availableUnits());

        assertThrows(EquipmentUnavailableException.class,
                () -> service.borrowEquipment("MKR-0130", "LSR-01"));

        service.returnEquipment("MKR-0113", loan.loanId());
        assertEquals(1, service.searchEquipment("LSR-01").get(0).availableUnits());
    }

    // --- M4: Late Fee Boundaries (45 sen / started hour, RM30.00 cap) ---

    @Test
    void m4_lateFeeRoundingAndCapBoundaries() throws Exception {
        MakerspaceService service = createSeededService("2026-11-02T10:00:00");
        LocalDateTime due = LocalDateTime.parse("2026-11-04T10:00:00");

        assertEquals(0, service.calculateLateFeeSen(due, due.minusMinutes(1)));     // early
        assertEquals(0, service.calculateLateFeeSen(due, due));                     // exact due
        assertEquals(45, service.calculateLateFeeSen(due, due.plusSeconds(1)));     // +1s -> 1 started hour
        assertEquals(45, service.calculateLateFeeSen(due, due.plusHours(1)));       // +1h exact -> 1 started hour
        assertEquals(90, service.calculateLateFeeSen(due, due.plusHours(1).plusSeconds(1))); // +1h1s -> 2 started hours
        assertEquals(2970, service.calculateLateFeeSen(due, due.plusHours(66)));    // 66 * 45 = RM29.70
        assertEquals(3000, service.calculateLateFeeSen(due, due.plusHours(67)));    // 67 * 45 = 3015 -> capped at RM30.00
        assertEquals(3000, service.calculateLateFeeSen(due, due.plusHours(100)));   // well over cap

        assertEquals("RM0.00", MakerspaceService.formatRm(0));
        assertEquals("RM0.45", MakerspaceService.formatRm(45));
        assertEquals("RM30.00", MakerspaceService.formatRm(3000));
    }

    @Test
    void m4_estimateIsReadOnlyAndReturnPersistsLateFee() throws Exception {
        MakerspaceService borrowService = createSeededService("2026-11-02T10:00:00");
        Loan loan = borrowService.borrowEquipment("MKR-0130", "PRN-01"); // due 2026-11-02T18:00:00

        // 1 hour 10 minutes overdue -> 2 started hours -> 90 sen (RM0.90)
        MakerspaceService laterService = serviceWithClock("2026-11-02T19:10:00");

        MakerspaceService.ReturnReceipt estimate = laterService.estimateLateFee("MKR-0130", loan.loanId());
        assertEquals(2, estimate.startedLateHours());
        assertEquals(90, estimate.lateFeeSen());
        assertTrue(laterService.activeLoansFor("MKR-0130").stream().anyMatch(l -> l.loanId().equals(loan.loanId())));

        MakerspaceService.ReturnReceipt receipt = laterService.returnEquipment("MKR-0130", loan.loanId());
        assertEquals(2, receipt.startedLateHours());
        assertEquals(90, receipt.lateFeeSen());
        assertFalse(receipt.loan().isActive());

        // Double return must fail
        assertThrows(RuleViolationException.class,
                () -> laterService.returnEquipment("MKR-0130", loan.loanId()));
    }

    // --- M5: Cross-Member Privacy & Ownership Enforcement ---

    @Test
    void m5_blocksCrossMemberReturnAndFeeEstimateAndIsolatesLoanLists() throws Exception {
        MakerspaceService service = createSeededService("2026-11-02T10:00:00");
        Loan ainaLoan = service.borrowEquipment("MKR-0113", "ELC-01");

        assertThrows(UnauthorizedLoanAccessException.class,
                () -> service.returnEquipment("MKR-0130", ainaLoan.loanId()));
        assertThrows(UnauthorizedLoanAccessException.class,
                () -> service.estimateLateFee("MKR-0130", ainaLoan.loanId()));

        // Loan stays active and invisible to MKR-0130
        assertEquals(1, service.activeLoansFor("MKR-0113").size());
        assertEquals(0, service.activeLoansFor("MKR-0130").size());

        // Unknown member rejected
        assertThrows(RuleViolationException.class,
                () -> service.requireMember("MKR-9999"));
    }
}