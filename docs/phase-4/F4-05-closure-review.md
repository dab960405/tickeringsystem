# F4-05 — Phase 4 final technical acceptance dossier

- **Formal status:** OPEN; independent Tech Lead verdict and project-owner closure not yet recorded.
- **Current branch:** `main` only; historic `dev` SHA/CI references below identify historical evidence, not instructions to restore that branch.
- **Verified baseline:** `main@236b31f46534f65c1249ff1f4cbd25586dc4938b`, [CI #322](https://github.com/dab960405/tickeringsystem/actions/runs/44974013851): 407 Java unit tests, 179 integrations, Spotless and JaCoCo, SUCCESS.
- **Recovery correctness:** `main@11dab6d00d8298024a2d10aee4857a0de11f236d`, [CI #324](https://github.com/dab960405/tickeringsystem/actions/runs/44981366848): 407 unit and 181 integration tests, SUCCESS. Prevents business reapplication on same-job projection recovery and resolves pending orders with cancelled reservations.
- **Input/log hardening:** `main@c1368a3b4773ca41f26a0b604bf65122b6771b3c`, [CI #325](https://github.com/dab960405/tickeringsystem/actions/runs/44981594500), SUCCESS.
- **Issue awaiting verdict:** [#6 — Phase 4, ADR-022 and H84-01](https://github.com/dab960405/tickeringsystem/issues/6).
- **Dependency:** Phase 3's [F3-01 dossier](../phase-3/F3-01-closure-review.md) and [issue #5](https://github.com/dab960405/tickeringsystem/issues/5) must have an independent favorable verdict and **formal closure** first.
- **Scope:** Original Redis, TTL, cache invalidation and rate limits; additional H75–H84 integrity/recovery findings, ADR-016–020, proposed ADR-022, Flyway schema V1–V16.

## A. Original Phase 4 requirements

| Criterion | Mechanism | Evidence |
| --- | --- | --- |
| Cache-aside and cache hits | Redis metadata for events and ticket types | `EventCatalogCacheIT`, `TicketTypeCatalogCacheIT` |
| TTL and invalidation | Configurable TTL, after-commit invalidation, bounded stale data during Redis outage | ADR-013/014/020, cache integration tests and `RedisOutageIT` |
| Reservation TTL projection | Redis projection based on database-authoritative reservation expiry | `ReservationRedisProjectionIT` |
| Consistent live inventory | PostgreSQL is always consulted for available quantity; Redis cannot sell tickets | Reservation and cache suites |
| Rate limiting | Redis Lua atomic limits for login, reservations and orders | `RedisRateLimiterIT` |
| Outage/degradation | Public catalog fallback; access JWT local verification; refresh/session state fails closed when Redis unavailable | `RedisOutageIT` |
| Recovery | Cache refill and refresh failure policy after Redis returns | `RedisOutageIT`, caching services |

The original cache-hit criterion must be backed by tests that actually distinguish cache-hit from cache-miss; merely finding a Redis key is insufficient.

## B. H75–H84 evidence matrix

| ID | Topic and established mechanism | Current technical disposition | Governance |
| --- | --- | --- | --- |
| H75 | Global lock protocol, ADR-016, historical CI #292 | Preserve deterministic acquisition and implicit FK locks | Final Tech Lead acceptance pending |
| H76 | Inventory before reservation (T → R) under event locking | Existing concurrency tests, database time after locks | Pending |
| H77 | Commercial units and ticket generations, Flyway V16, `CommercialIssuanceIT` | Implemented/tested | Pending |
| H78 | Operation cycles, jobs, leases, fencing and recovery, Flyway V15 | REV-DEV-01 defect corrected and tested on CI #324; review other possible interleavings and AUD-12 | Pending |
| H79 | Late captures, grace and non-recoverable stock | ADR-019 and order/payment regressions; REV-DEV-02 correction on CI #324 | Pending |
| H80 | Provider event/operation/semantic identity, append-only evidence, digests | V14/V15 and payment flow regressions; new signed event vs same job must remain distinguished | Pending |
| H81 | Redis cache/session/rate outage behavior | ADR-013/014/020 and RedisOutageIT | Pending |
| H82 | Operation timeouts/configuration | OperationPropertiesTest, actual PostgreSQL timeouts in tests | Pending |
| H83 | FK/flush implied lock acquisitions | Historical F4-03 audit and CI #292, no EN → U or R → T lock inversion | Reopen if affected by changes |
| H84 / H84-01 | REFUNDED/PENDING/FAILED event ordering, financial effects and concurrency | Proposal ADR-022, `OrderPaymentFlowIT`; new worker recovery regression prevents stale technical replay | **ADR-022 verdict required** |

**Original individual H75–H84 severity assignments were not recoverable in current source documents.** Do not guess or change their classification.

## C. Proposed ADR-022 and H84-01

[ADR-022](../adr/ADR-022-simulated-refund-evidence-contract.md) is a **PROPOSAL** that the locally simulated provider must retain stable semantic operation identity: provider code, merchant account, namespace and providerOperationId. `providerEventId` identifies each signed notification. The semantic digest includes order, operation kind, provider reference, amount and currency but not the progression state.

- Changing the same operation's reference/digest must return a conflict (HTTP 409); receipt does not silently mutate immutable evidence.
- An early `REFUNDED` notification before a capture can have business disposition `NO_OP`; no real refund is fabricated.
- A **new, independently signed** notification with another providerEventId and consistent semantic identity can later progress to `APPLIED` after the captured payment becomes refundable.
- A retry of the **same job** after APPLY committed must recover the saved decision/projection only; **it must never reevaluate business effects** simply because payment state changed. CI #324 adds that regression.
- There is no automatic financial reconciler, production payment gateway, cash transfer or real provider signature timestamp/replay window.

The proposed contract requires an **explicit independent verdict**, not unilateral acceptance.

## D. Additional open issues and quality controls

- **AUD-05:** Other coordination/query paths cross domain module boundaries. ADR-024's specific event cancellation exception does not approve them by analogy. Document ownership and narrow transaction-compatible exceptions or justified service interfaces.
- **AUD-03:** Review 201 Location semantics per resource without automatically adding unsafe GET APIs.
- **AUD-10:** Missing proven HTTP correlation/MDC implementation; decide minimal HTTP scope before the future async architecture, but do not implement Kafka propagation during Phase 4.
- **AUD-12:** Check whether additional operation cycles are required beyond the initial cycle; do not invent a cycle API from the table.
- **BACK-01/BACK-04:** Name normalization concurrency and JVM/DB expiration discovery are static risks that require a reproducible test before corrections.
- **Language and CI:** The owner now expressly requires English-only active repository content (owner's instruction supersedes the original Spanish prose convention); [ADR-025](../adr/ADR-025-english-only-project-policy.md) records policy. Ensure final CI includes Java, Angular and Python, plus permanent regressions.

## E. Historical versus current evidence

- Historic `dev` CI #292 established lock ordering; #306 checked operation fencing; #309 tested signed refund progression; #315 checked event-cancellation rollback; #320 confirmed ERD consistency.
- Modern `main` CI #322 established 407 unit and 179 integration tests, with Spotless and JaCoCo green.
- Modern `main` CI #324 established 407 unit and 181 integration tests, including REV-DEV-01/02 regressions.
- Modern `main` CI #325 verifies input/log hardening.
- Any additional frontend, documentation or source changes require **a new successful CI on that final SHA** before acceptance.
- `docs/LOCAL_RUN.md` contains earlier local smoke evidence; do not claim that a new complete browser E2E test ran unless its actual observations are included.

## F. Formal closure gate

1. Phase 3 must already be **formally closed**, not merely green.
2. Original Phase 4 Redis/cache/rate/outage acceptance fulfilled and recorded.
3. Every H75–H84 disposition reviewed with source, tests, SHA and Tech Lead conclusion.
4. ADR-022/H84-01 contract expressly accepted or replaced by an approved alternative.
5. All blocking business-integrity, privacy and security regressions resolved, and new debt assigned an authorized disposition.
6. Final English documentation, correct branch description, verified CI across Java/Angular/Python for the final SHA.
7. **Independent Tech Lead technical verdict in issue #6**, followed by **owner's formal Phase 4 closure**.

**Current status:** Code coverage of Phase 4 scenarios is strong, but architectural and contractual approvals remain open. This dossier is a candidate for review, **not proof of formal closure**. Phase 5 Kafka/outbox/Mongo notification functionality remains BLOCKED.

## G. Prepared Tech Lead decision request — not sent

> Please review the final main SHA and updated Phase 4 dossier after formal Phase 3 closure. Approve/reject ADR-022 for the SIMULATED provider with particular attention to early-refund NO_OP, a distinct signed event and technical PROJECT recovery. Confirm the H75–H84 evidence matrix, original Redis acceptance criteria, residual finding dispositions and whether Phase 4 can be formally closed. No approval or issue-state change is presumed.

## F4 technical follow-up — 2026-11-22 (developer evidence; not an approval)

The durable same-job APPLY/PROJECT recovery regression and distinct signed event behavior stay covered in `OperationWorkerIT` and `OrderPaymentFlowIT`, including previously corrected REV-DEV-01/02 and PostgreSQL/Redis scenarios. A later Angular session-context correction additionally prevents a delayed response from a prior account being displayed or triggering navigation under the next account. New headless Chrome direct/reload deep-route verification is included in the Angular CI workflow; its scope is browser SPA bootstrap and asset loading, not a paid-order E2E flow.

Historic H75–H84 severities are not recreated. ADR-022/H84-01 remains **PROPOSED**, not accepted, and cannot be approved before the Phase 3 formal closure and independent Phase 4 review. AUD-05/ADR-024 has no blanket exception. GitHub [issue #6](https://github.com/dab960405/tickeringsystem/issues/6) remains open; no comments or phase-state changes were made. Use the final SHA/CI in the [engineering verification dossier](../audit/READINESS-VERIFICATION-2026-11-22.md).


**Exact post-remediation code verification:** [CI #348](https://github.com/dab960405/tickeringsystem/actions/runs/44986963218), `main@e318c46f0623ee2cdebaf2dbe8241b8b7ddf78d7`, completed **SUCCESS**: 410 Java unit tests, 195 PostgreSQL/Redis Testcontainers integrations (including 13/13 ticket-type name races), Maven `clean verify`, Spotless and JaCoCo; Angular 19/19 with a production build, Prettier and **real Google Chrome** direct/deep-route independent reload and legacy bookmark with JS/CSS HTTP 200; Python frontend 11/11 and scripts 3/3. This is GitHub Actions evidence, **not** a fresh local Docker or full paid-order browser E2E run. Any later documentation commit requires separate same-SHA CI verification; neither test success nor this report grants Tech Lead acceptance.

## F3 owner-decision dependency update — 2026-11-22

The owner has authorized Phase 3 decisions for the bounded [ADR-024](../adr/ADR-024-event-cancellation-transactional-exception.md) and [ADR-026](../adr/ADR-026-bounded-phase-3-cross-module-coordination.md), plus the documented AUD-03/AUD-10/AUD-12 dispositions in [F3-02](../phase-3/F3-02-owner-disposition-2026-11-22.md). These decisions **do not constitute the independent Phase 3 technical verdict**. Phase 4 retains its original H78/H84-01 business requirements, ADR-022 approval requirement, issue #6 and its separate acceptance and closure gates. F4 remains **OPEN**.

## Upstream gate superseding update — 2026-11-22

F3 is **CLOSED BY OWNER-DELEGATED EXCEPTION**, recorded in [F3-03](../phase-3/F3-03-delegated-owner-closure-2026-11-22.md) and [ADR-027](../adr/ADR-027-phase3-delegated-owner-closure.md); no independent F3 Tech Lead verdict was obtained. Earlier passages stating that F3 is OPEN are historical. **F4 itself remains OPEN:** all independent H75–H84/ADR-022/issue #6 review gates are unchanged, including original H78 functional requirements. No F4 architectural or business requirement is waived.

## Phase 4 closure candidate — 2026-11-28 (superseding current-state update)

**Verified code:** [`7168d38340b144be4308ff2d84566dd7d2aaa209`](https://github.com/dab960405/tickeringsystem/commit/7168d38340b144be4308ff2d84566dd7d2aaa209) on temporary `fix/phase4-closure`; permanent `main` remains at `1004796aac99e2f974ff37bf9b9e3c5bb46ece3c`. [CI #365](https://github.com/dab960405/tickeringsystem/actions/runs/46196577183) SUCCESS for Java, Angular and Python. API Surefire 410/410, Failsafe 198/198, OperationWorkerIT 16/16, OrderPaymentFlowIT 37/37; no failures, errors or skips; Spotless 228 API files clean, Maven clean verify/JaCoCo green. Angular 19/19, production build, Prettier and Chrome direct/reload route smoke (assets HTTP 200); Python 11+3 passed. These are CI results, not fresh local or full paid-order browser E2E tests. A subsequent documentation SHA needs its own CI.

**Verified RED/GREEN:** [#359 RED](https://github.com/dab960405/tickeringsystem/actions/runs/46195600873) reproduced PAID -> REFUNDED on stale event/job replacement (195/196 integrations); [98bd151 / #361 GREEN](https://github.com/dab960405/tickeringsystem/actions/runs/46195871178) serialized APPLY per provider event and checked durable dispositions across generations/cycles (196/196). [#363 RED](https://github.com/dab960405/tickeringsystem/actions/runs/46196219387) reproduced fencing reset (1 rather than >2; 197/198 integrations); concurrent same-event cycles test passed. [7168d38 / #365 GREEN](https://github.com/dab960405/tickeringsystem/actions/runs/46196577183) allocates the next token from MAX over participation job generations under the existing effective-job lock, with overflow failure via Math.incrementExact. Three new permanent integration tests. No migrations, external APIs or dependencies changed.

**Governance:** F3 was formally closed by the explicitly bounded owner-delegated exception ADR-027, not by independent approval. F4 remains OPEN; issue #6 and PR #7 require an independent verdict on H75–H84, ADR-022 and ADR-028 (including AUD-05 and H78/AUD-12). F5 remains BLOCKED. No merge is authorized by this developer evidence.

### Current acceptance matrix at code SHA 7168d38

| Finding | Current evidence (CI #365 unless historical) | Developer disposition / review gate |
| --- | --- | --- |
| H75/H83 | F4-03 historical implicit FK/flush audit; new APPLY E → PE → J → XA, NO KEY UPDATE compatible with KEY SHARE; EventGuardConcurrencyIT 10/10 and OperationWorkerIT 16/16 | Reaudit specific added PE lock and implicit locks; no formal proof of all interleavings |
| H76 | ReservationConcurrencyIT 20/20, ReservationHttpConcurrencyIT 20/20, ReservationLifecycleConcurrencyIT 5/5 | Tested T → R and stock invariants; review |
| H77 | CommercialIssuanceIT 14/14, FlywayMigrationIT 3/3 | Review V16 constraints and generation invariants |
| H78/H80 | OperationWorkerIT 16/16, OrderPaymentFlowIT 37/37; two RED/GREEN corrections and concurrent-cycle fixture | Technical recovery regressions green; original 03-E detailed H78 activation criterion not recovered, explicit scope verdict required |
| H79/H84 | OrderPaymentFlowIT 37/37; new signed event progression versus technical replay; no real settlement | ADR-022 explicit verdict |
| H81 | EventCatalogCacheIT 5/5, TicketTypeCatalogCacheIT 3/3, ReservationRedisProjectionIT 5/5, RedisRateLimiterIT 3/3, RedisOutageIT 7/7 | Original Redis requirement supported; review |
| H82 | OperationPropertiesTest 16/16; OperationWorkerIT tests configured PostgreSQL timeouts | Review |
| AUD-05 | ADR-028 bounded queries plus PE lock, no foreign writes added | Independent decision; no blanket exemption |

**Cache hit/miss source evidence:** [EventCatalogCacheIT 106–124](https://github.com/dab960405/tickeringsystem/blob/7168d38340b144be4308ff2d84566dd7d2aaa209/ticketing-api/src/test/java/com/portfolio/ticketing/event/service/EventCatalogCacheIT.java#L106-L124) changes title and available stock directly in PostgreSQL, asserts cached old title and fresh stock 77, then asserts fresh title after TTL. [TicketTypeCatalogCacheIT 94–123](https://github.com/dab960405/tickeringsystem/blob/7168d38340b144be4308ff2d84566dd7d2aaa209/ticketing-api/src/test/java/com/portfolio/ticketing/tickettype/service/TicketTypeCatalogCacheIT.java#L94-L123) changes name in PostgreSQL, observes old metadata before expiry and updated metadata after TTL. This distinguishes hit from miss, not merely Redis key existence.

**Historical conformance note:** the earlier targeted blocking CLAIM differed from ADR-018. The RED/GREEN correction and its limits are recorded in the final technical candidate update below. No historical severity assigned by the developer.

**Decision request:** Review [PR #7](https://github.com/dab960405/tickeringsystem/pull/7) and issue #6 against final green SHA. Accept/reject ADR-022 and ADR-028 (H78 scope and exact AUD-05 exceptions), assess claim-lock conformance, and issue H75–H84 verdict. Owner formal closure follows only after this gate. Preserve original requirements; do not infer a waiver from general work authorization.

## Final technical candidate update — 2026-11-28

[CI #369 RED](https://github.com/dab960405/tickeringsystem/actions/runs/46197435532) at `5a274aae0ea101e4dae5b0b1a6022d5ff580e638`: 198/199 integrations, one SQLSTATE 55P03 lock timeout in `should_skipLockedJobDuringClaimAndRetryAfterRelease`. [CI #371 GREEN](https://github.com/dab960405/tickeringsystem/actions/runs/46197999259) at [`d97527f4b1886ab8dfeaf466918617df83aa977f`](https://github.com/dab960405/tickeringsystem/commit/d97527f4b1886ab8dfeaf466918617df83aa977f): all Java/Angular/Python jobs SUCCESS; API units 410/410, integrations 199/199, OperationWorkerIT 17/17, OrderPaymentFlowIT 37/37, zero failures/errors/skips, Spotless 228 API files clean, coverage gates passed. Angular 19/19, Chrome direct/reload asset smoke HTTP 200 and Prettier; Python 11+3 tests. CI #367 already verified the preceding consolidated documentation commit. Four permanent integration regressions added versus the original main baseline, with three demonstrated defects corrected. These are CI results, not a new local or full purchase browser E2E execution.

ADR-018 claim-lock discrepancy is technically corrected: CLAIM uses `FOR UPDATE OF j SKIP LOCKED`, returns empty without creating an execution when the row is contended, and can claim successfully after release. An absent job also returns empty in CLAIM; REPLACE retains its previous blocking lock and absent-job error. RENEW, failure recording, APPLY/PROJECT, fencing and timeouts are unchanged. [PostgreSQL 17 SELECT locking clause](https://www.postgresql.org/docs/17/sql-select.html#SQL-FOR-UPDATE-SHARE), [explicit locking](https://www.postgresql.org/docs/17/explicit-locking.html), [Spring Framework 6.2 propagation](https://docs.spring.io/spring-framework/reference/6.2/data-access/transaction/declarative/tx-propagation.html). SKIP LOCKED concerns row contention only, not table locks or fairness. No public API, dependency or migration change. This evidence supersedes prior pending claim-lock correction text; the independent conformance review still applies.

**Review gate:** H78/AUD-12 original subsequent-cycle activation requirement remains unavailable; no production activation beyond the initial cycle is claimed. ADR-022 and ADR-028 (bounded AUD-05 including PE lock) remain PROPOSED. Independent H75–H84 verdict in issue #6 and formal owner closure remain required. F3's ADR-027 exception is not extended. F4 OPEN; F5 BLOCKED. The documentation-only successor of the verified code SHA needs its own CI before integration. No merge or phase closure implied.

## Superseding owner-delegated Phase 4 disposition — 2026-11-28

The owner explicitly authorized option B ("te autorizo") after being offered the specific one-time owner-delegated closure procedure. [ADR-029](../adr/ADR-029-phase4-delegated-owner-closure.md) and [F4-07](../phase-4/F4-07-delegated-owner-closure-2026-11-28.md) record this new decision, not an extension of ADR-027. ADR-022 and ADR-028 are accepted under delegated owner authority only, including narrowly bounded AUD-05 and an explicit initial-cycle production activation scope for H78/AUD-12. The missing detailed original 03-E H78 requirement is not claimed recovered or fulfilled; later-cycle production activation is deferred, with reopening if recovered evidence conflicts. No independent Tech Lead verdict was obtained. Historical pending-review statements above are superseded for Phase 4 only. Formal closure is conditional on successful same-SHA CI for this documentation, authorized integration of PR #7 and successful CI for the resulting main SHA, recorded in issue #6. Until then F4 remains OPEN (owner-approved closure candidate); Phase 5 is not authorized by this decision.
