# F4-07 — Phase 4 closure and residual risk acceptance

I closed Phase 4 after integrating the verified candidate and confirming CI on main. This record explains the scope I accepted and the functionality I deferred.

> Phase 4 closed on 2026-11-28 under ADR-029; [issue #6](https://github.com/dab960405/tickeringsystem/issues/6#issuecomment-7247643023), [CI #376](https://github.com/dab960405/tickeringsystem/actions/runs/46202313027) on `main@7933874e1ded881ef3e9e1b5962a72689eab54d5`. No independent review was performed. Phase 5 remains unauthorized.

- **Date:** 2026-11-28 (America/Bogota).
- **Status:** CLOSED — all ADR-029 integration and CI gates satisfied on 2026-11-28.
- **Independent review:** NOT OBTAINED; explicit one-time governance variance.
- **Scope:** Phase 4 only; Phase 5 is not authorized.

## A. Identification and analysis

Issue #6 and PR #7. Phase 3 was closed by ADR-027. During Phase 4 closure, I reproduced three defects: stale provider-event replay, nonmonotonic fencing tokens and blocking CLAIM. I corrected each defect and retained the RED/GREEN regression evidence (CI #359/#361, #363/#365 and #369/#371). I addressed the historical approval gate and the missing detailed H78 criterion through the recorded scope and risk decision. No original H75–H84 severity is invented.

## B. Decisions and accepted scope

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
| Independent review | NOT OBTAINED; recorded risk exception | ADR-029 |

## C. Verification and completed closure conditions

[CI #373](https://github.com/dab960405/tickeringsystem/actions/runs/46198544677) at [8b76415](https://github.com/dab960405/tickeringsystem/commit/8b764158e25e9ee524e903d797abc09be8403e92) was successful across Java, Angular and Python; 410 API units, 199 integrations, 17 OperationWorkerIT, 37 OrderPaymentFlowIT, zero failures/errors/skips, coverage checks and Spotless green. Previous RED/GREEN #359/#361, #363/#365 and #369/#371 retained. No fresh local Docker or full purchase browser E2E claimed. No production code, API, dependency or migration changed by this closure decision.

1. I verified successful CI at the closure documentation SHA (CI #375).
2. I integrated PR #7 into `main` without rewriting history.
3. I verified the resulting `main` SHA and CI #376.
4. I recorded formal closure in issue #6 under ADR-029 without claiming independent approval.

All gates completed: CI #375 green on be79e4f, PR #7 merged, Phase 4 closed on 2026-11-28 under ADR-029; [issue #6](https://github.com/dab960405/tickeringsystem/issues/6#issuecomment-7247643023), [CI #376](https://github.com/dab960405/tickeringsystem/actions/runs/46202313027) on `main@7933874e1ded881ef3e9e1b5962a72689eab54d5`. No independent review was performed. Phase 5 remains unauthorized. Issue #6 is the authoritative closure record. I must record a separate Phase 5 design and start decision.
