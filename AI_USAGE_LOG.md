# AI Usage Log — Group 2 (ITS66704-G02-U4VV)

| Date | Member | AI Tool | Task / Prompt Summary | Files / Sections Affected | What Was Verified or Modified by Hand |
| 2026-11-28 | Bryan | Gemini | Check for valid  Group 2 house-rule boundary cases, ambiguities, persistence design, threat model, and UI rationale. |   cross-checked every JSON field against `equipment.json`, `members.json`, and `loans.json`. |
| 2026-11-29 | Bryan | Gemini | Drafted domain record boilerplate and custom checked exceptions for the Makerspace scenario. | `Equipment.java`, `Member.java`, `Loan.java`, `MakerspaceRules.java`, `SafetyQuizRequiredException.java`, `LoanLimitExceededException.java`, `EquipmentUnavailableException.java`, `UnauthorizedLoanAccessException.java` | Checked `JsonStore.java` and changed `Loan` timestamps to ISO-8601 `String` fields (no Gson `LocalDateTime` adapter), verified `"B"`, `"C"`, `"F"` keys in `HouseRules.java`, aligned `lateFeeCapSen` with A4, and verified compilation via Maven `test-compile`. |
| 2026-11-29 | Clarence Tiah Yu Jian | Gemini | Implemented MemberTools for active member profile and eligibility checks. | MemberTools.java | Verified @ToolMemoryId scopes output strictly to the logged-in member (M5) and displays M1-M3 status. |
| 2026-11-29 | Ershen | Gemini | Generated the MakerspaceService implementation for M1-M5 rules and EquipmentTools for equipment search and availability. | `MakerspaceService.java`, `EquipmentTools.java` | Reviewed the generated implementation against the existing Makerspace project structure and related classes. |

| 2026-11-29 | Horng Yi | Gemini | Implemented ReturnTools for equipment return and late-fee processing. | ReturnTools.java | Verified @ToolMemoryId scopes returns to the active member (M5)  |
