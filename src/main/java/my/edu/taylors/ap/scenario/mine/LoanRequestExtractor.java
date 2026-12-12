package my.edu.taylors.ap.scenario.mine;

import dev.langchain4j.service.SystemMessage;
import dev.langchain4j.service.UserMessage;

public interface LoanRequestExtractor {
    @SystemMessage("""
            Extract a structured Makerspace equipment loan or return request from the user's message.
            Set action to BORROW or RETURN. Use exact equipmentId (e.g. EQ-LAS-01) or loanId (e.g. LN-0001) when present.
            """)
    LoanRequest extract(@UserMessage String userText);
}