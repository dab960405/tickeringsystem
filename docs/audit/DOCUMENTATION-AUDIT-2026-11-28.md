# Documentation audit — 2026-11-28

I reviewed the repository documentation against the implementation, closure records and exact-SHA CI. I corrected inconsistencies without rewriting runtime behavior.

## Scope and method

Immutable baseline `main@7933874e1ded881ef3e9e1b5962a72689eab54d5` (CI #376, all three jobs green). Reviewed the 50 existing tracked Markdown files, added ADR-030, inspected the historical verification JSON, HTTP example and two adversarial fixtures. Compared maintained status against PR #7, issues #5/#6 and CI #376. Checked relative Markdown link destinations against the recursive Git tree, searched for obsolete role labels, compared versions with pom.xml, frontend/package.json, Compose and the CI workflow, checked the local helper commands, and compared the ERD entity inventory with CREATE TABLE declarations in V1–V16. This is a documentation/source consistency audit, not a new runtime security audit or an independent review.

## Corrections

| Finding | Correction |
| --- | --- |
| Multi-role approval terminology incompatible with an individual portfolio | ADR-030 records my individual ownership and first-person documentation policy. Historical missing independent review is explicitly retained; no fictitious sign-off. |
| README/progress/architecture/decision register showed closed phases or accepted ADRs as pending | Current status reconciled with CI #376 and the closure records; historical checkpoints labeled. |
| Phase 5 readiness assumed F3/F4 still open | Prior closure gates satisfied; ADR-023 design/start authorization still pending. No messaging implementation authorized. |
| ADR-018/019 and architecture described only same-job recovery | Clarify durable provider-event outcome across generations/cycles, monotonic participation token, E → PE → J → XA, contended CLAIM SKIP LOCKED, and the initial-cycle-only production scope. |
| ADR-028 boundary table omitted the accepted PE lock and claim-specific SQL | Record the exact bounded paths and invariants. |
| Six broken links to ignored local adversarial reports | Keep artifact names and historical results, mark unavailable; no generated evidence invented. |
| Local Compose profile could be confused with selected services | Clarify the helper and explicit postgres/redis selection. |
| Repeated manual HTTP purchase could reuse operation identifiers | Document fresh identifiers for new operations versus intentional replay. |
| README versions were broad | Record Spring Boot 3.5.16, PostgreSQL 17.11, Redis 7.4.12, Angular 22.2.6 / CLI 22.2.7 and Node 24.15+ requirement from checked-in configuration. |

## Verification and limitations

V1–V16 define 22 unique tables: ten initial tables, three provider/semantic tables, six operation tables and three commercial-generation tables. The ERD contains the same entity names. This inventory check does not certify every column, constraint or index. The generated historical verification JSON and fixture sources are unchanged. No Java, TypeScript, migration, dependency, workflow or runtime configuration changes are included. Historical Git history and issue/PR records remain intact, including earlier role terminology. External links and historical artifacts were not exhaustively fetched; local relative paths are checked, not every anchor or renderer output. No new local Docker or full purchase E2E execution claimed. Matching CI is required for this documentation branch before integration. Phase 5 is not authorized.
