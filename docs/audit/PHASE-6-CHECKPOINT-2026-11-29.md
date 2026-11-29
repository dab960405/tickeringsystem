# Phase 6 technical checkpoint — 2026-11-29

I reviewed `main@84561cfc5a08a0fb6d1d8ef91e6b38113ca01051` ([CI #415](https://github.com/dab960405/tickeringsystem/actions/runs/46285975086)) against the previous checkpoint `d14af4a8a6b34e78950f528e885ca113fc072de5`. Two commits and 21 changed paths deliver backend containerization and service-specific probes. I checked the repository tree, the maintained project status and phase dossiers, the new configuration, Dockerfiles, security paths, scripts, representative tests and exact-SHA CI logs. The ERD still describes V1–V17 and 22 tables. No business source, event contract or migration changed in these two commits. This is a risk-based incremental source and CI review, not an exhaustive review of all 411 tracked files or a new independent local execution.

## Verified state

- Phases 0–5 remain closed under their recorded decisions. Phase 6 is open and authorized; Phase 7 and 8 have not started.
- `infra` preserves the four infrastructure dependencies; `full` contains these plus both Java applications. Both images use packaged JAR contexts and UID 10001. The frontend and simulator remain on the host.
- CI #415: 433 Surefire, 214 Failsafe, 26 Angular and 20 Python cases, all green; two 34-check purchase smokes; six healthy containers; UID checks and HTTP outage probe exercise. Coverage and formatting checks passed.
- PostgreSQL remains the stock and commercial authority; Redis is auxiliary; the outbox, Kafka and MongoDB delivery contract remains unchanged. Simulated payments and notifications only.

## Findings and next work

| Item | Finding / disposition |
| --- | --- |
| F6-DOC-01 | README roadmap still said not started; corrected to in progress and linked matching CI. |
| F6-DOC-02 | Progress, architecture, decision register and entry/acceptance text mixed current and historical state; corrected active status and retained entry evidence. |
| F6-DOC-03 | Local guide called the four-dependency startup the full profile; corrected the distinction. |
| F6-RISK-01 | API SecurityConfig permits /actuator/prometheus, while application.yml currently exposes only health/info and API POM has no Prometheus registry. No active scrape exposure is demonstrated. Secure this route before enabling Prometheus; verify anonymous/authorized calls and avoid browser credentials. |
| F6-RISK-02 | Probe checks do not establish business recovery. Preserve the separate A11–A13 tests for pending outbox, replay/deduplication, Redis session rejection, Mongo delivery and persistent restart. |
| F6-RISK-03 | Backend image contexts restrict inputs and CI checks runtime UID. Explicit secret inspection, final frontend/gateway scope and reproducible image version policy remain to be settled. Do not expose the local simulator publicly. |

I updated the [acceptance map](../phase-6/F6-01-compose-network.md) with the actual evidence. No new defect in the examined business contracts requires reopening prior phases. I have not run a new dependency/security scan, measured production capacity, reproduced local claims or certified production readiness. The documentation-only reconciliation needs its own matching CI. I will continue with protected metrics, Prometheus and Grafana, full-stack business recovery and final acceptance, without advancing to Phase 7.
