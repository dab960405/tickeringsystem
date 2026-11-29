# ADR-023 — Transactional outbox and idempotent local notifications

**Accepted for implementation on 2026-11-29.** The owner authorized Phase 5 on the integrated baseline `e30e32a480498a591fa2d83d81f44877ad775f1d`. Each increment goes directly to main with matching CI. I subsequently accepted the delivery evidence and closed Phase 5 on `main@52271f1d8764397ee5ac1b899d2562cb9ba6c186` ([CI #411](https://github.com/dab960405/tickeringsystem/actions/runs/46274975303)). See [F5-03](../phase-5/F5-03-owner-closure-2026-11-29.md). The dated checkpoints below retain their original status and evidence; they do not override the current closure record.

## Decision

- Share five typed v1 facts. The envelope identifies the individual message. Its data identifies the business aggregate and exactly one recipient. Store the entire envelope with the business transition in PostgreSQL. Preserve the original correlation on retry. Use a technical correlation for background work.
- Serialize writers under the aggregate's commercial lock. Assign a persistent ordering value inside that lock. A bounded, single-row relay transaction skips locked rows and filters out successors with pending predecessors. Use the aggregate UUID as the Kafka key. Confirm the send before marking a row published. An uncertain send leaves the row pending and can yield a duplicate.
- Emit reservation expiration only when the expiration survives the transaction. On event cancellation, snapshot distinct recipients before mutation: organizer, owners of active holds or pending orders, and buyers with valid tickets. Each receives one EventCancelled fact. Actual order cancellations and reservation expirations also emit their respective facts.
- Use three local partitions per business topic and matching dead-letter topic. Acknowledge after a journaled Mongo insert or verification of an identical existing envelope. Conflicting evidence goes to the dead-letter topic. Recoverable failures get three total attempts. Commit the offset after confirmed dead-letter publication. Replay can deliver older facts after newer ones.
- Keep the query internal, bound to loopback and authenticated by a server-side API key. SENT represents a simulated delivery. The service owns Mongo and has no PostgreSQL dependency.
- The local notification image and restricted Prometheus endpoint belong to Phase 5. Deployment orchestration and dashboards belong to Phase 6.

[Design and contract](../phase-5/F5-01-technical-design.md) · [Acceptance matrix](../phase-5/F5-02-test-and-acceptance-plan.md)

## Historical proposal (2026-11-14)

I prepared this proposal to study reliable asynchronous delivery using the transactional outbox pattern, Kafka and MongoDB. I have not yet accepted the design or implemented Phase 5.

- **Status:** PROPOSED — NOT ACCEPTED and NOT IMPLEMENTED.
- **Date:** 2026-11-14
- **Phase:** 5 **DESIGN ONLY**, execution BLOCKED.
- **Historical baseline:** `dev@73eb12d307af696533ba182574d7f9f54ab2ec42`.
- **Preconditions:** Phase 3 and 4 closures are recorded (ADR-027/029). Phase 5 design acceptance and start authorization remain pending in my decision record; this proposal grants neither.

## Context

The original specification asks for Transactional Outbox, Kafka KRaft, MongoDB notifications, manual acknowledgements, three delivery attempts, DLT, idempotency and local-first learning. Flyway V10 already created `outbox_events` as a **scaffold**. The aim is to demonstrate real delivery guarantees without enterprise or banking architecture.

## Options

1. **Direct Kafka publish inside the commercial transaction:** rejected; PostgreSQL commit and broker send can diverge.
2. **Simple outbox relay using `FOR UPDATE SKIP LOCKED`:** provisionally recommended for a local portfolio broker. One row per bounded transaction; send with ACK and timeout while holding a row lock; mark `published_at` after ACK and commit. Kafka may receive duplicate data if PostgreSQL rolls back after ACK.
3. **Outbox claim/lease with additive Flyway V17, publishing outside DB transaction:** more scalable; adds persistent states, recovery and fencing, requires approved migration and lock audit. Not justified without reproducing limitations of option 2.
4. **CDC/Debezium or distributed two-phase commit:** out of scope/overengineered.

## Proposed direction, not implementation permission

Reuse V10 unchanged. In a **future authorized Phase 5**:
- Write outbox evidence inside the same PostgreSQL transaction as the commercial transition.
- Relay at approximately 1-second polling cadence using SKIP LOCKED, avoid publishing an event while an older event for the same aggregate remains pending, sort by `created_at,id`, use `aggregateId` as Kafka key, send complete JSON and mark published only after broker ACK.
- Promise at-least-once delivery; Mongo consumer enforces UNIQUE `eventId`.
- Use Spring Kafka `@KafkaListener` with auto-commit disabled, acknowledge **after** durable Mongo persistence, configure `DefaultErrorHandler` for **initial delivery plus two retries** (three total attempts) and dead-letter topic `<topic>.DLT`, ensuring DLT confirmation before committing offsets.
- Keep notifications and payment simulation local. Internal read API uses an API key and must not expose that key to the browser.

**Cost:** Docker Compose local, no AWS or paid services.

## Risks requiring a design verdict

- The simple relay holds a PostgreSQL transaction during Kafka send (bounded to ~2 seconds per message), potentially consuming connection pool resources when Kafka is unavailable. Bound concurrency and test it before approval.
- Kafka/Mongo are not one transaction; duplicates are possible and must be harmless.
- Insertion `clock_timestamp()` plus UUID tie-break makes SELECT deterministic, **not** automatically ordered by commit across concurrent producers. Prove real ordering or consider an approved V17 sequencing design.
- DLT may require manual replay after long Mongo outages.
- EventCancelled fanout to organizer/buyers needs precise eligibility rules, bounded work and recipient approval.
- Define full evidence equality/digest for same eventId with contradictory payload, not merely matching type and recipient.
- Resolve the phrase "three retries" versus **three total deliveries** in the original requirement and draft design before implementation.

## Consequences and gate

This ADR changes **no service, migration or public API** during Phase 3/4 remediation. The proposed components and test matrix are in [F5-01](../phase-5/F5-01-technical-design.md) and [F5-02](../phase-5/F5-02-test-and-acceptance-plan.md).

**Approve separately before implementation:** outbox relay transaction strategy, recipient/fanout semantics, V1 event envelope, retry/DLT policy, read API security, cross-aggregate ordering criteria and correlation propagation. If testing invalidates short relay transactions or ordering, reopen the design.

## Technical references

- [PostgreSQL 17 SELECT FOR UPDATE SKIP LOCKED](https://www.postgresql.org/docs/17/sql-select.html).
- [Spring Kafka 3.3 — KafkaTemplate](https://docs.spring.io/spring-kafka/reference/3.3/kafka/sending-messages.html), [manual acknowledgement](https://docs.spring.io/spring-kafka/reference/3.3/kafka/receiving-messages/message-listener-container.html), [error handling and DLT](https://docs.spring.io/spring-kafka/reference/3.3/kafka/annotation-error-handling.html).
- [Spring Data MongoDB — indexes](https://docs.spring.io/spring-data/mongodb/reference/mongodb/mapping/mapping-index-management.html).
- [Transactional Outbox pattern](https://microservices.io/patterns/data/transactional-outbox.html) (design pattern, not an official standard).

**Phase 5 remains BLOCKED.** Do not implement writers, producers, consumers, retries or Mongo persistence under this ADR.
