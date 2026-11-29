# ADR-030 — Project ownership and portfolio governance

I developed this project independently. I use this decision to define how I record technical choices, verification evidence and scope without pretending to operate a multi-person engineering organization.

- **Status:** ACCEPTED, 2026-11-28.
- **Scope:** Documentation, authorship and project governance; no change to application behavior or phase-specific acceptance criteria.

## Context and purpose

Ticketing is my individual portfolio project. I own the repository and am responsible for its architecture, development, infrastructure, testing, documentation and technical decisions. Its purpose is to understand and demonstrate modern software engineering and DevOps technologies through a working local application, not to meet the operational, staffing or compliance requirements of a senior-level enterprise platform.

Earlier documents used separate approval roles and risk exceptions. No independent human review was performed for Phase 3 or 4. Historical Git history, CI runs and issue/PR records preserve the original wording and evidence.

## Decision

I write the maintained documentation in my own first-person technical voice. I identify myself once in the README rather than repeating an author label in every document. No team, separate approval role or fictitious external sign-off is assumed. The explicit decision record, version-matched technical sources, regression tests and exact-SHA CI remain practical ways to demonstrate learning and correctness.

Maintain English as the project documentation language (ADR-025). Keep main as the permanent branch and use temporary task branches. Preserve existing contracts and migrations; change them only with a documented reason and matching tests. Prefer simple framework-native solutions and scope features to local demonstrability. Add complexity only when it teaches a relevant concept or prevents a demonstrated functional defect.

## Consequences and current gates

A single-owner project cannot claim independent assurance. Green CI supports exercised scenarios, not production readiness. Use the risk-based audit and targeted acceptance tests; do not introduce infrastructure, compliance gates or distributed architecture simply to imitate an enterprise. The prior closure decisions remain in ADR-027/029 and issue #5/#6. I have not yet made the separate Phase 5 design and implementation decisions. No external payment, real email or paid cloud deployment is authorized by this ADR.
