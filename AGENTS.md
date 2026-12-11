# PayLink Agent Rules

These rules apply to **every AI agent** working in this repository. Follow them on every task, before making assumptions or changes.

## Source of Truth

- **Project brief**: `Project Context/PayLink Year Work Project - Student Brief.md` (and corresponding PDF)
- **Phase 1 task distribution**: `Project Context/PayLink_Phase1_Task_Assignment.md` (and corresponding PDF)
- The digitized Markdown files in `Project Context/` and original PDFs are the authoritative source.

## Mandatory Agent Operating Rules

1. **Log prompts and AI work in `docs/prompt-log.md`**.  
   Every meaningful AI-assisted step must be recorded using the brief's table format:
   `Date | Author | Stage | Tool and model | Prompt | Summary of answer | Verdict (accepted, fixed, rejected) and why`.
   Be honest. Wrong or rejected AI output must be logged with the reason.

2. **Ask when anything is ambiguous**.  
   Do not guess on requirements, scope, naming, tech stack, diagram conventions, file layout, ownership, or acceptance criteria. Ask a clear question before proceeding when a decision could affect deliverables, grading, or other team members' work.

3. **Do not invent requirements or facts**.  
   Stay faithful to the project brief and task distribution. If you propose an assumption, label it explicitly as an assumption and get confirmation.

4. **Preserve traceability**.  
   When creating artifacts, make them easy to map back to the brief: requirement IDs (FR/NFR), section 2.5 states, hard cases #1-#8, module names, and Phase 1 deliverables.

5. **Respect team ownership**.  
   Use the authoritative task distribution and current team decisions to identify the owner of each deliverable. Do not silently change another member's owned work. Coordinate cross-cutting changes (requirements format, diagram naming, prompt log entries) with affected teammates.

6. **No destructive or hidden changes**.  
   Do not delete or overwrite unfamiliar work without checking. Keep changes reviewable and explain what was changed.

7. **Keep the Phase 2 delivery tracker current**.
   When AI-assisted development changes a deliverable, its status, evidence, owner, or blocker, update `Project Context/PayLink_Phase2_Member_Checklists_and_Final_Acceptance.md` before finishing. Refresh its status snapshot date after checking the repository and any relevant pull request or CI state. Cite evidence; distinguish unmerged pull-request work from work on `main`; identify the blocked item, reason, and dependency owner (or say ownership is unassigned). Update the affected member, missing-work, and final-acceptance checklists. Preserve requirement IDs and brief criteria, do not invent ownership or requirements, and keep schedule dates/deadlines out of the tracker. Log meaningful AI-assisted edits in `docs/prompt-log.md`.

## Rules from Project Brief (Section 5: Using AI)

These are project rules from the PayLink brief and must always be followed:

- Use AI at every stage: requirements, diagrams, code, tests, refactoring, pipeline files and ADRs. You are graded on your judgement of the output, not on the output itself.
- Write structured prompts: role, context, constraints, output format, and an example when useful.
- Keep the prompt log in `/docs/prompt-log.md` using the table format from the brief. Be honest: rejected answers earn marks when you explain why.
- You must understand every line you commit. Name the AI tool in the commit message when AI wrote more than half of a change.
- Another teammate reviews every pull request before merge. Run and test AI code before you trust it.
- Never paste passwords, real personal data or other teams' code into an AI tool.
- Copying another team's work, or not being able to explain your own code at the discussion, is academic misconduct, whatever your log says.

## Rules from Project Brief (Section 7: Rules)

- **Teams**: register through the form in section 1. Changes to the team need instructor approval before Phase 2.
- **Roles rotate between phases**: requirements and product lead, quality and DevOps lead, architecture lead. Your report names who led what.
- **Repository**: one private GitHub repository; add the instructor and TAs; main branch protected; work through pull requests and issues.
- **Late work**: minus 10% of that phase's points for each day late, up to 3 days; after that the phase gets zero.
- **Questions**: ask in the lab or on the course page; do not share code between teams.

## Phase 1 Constraints (Deadline: Wednesday 25 November, 30 points)

Phase 1 deliverables:

1. **Requirements pack** (`PDF + /docs/requirements.md`): problem summary in our own words; stakeholders; at least 25 user stories with acceptance criteria written as given/when/then; at least 6 measurable non-functional requirements; priorities (Must, Should, Could); ambiguity/AI-question decisions.
2. **Design pack** (`/docs/design/`, source files, not screenshots): use-case diagram; domain class diagram; sequence diagrams for "pay a bill" and "refund a failed payment"; state diagram of the payment (section 2.5); ER diagram of the database. Use PlantUML or Mermaid, generated by prompts and then corrected by you.
3. **DevOps foundation**: repository with protected main branch and PR rules; Dockerfile and docker compose starting an empty app and DB; GitHub Actions workflow that builds, lints and runs at least one test on every push.
4. **Prompt log**: at least 5 entries, including 2 where the first AI answer was wrong and you improved the prompt.

**Phase 1 done when**: a teammate can clone the repository, run `docker compose up`, see the application start, and see a green pipeline on the `phase-1` tag.

## Team Ownership

- Each team member should work on the deliverables assigned to them in the authoritative task distribution or the current team schedule.
- Check ownership before editing another member's deliverable. Coordinate shared files and cross-cutting decisions with the affected members.
- Roles and ownership may change between phases; use the current phase's assignment rather than assuming prior-phase ownership still applies.

## Key Project Facts Agents Must Not Drift From

- **Domain**: PayLink is a bill-payment and wallet backend in Egypt (like Fawry/Vodafone Cash).
- **Payment states (section 2.5)**: Initiated, FundsHeld, SentToBiller, Completed, Failed, Unknown, Rejected, Refunded. Completed, Rejected, Refunded are final. Unknown is never refunded automatically.
- **Hard cases**: 8 cases in section 2.7 - each becomes at least one automated test in Phase 2.
- **Money**: exact decimal types, never floating point. Balances are computed from ledger entries; never overwrite a balance directly.
- **Idempotency**: same idempotency key returns the original result; one payment, one charge.
- **Tech stack**: decided by the whole team before implementation starts; not owned by any single member. Do not pick a stack unilaterally.
- **Diagrams**: PlantUML or Mermaid, generated by prompts and then corrected by you; source files, not screenshots.

## Ambiguities / Confirm Before Acting

Before producing Phase 1 artifacts, confirm these with the user/team when relevant:

- Team member names/IDs for prompt log `Author` field.
- Final tech stack decision (whole team).
- Whether NetCo batch is in scope for Phase 1 stories/design.
- Repository/layout conventions for `/docs/design/`, `/docs/adr/`, diagram source format.
- Current member ownership when assignments or team decisions have changed.
- Exact AI tool/model name to record in prompt log for this environment.
