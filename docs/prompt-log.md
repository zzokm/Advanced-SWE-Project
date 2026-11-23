## How to log
1. Add one row per AI prompt at the **bottom** of the table (newest last).
2. Write the prompt in the structured format: Role, Context, Constraints, Output format, Example (if useful).
3. Use `<br>` for line breaks inside the Prompt cell so the table doesn't break.
4. Fill the Verdict honestly: **Accepted**, **Fixed** or **Rejected**, plus the reason.
5. If the first AI answer was wrong and you improved the prompt, add **(wrong first answer)** to the Verdict. We need at least 2 of these in Phase 1.
6. Never paste passwords, real personal data or other teams' code.

## Progress (Phase 1)
- Total entries: 1 / 5 minimum
- Wrong-first-answer entries: 0 / 2 minimum

## Log

| Date | Author | Stage | Tool and model | Prompt | Summary of answer | Verdict |
|---|---|---|---|---|---|---|
| 2026-11-23 | Yehia Elzokm | DevOps | Antigravity, Gemini 3.8 Flash | I need you to create a pr template and an issue template in their appropriate paths, make sure the templates are clear and enforced. | Created structured GitHub issue templates (bug report, feature request, task with blank issues disabled) and a comprehensive PR template with validation checklists. | Accepted |

| Date | Author | Stage | Tool and model | Prompt | Summary of answer | Verdict (accepted, fixed, rejected) and why |
|------|--------|-------|----------------|--------|-------------------|---------------------------------------------|
| 2026-11-23 | Joy | Phase 1 - Planning / Rules setup | opencode / big-pickle | Asked agent to read PayLink brief and Phase 1 task distribution, extract end-of-brief rules, create `agents/` rules, and plan Member B design-pack work; clarified B1-B4 scope, PlantUML, hexagonal modular monolith, source-only, no team stack decision. | Agent extracted PDFs, summarized brief/distribution, created `agents/rules.md`, initialized prompt log, identified ambiguities (B5 typo, ownership overlap, author/tool logging), and proposed design-pack plan. | Fixed: plan needed scope/ownership clarification and user decisions before implementation; user confirmed option (b), no B5, hexagonal style, PlantUML source-only. |
| 2026-11-23 | Joy | Phase 1 - Design pack (B1-B3, A4, D1-D3 drafts) | opencode / big-pickle | "Switched to build mode" and requested full design pack in `docs/design/` using PlantUML, hexagonal modular monolith, stack-agnostic, source-only; draft all required diagrams with Member B ownership noted. | Agent created `docs/design/` structure, B1 architecture doc, and PlantUML drafts for A4, B2, B3, D1, D2, D3 with README/index and ownership markers. | Accepted: draft artifacts created as requested; assigned owners (A/D) still need review before submission. |
| 2026-11-23 | Joy | Phase 1 - Design review/correction | opencode / big-pickle | Generate Member B domain/state diagrams and ensure consistency with brief section 2.5 and domain rules. | Initial AI-style draft risk: missing Wallet held balance/ledger source-of-truth in class diagram and risky Unknown->Refunded transition in state diagram. | Fixed: B2 explicitly models `Wallet.availableBalance()/heldBalance()` as ledger-computed and includes `LedgerEntry`/`Hold`; B3 models only section 2.5 transitions and adds note that `Unknown` cannot go directly to `Refunded` (must go via `Failed`). |
| 2026-11-23 | Joy | Phase 1 - B2/B1 design refinement | opencode / big-pickle | "Edit B2: reduce cross-module associations; use events/dashed dependencies where appropriate; apply DIP so modules talk through abstractions/limited contracts. Update B1 if necessary. What do you think before changing?" then "go ahead and edit it". | Agent proposed selective refactor: keep intra-module domain associations, replace cross-module concrete links with ports/interfaces, domain events, and ID references; updated B2 and added DIP/module-boundary rule in B1. | Accepted: B2 refactored to show ports/events and ID-based cross-module references; B1 section 7 updated with DIP/module-boundary rule. Any future request to re-edit this specific decision should be logged as rejected/changed per user instruction. |
| 2026-11-23 | Joy | Phase 1 - B4 user stories | opencode / big-pickle | "Make the B4 stuff" (FR-9 to FR-15) after design-pack creation. | Agent created `docs/requirements/B4-payment-integration-user-stories.md` with 7 Must stories, Given/When/Then acceptance criteria, and explicit hard-case links (#1-#4,#6,#8) plus section 2.5/2.6 traceability. | Accepted: draft B4 stories created for team review; verify final wording/priorities against compiled requirements pack. |
