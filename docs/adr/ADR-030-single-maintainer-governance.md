# ADR-030 — Single-maintainer project governance

- **Status:** ACCEPTED, 2026-11-28.
- **Scope:** Documentation and operating governance; no change to functional requirements, public interfaces, migrations, dependencies or application behavior.

## Context

Ticketing is a portfolio project developed and maintained by one responsible person. Earlier documents used a multi-role approval workflow and accumulated superseding closure notes. That terminology did not represent separate people performing independent reviews. The prior F3/F4 closure records expressly state that no independent review was performed; the original records, Git history, CI and risk decisions remain traceable.

## Decision

Use **project maintainer** for the sole accountable person across design, development, testing, architecture decisions and release/phase acceptance. Retain external review as an optional quality improvement, not a fictional mandatory role. An independent source cross-check is a verification method, not independent human approval. Keep issue/PR/CI history intact; do not fabricate sign-offs or erase historical evidence. Label historical snapshots and update active status from immutable evidence. Preserve the English-only documentation policy (ADR-025).

## Alternatives and consequences

A multi-person approval process would add role separation but does not reflect this project's staffing. Self-verification is appropriate to this portfolio scope when risks are explicit, tests reproducible, and acceptance recorded; it is not equivalent to independent assurance. Continue version-matched source verification, RED/GREEN regressions, exact-SHA CI and scope control. Use temporary task branches and reviewed diffs; keep main as the sole permanent branch. Record any material risk, decision or scope change in the relevant ADR. Reopen a finding if contradictory evidence appears.

## Current baseline and phase gate

Phases 0–2 are closed. Phases 3 and 4 are closed by the sole project maintainer under the recorded governance exceptions ADR-027 and ADR-029; no independent review was performed. Phase 5 remains proposed, not implemented and not authorized. The latest verified phase-closure baseline is `main@7933874e1ded881ef3e9e1b5962a72689eab54d5`, [CI #376](https://github.com/dab960405/tickeringsystem/actions/runs/46202313027): 410 API unit tests, 199 integrations, 19 Angular tests and 14 Python tests; all three jobs successful. Phase 3 and 4 closure dispositions remain bounded by ADR-027/029. [Phase 4 final closure record](https://github.com/dab960405/tickeringsystem/issues/6#issuecomment-7247643023). ADR-023 remains a proposal. This change does not authorize Phase 5 or weaken prior acceptance tests.
