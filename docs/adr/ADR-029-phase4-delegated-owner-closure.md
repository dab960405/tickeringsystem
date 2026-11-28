# ADR-029 — One-time owner-delegated Phase 4 closure gate exception

- **Status:** ACCEPTED by delegated project-owner authority, 2026-11-28 (America/Bogota); closure itself conditional on integration and CI.
- **Scope:** Phase 4 only. Independent Tech Lead verdict **NOT OBTAINED**.
- **Related:** ADR-016/018/019/022/027/028; [F4-05](../phase-4/F4-05-closure-review.md), [F4-07](../phase-4/F4-07-delegated-owner-closure-2026-11-28.md), [PR #7](https://github.com/dab960405/tickeringsystem/pull/7), [issue #6](https://github.com/dab960405/tickeringsystem/issues/6).

## Context and authority

After an explicit choice between ordinary independent review and exceptional owner-delegated closure (option B), the owner answered "te autorizo". The previous request explicitly described a new governance ADR, resolution of residual decisions, CI validation, PR integration and formal Phase 4 closure. This grants delegated owner authority for those steps, not proof of independent review and not Phase 5 implementation authority. ADR-027 remains a Phase 3-only exception.

## Alternatives and decision

1. Retain independent review as a hard gate: best separation of duties but blocks closure while no independent reviewer is available.
2. **One-time owner-delegated exception (selected):** transparently accept the review gap and documented scope risks, preserve the technical baseline, require exact-SHA CI and record a separate final closure in issue #6.
3. Developer self-approval masquerading as an independent Tech Lead: rejected.

## Scope dispositions

- **ADR-022/H84-01:** accept the minimum SIMULATED provider contract: immutable semantic reference/digest, HTTP 409 for conflicting evidence, early refund NO_OP, only a distinct valid signed event permits reevaluation. No real settlement, timestamp-based replay prevention or automatic reconciler.
- **ADR-028/AUD-05:** accept only the four named read/coordination paths and the event-specific PE serialization lock in APPLY, no arbitrary cross-module writes or broad coupling exemption. Preserve E -> PE -> J -> XA ordering, implicit FK lock controls, physical transactions, fencing, append-only evidence and after-commit Redis behavior. Reopen for new cross-module accesses, lock or FK changes.
- **H78/AUD-12:** the detailed original 03-E criterion is unavailable; no assertion of historical compliance beyond observed evidence. As an explicit owner-delegated scope decision, this Phase 4 portfolio release includes production initial-cycle registration, job replacement/recovery, monotonic participation fencing, and persistent multi-cycle capability with fixture-tested cross-cycle idempotence. Production subsequent-cycle activation is deferred; no public/admin API, scheduler or invented trigger. This accepts the missing-requirement risk and changes the closure scope explicitly rather than silently declaring the original requirement met. If recovered requirements conflict, reopen H78 and approve eligibility, authority, locking and tests before implementation; do not silently carry it into Kafka.
- **H75–H84:** accept developer-tested mechanisms and documented scope dispositions for this release only. Original severities unavailable and not invented. No proof of all interleavings, financial correctness outside simulated provider, production security certification, or full paid-order browser E2E.
- **Independent review:** NOT OBTAINED; owner accepts this one-time procedural variance, not technical approval by a third party. Reopen any reproducible defect or contradictory recovered requirement.

## Evidence and gates

Exact final technical/documentation candidate [8b76415](https://github.com/dab960405/tickeringsystem/commit/8b764158e25e9ee524e903d797abc09be8403e92), [CI #373](https://github.com/dab960405/tickeringsystem/actions/runs/46198544677) SUCCESS: 410 API unit tests, 199 integrations, OperationWorkerIT 17/17, OrderPaymentFlowIT 37/37, zero failures/errors/skips; Maven clean verify, coverage and Spotless green; Angular and Python successful. Three RED/GREEN corrections plus concurrent-cycle regression are recorded in F4-05. Sources in ADR-028 include PostgreSQL 17 locking/isolation/SELECT, Spring 6.2 propagation, Kleppmann fencing and Amazon Builders' Library idempotency. External mechanism documentation does not itself approve business scope.

No new production changes or reduced tests authorized by this ADR. Require green CI for the delegated documentation SHA, integrate PR #7 without rewriting history, verify resulting main SHA and its CI, then record formal closure **CLOSED BY OWNER-DELEGATED EXCEPTION** in issue #6. Keep issue open until those gates pass; close the independent-review request with an accurate reason rather than a fictitious approval. Failure stops closure.

## Consequences

F4 remains OPEN until the recorded integration/CI gates complete. F5 implementation (Kafka/outbox/Mongo notification functionality) remains NOT AUTHORIZED and blocked until separate owner authorization and applicable design approval. No precedent for future gate waivers.
