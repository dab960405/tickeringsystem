# Ticketing Platform

[![CI](https://github.com/dab960405/tickeringsystem/actions/workflows/ci.yml/badge.svg)](https://github.com/dab960405/tickeringsystem/actions/workflows/ci.yml)

Ticketing is a portfolio event-ticketing platform built on Java 21, Spring Boot 3.5, PostgreSQL 17 and Redis 7. It demonstrates modular domain design, role-based authentication, atomic inventory, time-limited reservations, idempotent orders, signed **simulated** payment callbacks, ticket issuance, durable operation recovery and controlled infrastructure degradation. An Angular 22 buyer interface and a Python localhost-only mock gateway provide a local demonstration.

> **Project status (2026-12-04):** I closed Phases 0–5 and authorized Phase 6. Phases 3 and 4 were closed under ADR-027 and ADR-029 without independent review. Phase 5 closure is recorded in [F5-03](docs/phase-5/F5-03-owner-closure-2026-11-29.md) on `main@52271f1d8764397ee5ac1b899d2562cb9ba6c186` ([CI #411](https://github.com/dab960405/tickeringsystem/actions/runs/46274975303)); all three CI jobs passed, including the packaged purchase-to-notification smoke. Phase 6 is in progress: I verified the [six-service Compose backend](docs/LOCAL_RUN.md#run-the-six-service-backend-with-compose) and dependency-specific health probes on `main@84561cfc5a08a0fb6d1d8ef91e6b38113ca01051` ([CI #415](https://github.com/dab960405/tickeringsystem/actions/runs/46285975086)). The API now supports [protected metrics scraping](docs/LOCAL_RUN.md#scrape-the-api-locally). The full profile includes a [local Prometheus collector](docs/LOCAL_RUN.md#inspect-prometheus). A [provisioned Grafana dashboard](docs/LOCAL_RUN.md#view-the-grafana-dashboard) shows availability and delivery counters. The [Kafka recovery check](docs/LOCAL_RUN.md#verify-purchase-recovery-during-a-kafka-outage) follows one order through an outage. The [store outage exercise](docs/LOCAL_RUN.md#verify-store-outages) covers Redis, PostgreSQL and MongoDB. Existing Kafka projects with history need the [volume upgrade procedure](docs/phase-6/F6-09-kafka-volume-upgrade.md) before container recreation. The [stack recreation exercise](docs/LOCAL_RUN.md#recreate-a-stack-with-pending-delivery) verifies retained data and relay recovery. The [release-candidate procedure](docs/LOCAL_RUN.md#verify-the-release-candidate-on-loopback) covers selective startup, image inspection and a paid purchase in Chrome. English is the maintained documentation language (ADR-025); `main` is the permanent branch. See [project ownership and governance](docs/adr/ADR-030-single-maintainer-governance.md).

## Documentation and verification

- [Portfolio engineering review and prioritized findings](docs/audit/PORTFOLIO-REVIEW-2026-11-28.md).
- [Documentation consistency audit](docs/audit/DOCUMENTATION-AUDIT-2026-11-28.md).
- [Historical engineering remediation report](docs/audit/MAIN-REMEDIATION-2026-11-21.md).
- [Project progress, verification history and open findings](docs/PROGRESS.md).
- [Architecture and module boundaries](docs/architecture.md), [Flyway-derived ERD](docs/erd.md), [decisions](docs/decisions.md) and [source-verification policy](docs/engineering-decision-verification.md).
- [Local run guide](docs/LOCAL_RUN.md), [HTTP example flow](docs/flow.http), [adversarial testing evidence](docs/ADVERSARIAL_TESTING.md).
- [Angular client](frontend/README.md) and [frontend verification](frontend/VERIFICATION.md).
- [Phase 3 dossier](docs/phase-3/F3-01-closure-review.md), [accepted ADR-024](docs/adr/ADR-024-event-cancellation-transactional-exception.md), and [closure record #5](https://github.com/dab960405/tickeringsystem/issues/5).
- [Phase 4 dossier](docs/phase-4/F4-05-closure-review.md), [accepted ADR-022](docs/adr/ADR-022-simulated-refund-evidence-contract.md), and [closure record #6](https://github.com/dab960405/tickeringsystem/issues/6).
- [Phase 6 technical checkpoint](docs/audit/PHASE-6-CHECKPOINT-2026-11-29.md).
- [Phase 5 closure](docs/phase-5/F5-03-owner-closure-2026-11-29.md), [implementation plan](docs/phase-5/F5-00-plan-and-local-validation.md) and [Phase 6 entry](docs/phase-6/F6-00-entry.md).

## Architecture

| Module | Responsibility | Status |
| --- | --- | --- |
| `ticketing-api` | Modular Spring Boot REST API: authentication, events, venues, inventory, reservations, orders, simulated payments, recoverable operations and tickets | Active |
| `common-events` | Shared, typed `EventEnvelope` contract | Active: five typed v1 notification facts |
| `notification-service` | Independent Kafka consumer and MongoDB query service | Simulated delivery with manual offsets and a protected internal query |
| `frontend` | Angular 22 standalone buyer SPA: catalog, registration/login, reservations, checkout, mock payments/refunds, orders and tickets | Local demo |
| `docs/` | Architecture, ADRs, reviews, migration-driven ERD and phase dossiers | Maintained |

The API is a modular monolith. PostgreSQL is the authority for stock, orders, payment evidence and tickets. Redis stores short-lived **catalog metadata**, reservation projections, refresh-token session state and rate limits, but is never the source of inventory truth. An operation pipeline separates RX, CLAIM, APPLY and PROJECT; leases and fencing constrain recovered workers. Payments and email delivery are **not real**.

## Technology and reproducibility

Java 21 · Maven Wrapper · Spring Boot 3.5.16 · PostgreSQL 17.11 · Redis 7.4.12 · Flyway · Spring Security JWT · JUnit 5 · Testcontainers · Awaitility · JaCoCo · Spotless · Angular 22.2.6 · Angular CLI 22.2.7 · Node 24 (24.15+) · Python 3.10+ · Docker Compose.

For Kafka/MongoDB setup and the purchase-to-notification smoke, see [Phase 5 messaging and recovery](docs/LOCAL_RUN.md#phase-5-messaging-and-recovery).

### Prepare a local environment

Use the supported local setup, which generates random secrets and preserves existing `.env` files:

```bash
bash scripts/local.sh init
bash scripts/local.sh doctor
bash scripts/local.sh infra
bash scripts/local.sh run
```

The API binds to `127.0.0.1:8080` by default. `SERVER_ADDRESS` and `TICKETING_API_PORT` can override this configuration; verify the listening address and keep the local demo on loopback. Do not expose the development seed accounts or mock gateway publicly. In a separate terminal:

```bash
cd frontend
npm ci
cd ..
bash scripts/local.sh ui
```

The browser demo listens on `http://localhost:5173`. The Python dev server binds to `127.0.0.1`, obtains order totals from the authenticated backend and signs simulated callbacks server-side. **Do not deploy it publicly**. See the [local operations guide](docs/LOCAL_RUN.md) for exact environment and smoke-test steps.

For the earlier API-only workflow with messaging disabled, start **only PostgreSQL and Redis**. To run both backends in containers, follow the [full-stack Compose procedure](docs/LOCAL_RUN.md#run-the-full-stack-with-compose). The Angular/Python gateway still runs on the host.

### Quality commands

```bash
./mvnw -B clean verify
(cd frontend && npm ci && npm test && npm run build && npm run format:check)
python3 -m unittest discover -s frontend -p 'test_*.py' -v
python3 -m unittest discover -s scripts -p 'test_*.py' -v
docker compose --profile infra config --quiet
```

Maven `clean verify` runs Surefire unit tests, Failsafe integration tests with Testcontainers, Spotless and JaCoCo. PostgreSQL/Redis and dedicated Kafka/MongoDB Testcontainers suites require a working Docker daemon; Compose configuration tests require the Compose CLI. Angular and Python must be checked separately unless the GitHub Actions workflow includes them. Do not equate a Java-only green CI with full frontend or browser validation.

### Verified implementation and phase-closure checkpoints

- `main@84561cfc5a08a0fb6d1d8ef91e6b38113ca01051` ([CI #415](https://github.com/dab960405/tickeringsystem/actions/runs/46285975086)): **433 Java unit tests, 214 integration tests, 26 Angular tests and 20 Python tests**, all green. Two 34-check HTTP purchase-to-notification smokes (host JARs and containerized backend), image runtime user checks and dependency-outage probe checks passed. See [Phase 6 verification](docs/PROGRESS.md#phase-6-verification).

- `main@52271f1d8764397ee5ac1b899d2562cb9ba6c186` ([CI #411](https://github.com/dab960405/tickeringsystem/actions/runs/46274975303)): all three CI jobs successful, including the packaged purchase-to-notification smoke. [F5 verification record](docs/PROGRESS.md#phase-5-verification) retains the reported suite counts and local fault evidence from the delivery candidate.

- [CI #376](https://github.com/dab960405/tickeringsystem/actions/runs/46202313027) on `main@7933874e1ded881ef3e9e1b5962a72689eab54d5`: **410 API units, 199 integrations, 19 Angular and 14 Python tests**, Maven, Spotless, JaCoCo, Prettier and Chrome deep-link smoke green.

- [CI #322](https://github.com/dab960405/tickeringsystem/actions/runs/44974013851) on `main@236b31f46534f65c1249ff1f4cbd25586dc4938b`: **407 unit tests and 179 integration tests**, Spotless, JaCoCo, build success.
- [CI #324](https://github.com/dab960405/tickeringsystem/actions/runs/44981366848) on `main@11dab6d00d8298024a2d10aee4857a0de11f236d`: **407 unit tests and 181 integration tests**, including new operation-recovery and cancelled-reservation expiration regressions, all checks green.
- Older runs and coverage snapshots remain available in [PROGRESS](docs/PROGRESS.md). Historical results must retain their original SHA and scope.

## Core domain guarantees

- **Atomic stock:** PostgreSQL conditional updates prevent overselling. `ReservationConcurrencyIT` and `ReservationHttpConcurrencyIT` each repeat a 100-request/10-ticket scenario 20 times; a successful repeat yields 10 reservations and 90 conflicts.
- **Reservations:** an active hold has a TTL. Confirmation, cancellation and expiration obey inventory-disposition invariants, with one-time stock release.
- **Orders:** one order per reservation, idempotency-key conflicts, immutable captured price and clear pending/cancelled/expired/paid states.
- **Simulated payments:** raw-body HMAC validation, separate provider event and operation identities, append-only evidence, semantic digests, late captures without invented refunds, and explicit business-application outcomes.
- **Tickets:** commercial units and generations prevent duplicate issuance and support cancellation or replacement.
- **Concurrency:** ADR-016 governs global lock ordering, including implicit foreign-key locks and ORM flushes. PostgreSQL time is used after obtaining critical locks.
- **Redis degradation:** public catalog reads can fall back to PostgreSQL, while authentication operations dependent on Redis fail closed. JWT access tokens remain locally verifiable.
- **Security:** access control uses JWT roles and resource ownership, with unauthorised resources concealed according to ADR-021.

Finite integration tests verify their named scenarios, not every possible interleaving.

## Roadmap and formal acceptance

| Phase | Scope | Status |
| --- | --- | --- |
| 0 | Maven modules, base configuration and infrastructure scaffold | **CLOSED** |
| 1 | Entities, APIs, Flyway, domain and repositories | **CLOSED** |
| 2 | Authentication, JWT, permissions and owned-resource isolation | **CLOSED** (approved 2026-11-13) |
| 3 | Reservations, orders, payments and tickets | **CLOSED** (ADR-027; 2026-11-22) |
| 4 | Redis, cache/rate limiting and audited H75–H84 recovery work | **CLOSED** (ADR-029; 2026-11-28; later-cycle production activation deferred) |
| 5 | Kafka outbox, producer, consumer and Mongo notification persistence | [**CLOSED** (2026-11-29)](docs/phase-5/F5-03-owner-closure-2026-11-29.md) |
| 6 | Full Compose, observability and deployment-quality improvements | [**IN PROGRESS** — backend and health probes verified](docs/phase-6/F6-01-compose-network.md) |
| 7 | CI/CD evolution and cloud deployment options | Not started |
| 8 | Polish, documentation and optional improvements | Not started |

I record the scope, technical decision, exact source SHA, matching CI evidence and residual risks for each phase. A passing build alone does not accept a proposed ADR or authorize a new phase. F3/F4 closure records are historical evidence; ADR-023 records the Phase 5 start decision and [F5-03](docs/phase-5/F5-03-owner-closure-2026-11-29.md) records my subsequent closure and Phase 6 authorization.

## Known boundaries and technical debt

- ADR-024/026/028 accept specific cross-module coordination paths; no blanket exception. Reassess new boundaries, lock or FK changes.
- ADR-022 defines the accepted stable-reference and independently signed subsequent refund-event contract for the `SIMULATED` provider. There is no automatic financial reconciliation or real payment provider.
- Refresh tokens do not rotate on each refresh under the current contract.
- HMAC webhooks do not provide a separate timestamp/replay window; persistence identities and signed evidence are the current simulator controls.
- Other scoped findings and historical English-language migration are tracked in the [remediation report](docs/audit/MAIN-REMEDIATION-2026-11-21.md).

This is an educational/portfolio system. Do not configure it for real money transfers or send real email based on its mock capabilities.
