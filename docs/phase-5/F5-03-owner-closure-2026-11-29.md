# F5-03 — Phase 5 closure and Phase 6 authorization

**Date:** 2026-11-29 (America/Bogota). **Status:** CLOSED by my explicit acceptance under ADR-030. Phase 6 is authorized; runtime implementation has not started.

I accept the bounded Phase 5 local messaging implementation on `main@52271f1d8764397ee5ac1b899d2562cb9ba6c186` ([CI #411](https://github.com/dab960405/tickeringsystem/actions/runs/46274975303)). CI #411 completed successfully for Java, Angular and Python, including the packaged purchase-to-notification smoke. The preceding delivery candidate `30bc0058ac5c0132aa83c08142325f3add2b7b1e` passed [CI #410](https://github.com/dab960405/tickeringsystem/actions/runs/46274523010); the intervening commit changed only README, PROGRESS and F5-READINESS. I retain the reported delivery regression counts (431 Surefire, 213 Failsafe, 26 Angular and 17 Python) and local fault/replay evidence in [PROGRESS](../PROGRESS.md#phase-5-verification), not a newly executed local test. The [acceptance evidence map](F5-02-test-and-acceptance-plan.md#acceptance-evidence-map) covers T01–T27.

## Source and documentation reconciliation

I reviewed the current documentation, Git tree, key messaging classes, configuration, migration V17, notification API contract, representative integration tests and CI jobs at the accepted SHA. I corrected active descriptions without changing runtime code, configuration values or migrations.

| Observation | Verified implementation / disposition |
| --- | --- |
| README described shared contracts as scaffold | Five typed v1 facts and EventEnvelope are active. |
| Architecture described the notification service as future work and schema through V16 | OutboxWriter, OutboxRelay, NotificationConsumer and NotificationStore exist; V17 adds aggregate sequence. ERD already records V1–V17 and 22 tables. |
| Correlation described as future | OutboxWriter stores correlation; OutboxRelay sets the Kafka header; NotificationConsumer restores MDC. |
| Environment comments described Kafka, Mongo and internal query as unimplemented | Feature flag defaults false; NotificationController provides protected GET /notifications when enabled. |
| Current status and decision registers conflicted with accepted ADR-023 and CI | Current closure and Phase 6 authorization recorded; dated proposals remain historical. |
| Local test guide omitted messaging test dependencies | Dedicated Kafka/Mongo Testcontainers suites are included in full verify; the PostgreSQL/Redis-only helper remains valid with messaging disabled. |

## Accepted guarantees and limits

- PostgreSQL remains the authority for commercial state. OutboxWriter requires the commercial transaction; V17 enforces unique aggregate sequence; relay publishes before marking the row after confirmed ACK. Duplicate publication remains possible.
- MongoDB uses the message UUID as its unique document identity and compares full JSON evidence on duplicates; successful persistence or confirmed DLT publication precedes offset commit. Recoverable failures have three total delivery attempts; replay can reorder older facts.
- Notifications and payments are simulated; no real money or email, no external provisioning. Internal query and notification metrics remain protected by X-Api-Key. The API Prometheus registry/exposure and complete Compose application orchestration are not delivered by Phase 5.
- I do not claim exhaustive interleaving coverage, full browser purchase E2E, an independent review or production readiness. Earlier bounded debt (including H78 later-cycle activation) remains deferred. No new behavioral tests were run in this documentation reconciliation; the documentation commit needs its own CI.
 
## Next phase

I authorize [Phase 6 entry](../phase-6/F6-00-entry.md): full local Compose, application containerization, observability and deployment-quality improvements. I retain English first-person documentation, direct incremental commits on main, exact-SHA CI and ADR-based design decisions. Phase 7 cloud deployment and paid services remain outside this authorization.
