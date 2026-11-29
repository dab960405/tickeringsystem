# F6-00 — Phase 6 entry and implementation authorization

**Date:** 2026-11-29 (America/Bogota). **Entry status:** AUTHORIZED; runtime implementation had not started at this checkpoint.

**Current status:** IN PROGRESS. I verified the backend deployment and health probes on `main@84561cfc5a08a0fb6d1d8ef91e6b38113ca01051` ([CI #415](https://github.com/dab960405/tickeringsystem/actions/runs/46285975086)). See [the current acceptance map](F6-01-compose-network.md). The entry observations below are historical.

I closed Phase 5 in [F5-03](../phase-5/F5-03-owner-closure-2026-11-29.md) using `main@52271f1d8764397ee5ac1b899d2562cb9ba6c186` ([CI #411](https://github.com/dab960405/tickeringsystem/actions/runs/46274975303)). I authorize the next phase and will confirm a green CI on the integrated documentation commit before runtime changes.

## Historical scope and entry observations

- `docker-compose.yml`: infra/full currently contain PostgreSQL, Redis, Kafka and MongoDB only. Preserve the existing PostgreSQL/Redis-only helper and local host workflow.
- The notification service has a runtime Dockerfile and a loopback listener; ticketing-api and frontend do not yet have container build definitions. Container DNS, bind configuration and loopback host publishing need explicit validation. Preserve the local-only simulated gateway and do not expose secrets.
- API Actuator exposes health/info; the notification service exposes authenticated Prometheus metrics. Review API scrape security, registry, health groups and degradation semantics before exposing additional endpoints.
- Preserve business contracts, existing migrations, Kafka ordering/replay guarantees, Redis failure policies and existing tests. Do not make optional dependency outages restart a healthy core service or claim single-node infrastructure is highly available.

## Workflow

I will implement and document bounded increments directly on main: image builds, Compose topology and health, metrics and safe scraping, dashboards and operational diagnosis, recovery tests, then a closure dossier. The technical design can evolve based on evidence; I will record material decisions using [the verification policy](../engineering-decision-verification.md), official version-matched sources, reproducible commands and regression tests. Each increment must have a matching successful CI before I claim verification. No cloud deployment, paid infrastructure, real payment/email or Phase 7 work is authorized. I will record formal Phase 6 acceptance separately after the required evidence exists.
