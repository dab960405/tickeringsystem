# F4-07 — Owner-delegated Phase 4 closure decision

- **Date:** 2026-11-28 (America/Bogota).
- **Status:** OWNER-APPROVED CLOSURE CANDIDATE; formal closure conditional on exact-SHA CI and integration as defined by [ADR-029](../adr/ADR-029-phase4-delegated-owner-closure.md).
- **Independent Tech Lead verdict:** NOT OBTAINED; explicit one-time governance variance.
- **Scope:** Phase 4 only; Phase 5 is not authorized.

## A. Identification and analysis

Issue #6 and PR #7. Phase 3 was closed by ADR-027. Phase 4 has three reproduced and corrected defects (stale provider-event replay, nonmonotonic fencing, blocking CLAIM). The remaining barrier was independent acceptance and a missing original H78 activation criterion; owner explicitly selected the delegated closure route. No original H75–H84 severity is invented.

## B. Delegated dispositions

| Finding | Disposition for this release | Evidence |
| --- | --- | --- |
| H75/H83 | Accept tested global/implicit lock controls; reopen if lock/FK/flush changes or defects emerge | ADR-016, F4-03, EventGuardConcurrencyIT, new PE lock and CLAIM tests |
| H76 | Accept tested inventory T -> R and locked revalidation | ReservationConcurrencyIT 20/20, ReservationHttpConcurrencyIT 20/20 |
| H77 | Accept tested commercial units/generations | CommercialIssuanceIT 14/14, FlywayMigrationIT 3/3 |
| H78/AUD-12 | Explicitly accept initial-cycle production activation, technical recovery/replacement and cross-cycle fixture evidence; defer production later-cycle activation, original detailed criterion unavailable | ADR-018/028/029, OperationWorkerIT 17/17 |
| H79/H80 | Accept tested late capture and persistent identity/digest/idempotency | OrderPaymentFlowIT 37/37, OperationWorkerIT 17/17 |
| H81 | Accept tested Redis metadata cache hit/miss, TTL, live PostgreSQL inventory, projection, rate limits and outage policy | F4-05 and CI #373 |
| H82 | Accept tested transaction limits | OperationPropertiesTest and OperationWorkerIT |
| H84/H84-01 | Accept ADR-022 minimum simulated evidence contract | OrderPaymentFlowIT and event-scoped durable NO_OP/APPLIED recovery tests |
| AUD-05 | Accept only ADR-028 named queries and PE serialization lock | ADR-016/028, preserve physical transaction and fencing |
| Independent review | NOT OBTAINED; owner-delegated variance | ADR-029 |

## C. Verification and closure conditions

[CI #373](https://github.com/dab960405/tickeringsystem/actions/runs/46198544677) at [8b76415](https://github.com/dab960405/tickeringsystem/commit/8b764158e25e9ee524e903d797abc09be8403e92) was successful across Java, Angular and Python; 410 API units, 199 integrations, 17 OperationWorkerIT, 37 OrderPaymentFlowIT, zero failures/errors/skips, coverage checks and Spotless green. Previous RED/GREEN #359/#361, #363/#365 and #369/#371 retained. No fresh local Docker or full purchase browser E2E claimed. No production code, API, dependency or migration changed by this closure decision.

1. Verify successful CI at the new documentation SHA.
2. Integrate PR #7 on main without history rewriting, preserve all tested changes.
3. Verify exact resulting main SHA and green CI.
4. Record formal F4 closure in issue #6 under ADR-029, without claiming independent approval.

Until the gates complete F4 is OPEN; after successful gates the issue closure record is authoritative for the date/SHA/CI. Phase 5 requires separate authorization and its design acceptance; no Kafka work started.
