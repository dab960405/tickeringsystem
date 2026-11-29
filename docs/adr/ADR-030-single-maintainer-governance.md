# ADR-030 — Project ownership and portfolio governance

I developed this project independently. I use this decision to define how I record technical choices, verification evidence and scope within the scope of an individual portfolio.

- **Status:** ACCEPTED, 2026-11-28.
- **Scope:** Documentation, authorship and project governance; no change to application behavior or phase-specific acceptance criteria.

## Context and purpose

Ticketing is my individual portfolio project. I own the repository and am responsible for its architecture, development, infrastructure, testing, documentation and technical decisions. Its purpose is to understand and demonstrate modern software engineering and DevOps technologies through a working local application, not to meet the operational, staffing or compliance requirements of a senior-level enterprise platform.

Earlier documents used separate approval roles and risk exceptions. No independent human review was performed for Phase 3 or 4. Git history, CI runs and issue/PR records preserve the original wording and evidence.

## Decision

I write the maintained documentation in my own first-person technical voice. The README does not require a personal introduction or an author label; repository history preserves attribution. No team, separate approval role or fictitious external sign-off is assumed. The explicit decision record, version-matched technical sources, regression tests and exact-SHA CI remain practical ways to demonstrate learning and correctness.

I maintain English as the documentation language (ADR-025) and keep `main` as the permanent branch, using temporary task branches under the original policy. On 2026-11-29 the owner superseded that branch policy for Phase 5: each increment is committed and verified directly on main. I extend that workflow to Phase 6 under [F5-03](../phase-5/F5-03-owner-closure-2026-11-29.md). I preserve existing contracts and migrations unless a documented reason and matching tests justify a change. I prefer framework-native solutions and add complexity only when it teaches a relevant concept or prevents a demonstrated defect.

## Consequences and current gates

A single-owner project cannot claim independent assurance. Green CI supports exercised scenarios, not production readiness. Use the risk-based audit and targeted acceptance tests; do not introduce infrastructure, compliance gates or distributed architecture simply to imitate an enterprise. The prior closure decisions remain in ADR-027/029 and issue #5/#6. I accepted ADR-023, closed Phase 5 and authorized Phase 6 on 2026-11-29; see [F5-03](../phase-5/F5-03-owner-closure-2026-11-29.md). No external payment, real email or paid cloud deployment is authorized by this ADR.
