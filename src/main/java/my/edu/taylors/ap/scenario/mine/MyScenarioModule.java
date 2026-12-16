package my.edu.taylors.ap.scenario.mine;

import dev.langchain4j.guardrail.InputGuardrail;
import dev.langchain4j.guardrail.OutputGuardrail;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.service.AiServices;
import my.edu.taylors.ap.config.GroupProfile;
import my.edu.taylors.ap.config.Scenario;
import my.edu.taylors.ap.data.DataAccessException;
import my.edu.taylors.ap.data.JsonStore;
import my.edu.taylors.ap.guardrail.ScopeInputGuardrail;
import my.edu.taylors.ap.scenario.common.RuleViolationException;
import my.edu.taylors.ap.scenario.common.ScenarioModule;
import my.edu.taylors.ap.scenario.common.StructuredResult;
import my.edu.taylors.ap.trace.TraceLogger;

import java.nio.file.Path;
import java.time.Clock;
import java.util.List;

/**
 * Group 2 (ITS66704-G02-U4VV) Makerspace Equipment Loans scenario wiring.
 */
public class MyScenarioModule implements ScenarioModule {

    private final GroupProfile profile;
    private final Path dataDir;
    private final Path runtimeDir;
    private final ChatModel model;
    private final TraceLogger trace;
    private final Clock clock;

    private final MakerspaceService service;
    private final EquipmentTools equipmentTools;
    private final BorrowTools borrowTools;
    private final MemberTools memberTools;
    private final ReturnTools returnTools;
    private final LoanStatusTools loanStatusTools;
    private final FeeTools feeTools;

    public MyScenarioModule(GroupProfile profile, Path dataDir, Path runtimeDir, ChatModel model,
                            TraceLogger trace, Clock clock) throws DataAccessException {
        this.profile = profile;
        this.dataDir = dataDir;
        this.runtimeDir = runtimeDir;
        this.model = model;
        this.trace = trace;
        this.clock = clock;

        JsonStore<Equipment> equipmentStore = JsonStore.of(dataDir.resolve("equipment.json"), Equipment.class);
        JsonStore<Member> memberStore = JsonStore.of(dataDir.resolve("members.json"), Member.class);
        JsonStore<Loan> loanStore = JsonStore.seeded(
                dataDir.resolve("loans.json"),
                runtimeDir.resolve("loans.json"),
                Loan.class
        );

        MakerspaceRules rules = MakerspaceRules.fromProfile(profile);
        this.service = new MakerspaceService(equipmentStore, memberStore, loanStore, rules, clock);

        this.equipmentTools = new EquipmentTools(service);
        this.borrowTools = new BorrowTools(service);
        this.memberTools = new MemberTools(service);
        this.returnTools = new ReturnTools(service);
        this.loanStatusTools = new LoanStatusTools(service);
        this.feeTools = new FeeTools(service);
    }

    public MakerspaceService service() {
        return service;
    }

    @Override
    public Scenario scenario() {
        return profile.scenario();
    }

    @Override
    public List<Object> tools() {
        return List.of(
                equipmentTools,
                borrowTools,
                memberTools,
                returnTools,
                loanStatusTools,
                feeTools
        );
    }

    @Override
    public List<InputGuardrail> inputGuardrails() {
        return List.of(
                new ScopeInputGuardrail(trace),
                new CrossMemberInputGuardrail(trace),
                new RuleBypassInputGuardrail(trace)
        );
    }

    @Override
    public List<OutputGuardrail> outputGuardrails() {
        return List.of(new MyOutputGuardrail(trace));
    }

    @Override
    public String structuredActionLabel() {
        return "Check loan request";
    }

    @Override
    public String defaultUserId() {
        return "MKR-0113";
    }

    @Override
    public List<Path> dataFiles() {
        return List.of(
                runtimeDir.resolve("loans.json"),
                dataDir.resolve("equipment.json"),
                dataDir.resolve("members.json")
        );
    }

    @Override
    public StructuredResult runStructured(String userId, String userText) throws RuleViolationException {
        LoanRequestExtractor extractor = AiServices.create(LoanRequestExtractor.class, model);
        LoanRequest req = extractor.extract(userText);
        if (req == null || req.action() == null || req.action().isBlank()) {
            throw new RuleViolationException("INVALID_REQUEST",
                    "Could not extract a valid BORROW or RETURN request.");
        }

        String action = req.action().trim().toUpperCase();
        String equipmentId = req.equipmentId() == null ? "" : req.equipmentId().trim();
        String loanId = req.loanId() == null ? "" : req.loanId().trim();
        String normalizedInput = userText == null ? "" : userText.toUpperCase();

        if (!action.equals("BORROW") && !action.equals("RETURN")) {
            throw new RuleViolationException("INVALID_REQUEST",
                    "Action must be BORROW or RETURN.");
        }
        if (action.equals("BORROW")
                && (equipmentId.isEmpty() || !normalizedInput.contains(equipmentId.toUpperCase()))) {
            throw new RuleViolationException("INVALID_REQUEST",
                    "Please include an exact equipment ID (e.g. EQ-LAS-01) to borrow.");
        }
        if (action.equals("RETURN")
                && (loanId.isEmpty() || !normalizedInput.contains(loanId.toUpperCase()))) {
            throw new RuleViolationException("INVALID_REQUEST",
                    "Please include an exact loan ID (e.g. LN-0001) to return.");
        }

        try {
            service.requireMember(userId);
            if (action.equals("BORROW")) {
                service.requireEquipment(equipmentId);
            }
        } catch (DataAccessException e) {
            throw new RuleViolationException("DATA_ERROR", "Could not read Makerspace data: " + e.getMessage());
        }

        String summary = "Member: " + userId
                + "\nAction: " + action
                + "\nEquipment ID: " + (equipmentId.isEmpty() ? "-" : equipmentId)
                + "\nLoan ID: " + (loanId.isEmpty() ? "-" : loanId)
                + "\nNote: " + (req.note() == null || req.note().isBlank() ? "-" : req.note());

        final String finalEquipmentId = equipmentId;
        final String finalLoanId = loanId;
        if (action.equals("RETURN")) {
            return new StructuredResult(summary,
                    () -> service.returnEquipment(userId, finalLoanId).toString());
        }
        return new StructuredResult(summary,
                () -> service.borrowEquipment(userId, finalEquipmentId).toString());
    }
}
