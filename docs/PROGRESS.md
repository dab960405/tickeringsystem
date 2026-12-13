# Ticketing project progress

I maintain this record to track my implementation milestones, technical decisions, regression tests and remaining work. I separate current status from historical checkpoints.

**Updated:** 2026-12-13 (America/Bogota). Phases 0–6 are closed; Phase 7 is open. Former `dev` references are historical. `main` remains the permanent branch.

## Phase 7 direction and gate

The active cloud direction is [ADR-033](adr/ADR-033-phase-7-oci-portfolio.md): a cost-zero OCI Always Free ARM64 portfolio pilot, preserving the existing stack. [F7-00](phase-7/F7-00-entry.md) defines the revised scope and pending acceptance gates. On 2026-12-13 the owner verified the local and remote source baseline `2b11e1e9f2129dd82d2eab4a095b8e44fade6bba`, OCI console access and MFA, regional A1 trial limits (16 OCPU / 96 GB, zero usage), the 200 GB free block-storage limit (zero usage), all seven external Linux ARM64 manifests including three pinned indices, and the presence of Linux ARM64 compression libraries inside both existing JARs. These are preparation results, not native cloud runtime tests or approval of permanent free capacity. The next work is local IAM/tool inventory, final eligibility/cost checks, release and infrastructure design. No instance, VCN, cloud release, deployment, publication, spending or Phase 7 closure is claimed. Phase 8 is unchanged.

## Current status and gates

I closed Phase 5 on 2026-11-29 and authorized Phase 6 on `main@52271f1d8764397ee5ac1b899d2562cb9ba6c186` ([CI #411](https://github.com/dab960405/tickeringsystem/actions/runs/46274975303)). Phase 6 started from the green closure commit `833d455` ([CI #412](https://github.com/dab960405/tickeringsystem/actions/runs/46278339792)). The [Phase 6 closure candidate](phase-6/F6-10-technical-readiness.md) has a technical GO on `38b3f6b06d3068619821e56b9759039239b08da9` ([CI #425](https://github.com/dab960405/tickeringsystem/actions/runs/47446513985)). I [formally closed Phase 6](phase-6/F6-11-owner-closure-2026-12-04.md) on `ae69409` after CI #426 passed. I closed Phases 3 and 4 under ADR-027 and ADR-029 without independent review. See [F5-03](phase-5/F5-03-owner-closure-2026-11-29.md) and [F6-00](phase-6/F6-00-entry.md).

- [Phase 3 closure](phase-3/F3-03-delegated-owner-closure-2026-11-22.md) and [issue #5](https://github.com/dab960405/tickeringsystem/issues/5); [Phase 4 closure](phase-4/F4-07-delegated-owner-closure-2026-11-28.md) and [issue #6](https://github.com/dab960405/tickeringsystem/issues/6#issuecomment-7247643023).
- ADR-022/024/026/028/029 accepted within their recorded bounds; ADR-023 was accepted on 2026-11-29. H78 later-cycle production activation is deferred; original detailed criterion unavailable. Exhaustive concurrency verification remains outside the recorded evidence.
- [Project governance](adr/ADR-030-single-maintainer-governance.md); [architecture](architecture.md), [ERD](erd.md), [decisions](decisions.md), [verification policy](engineering-decision-verification.md).

## Phase 6 verification

[CI #425](https://github.com/dab960405/tickeringsystem/actions/runs/47446513985) verified the candidate after [CI #424](https://github.com/dab960405/tickeringsystem/actions/runs/47441551439) established stack recreation on `a57bae9`. The [dossier](phase-6/F6-10-technical-readiness.md) records per-module coverage, browser payment and the recovery results.

[CI #413](https://github.com/dab960405/tickeringsystem/actions/runs/46280294702) passed for the first increment on `d14af4a`. The [backend container increment](phase-6/F6-02-backend-containers.md) adds both Spring services to the full profile and runs the purchase smoke in both execution modes.

[CI #414](https://github.com/dab960405/tickeringsystem/actions/runs/46284247825) verified the six-service backend on `e5a19b6`. [F6-03](phase-6/F6-03-health-probes.md) covers service-specific health and recovery checks.

**2026-11-29 checkpoint:** `main@84561cfc5a08a0fb6d1d8ef91e6b38113ca01051` ([CI #415](https://github.com/dab960405/tickeringsystem/actions/runs/46285975086)) passed all three jobs. The job logs show 433 Surefire (12 common-events, 417 API, 4 notification) and 214 Failsafe (210 API, 4 notification) cases, with zero failures/errors/skips; Angular 26, Python 11 gateway + 9 tooling; coverage, formatting, production build and Chrome route smoke passed. Both host and containerized purchase smokes reported 34 HTTP checks. Six containers became healthy, the two application UID checks passed, and the outage script observed API readiness 503 only during PostgreSQL outage and notification readiness 503 only during MongoDB outage among the tested cases; both recovered. See [checkpoint](audit/PHASE-6-CHECKPOINT-2026-11-29.md). The probe exercise is not proof of commercial recovery during outages.

[F6-04](phase-6/F6-04-protected-api-metrics.md) adds protected API Prometheus export and a container scrape check after delivery.

[CI #417](https://github.com/dab960405/tickeringsystem/actions/runs/47423343799) verified the protected API export on `7eb3ea9`. [F6-05](phase-6/F6-05-prometheus.md) integrates the collector and verifies delivery counters after the purchase smoke.

[CI #418](https://github.com/dab960405/tickeringsystem/actions/runs/47428987733) verified the collector on `605c543`. [F6-06](phase-6/F6-06-grafana.md) adds Grafana and checks panel data during a purchase, notification service outage and recovery.

[CI #419](https://github.com/dab960405/tickeringsystem/actions/runs/47430784542) verified Grafana on `ef7829d`. [F6-07](phase-6/F6-07-kafka-recovery.md) exercises payment capture and refund across a broker outage.

[CI #420](https://github.com/dab960405/tickeringsystem/actions/runs/47432604297) verified Kafka recovery on `a5ee272`. [F6-08](phase-6/F6-08-store-outages.md) exercises Redis, PostgreSQL and MongoDB failure policies in the full profile.

[CI #422](https://github.com/dab960405/tickeringsystem/actions/runs/47436632981) verified store outage behavior on `aa2ddf2`. [F6-09](phase-6/F6-09-stack-recreation.md) exercises durable state and relay recovery across full-stack recreation.

## Phase 5 verification

- **Shared v1 contracts, 2026-11-29.** The initial common-events test failed to compile before the five records existed. All constructor and routing checks passed after implementation. F5-T15 passed five typed Jackson round trips. Full Maven clean verify passed, including 202 PostgreSQL/Redis integration tests, Spotless and JaCoCo. Angular passed 26 tests, production build, formatting and the Chrome deep-link smoke. Python passed 11 gateway and 6 tooling tests. Baseline: `e30e32a`. All three jobs passed for [2dec4ee in CI #408](https://github.com/dab960405/tickeringsystem/actions/runs/46270495966).
- **Commercial outbox.** OrderPaymentFlowIT verifies rollback, duplicate capture, refund evidence and late recovery. EventGuardConcurrencyIT verifies distinct recipients including the organizer of an empty event. Local clean verify passed 429 unit tests and 205 integrations with V17, Spotless and JaCoCo. F5-T01–08 have writer coverage. All three jobs passed for [32724d9 in CI #409](https://github.com/dab960405/tickeringsystem/actions/runs/46271140722).

- **Local purchase smoke, 2026-11-29.** In an isolated four-service Compose project, order `01ea7f37-713d-4db4-9840-82a4a657258d` completed 34 API checks. The protected query returned confirmation `d1f1f89c-180b-409d-a3ce-692a59e0c133` and refund `b0ffdd3f-06e5-4dfc-a33e-225a6fc5a56e`. Both IDs matched published PostgreSQL rows, with correlation `81fc834c83df4c8d8dbd30e23ea98ede`. The consumer group reached offset 2 of 2 on orders partition 1. This is local implementation evidence before publication.

- **Release candidate outage and replay, 2026-11-29.** With Kafka paused, HTTP capture and refund for order `ffaca835-dbee-4497-90cf-bc4caad239ab` committed two pending outbox rows. After unpausing, the consumer reached offset 2 of 2 on orders partition 1. Restoring the confirmed row to pending in this disposable database simulated loss of the publisher marker. After relay replay, the offset was 3 of 3 and the API still returned just `e6533a9c-fcd4-4e54-ace9-498eb5ce0afb` (confirmation) and `6e0b0751-f53b-4fa4-a61a-93753cf1ade8` (refund). Both carried correlation `158654c9882d479d946fb4d3f7c09130`. Authenticated Prometheus scrape and notification image build passed. The Mongo outage test initially observed five deliveries when the driver exception changed. Preserving the retry budget produced exactly three; the independent DLT outage test held the source offset until recovery.

- **Delivery regression.** Full Java 21 Maven clean verify passed 431 Surefire cases (12 contracts, 417 API, 2 notification) and 213 Failsafe cases (209 API, 4 notification), zero failures, errors or skips. Spotless and JaCoCo passed. Angular passed 26 tests, production build, formatting and the real Chrome smoke. Python passed 11 gateway and 6 tooling cases. The [acceptance map](phase-5/F5-02-test-and-acceptance-plan.md#acceptance-evidence-map) identifies the executable oracle for each T01–T27 criterion.

- **Technical GO, 2026-11-29.** [CI #410](https://github.com/dab960405/tickeringsystem/actions/runs/46274523010) passed all three jobs for `main@30bc0058ac5c0132aa83c08142325f3add2b7b1e`, including the packaged purchase-to-notification smoke. T01–T27 are covered by the acceptance map and the local fault evidence above. At that checkpoint formal acceptance remained pending.

- **Formal closure, 2026-11-29.** I accepted F5 after verifying `main@52271f1d8764397ee5ac1b899d2562cb9ba6c186` ([CI #411](https://github.com/dab960405/tickeringsystem/actions/runs/46274975303)) and the F5 acceptance evidence. CI #411 passed all three jobs, including the packaged smoke. The only changes since CI #410 were README, PROGRESS and F5-READINESS documentation; I preserve the original test counts and local evidence. See [F5-03](phase-5/F5-03-owner-closure-2026-11-29.md).

## Portfolio review

[Portfolio engineering review](audit/PORTFOLIO-REVIEW-2026-11-28.md) records the learning-oriented scope, source-confirmed retry/backoff discrepancies and reproducibility risks. I retain responsibility for all decisions; no runtime correction or Phase 5 start is implied by the review.

## Historical implementation and verification record

The following dated checkpoints preserve original evidence and earlier gate states; they are not current pending approvals. Current status above takes precedence.

### Latest directly verified CI for recent changes

| Main SHA | GitHub Actions result | Scope |
| --- | --- | --- |
| `7220e2741e20a30f09c23788460707c311e6e346` | [CI #330 SUCCESS](https://github.com/dab960405/tickeringsystem/actions/runs/44982893655) | Backend, Angular, Python; English UI/ADR adjustments |
| `b275ea8ec190945db75f884884ab9427299021c3` | [CI #331 FAILURE](https://github.com/dab960405/tickeringsystem/actions/runs/44983063132) | **Expected RED regression**: JVM/PG clock skew in overdue reservation discovery |
| `f6ecd12d9bd4b6f92757892585c97e599470006b` | [CI #332 FAILURE](https://github.com/dab960405/tickeringsystem/actions/runs/44983220100) | Regression passed, but two Spotless format violations |
| `c7d21a452ca098557a468ff16a75fb31b8a14ae9` | [CI #333 SUCCESS](https://github.com/dab960405/tickeringsystem/actions/runs/44983475556) | PostgreSQL-authoritative expiry discovery, 5/5 service unit tests, Java/Angular/Python, JaCoCo/Spotless |
| `6f4e14935428693705e0236289bf5db1b933b73b` | [CI #334 SUCCESS](https://github.com/dab960405/tickeringsystem/actions/runs/44983929859) | English frontend guides, CLI, HTTP sample and historical phase matrix |
| `cf75faa0bddc0d7302bb59e8386501ceeea62bb3` | [CI #335 SUCCESS](https://github.com/dab960405/tickeringsystem/actions/runs/44984185620) | English current architecture, source-verification policy and local run instructions |

**Later document-only commits:** require their own completed, successful CI; do not infer a green conclusion from the historical rows above.

## H75–H84 closing matrix — historical implementation evidence

The individually assigned original severity document was not recovered. **Do not invent or reassign historical severities.** The entries below record mechanisms and evidence; at that checkpoint, final dispositions still required an acceptance decision. ADR-029 records the later disposition.

| Finding | Technical status at historical evidence SHA | Remaining gate |
| --- | --- | --- |
| H75 — global lock order | CI #292 audited explicit locks, implicit FK locks and JPA flush, with two corrections | Reaudit when locks, FKs or flush order change |
| H76 — T → R lock protocol | CI #292 covered creation, cancellation, confirmation, recovery, expiration and order creation | Record final acceptance |
| H77 — commercial units/generations | V16, stable commercial unit identity, generations, backfill, issuance/reissuance, integrity constraints; CI #278 | Preserve under new changes and obtain verdict |
| H78 — durable jobs, leases, fencing, recovery | V15 and RX/CLAIM/APPLY/PROJECT; CI #306 `OperationWorkerIT` 12/12 | Later **REV-DEV-01** exposed a same-job recovery defect; main corrected it in CI #324. Validate new evidence and obtain verdict |
| H79 — late payment recovery | CI #296 covered expiry, grace, concurrent expiration, `UNFULFILLABLE` and `REQUIRED` | Confirm newer cancellation/expiry fixes and close dossier |
| H80 — persistent identities and semantic idempotency | V14/V15 provider inbox, three identities, digests, append-only data and dispositions; CI #298/#306 | historical acceptance decision on proposed ADR-022 |
| H81 — Redis completion | Event/ticket-type cache, reservation projections, login/reservation/order rate limits and outage behavior; CI #286 | Acceptance documentation |
| H82 — operation configuration | CI #296 tested configured RX/CLAIM/APPLY/PROJECT timeouts and defaults | Acceptance documentation |
| H83 — implicit lock consistency | CI #292 corrected EN → U reissuance and R → T FK ordering during order creation | Reaudit when locks/FKs/flush change |
| H84 — refunds and races | CI #302/#304/#306, CI #309 added a new signed refund event regression (36/36 `OrderPaymentFlowIT`, 170 integration tests) | ADR-022/H84-01 decision, plus latest durable projection recovery proof |

## Increment H80 — Flyway V14

- `provider_events`, `provider_operations` and `semantic_applications` have independent uniqueness constraints and append-only triggers.
- `ProviderEventInboxService` records receipt in an independent transaction and detects conflicting reuse of identities/payloads.
- `SemanticApplicationService` registers a semantic `(application_scope, operation_kind, idempotency_key)` identity with business effects in the same TX; a matching duplicate digest produces no additional effect.
- `PaymentWebhookService` relies on persisted event/operation identity, not only order status, when accepting signed callbacks.
- The historical local checkpoint ran a full green unit suite and `OrderPaymentFlowIT` 10/10 with PostgreSQL/Testcontainers, including repeated/different events, digest conflicts and append-only proof. This increment alone did **not** implement cycles, leases or worker recovery; H80's completion depended on H78/V15.

## Increment H78/H82 — Flyway V15

- V15 introduced numbered operation cycles, participations, jobs, executions, dispositions and projections.
- `OperationTransactionExecutor` applies validated `OperationProperties` limits and timeouts for RX/CLAIM/APPLY/PROJECT.
- `OperationJobService` implements J → XA claims, lease renewal/expiration, fencing, generation replacement, backoff and attempt exhaustion.
- `PaymentOperationService` coordinates semantic/business effects in one transaction; **projection recovery must reuse a committed APPLY outcome**, not apply again. That guarantee was later violated by REV-DEV-01 and subsequently repaired with a permanent regression.
- `OperationRecoveryWorker` handles configurable batches; synchronous webhook processing remains and superseded workers are rejected safely.
- The original V15 checkpoint in [F4-02](phase-4/F4-02-worker-processing.md) recorded `OperationWorkerIT` 9 and `OrderPaymentFlowIT` 16 tests in CI #278. Those are **historical counts**, not current totals.

## Increment H77 — Flyway V16

- V16 added `commercial_generations`, `commercial_units` and `commercial_unit_generations`, stable commercial-unit/generation associations on `tickets` and a backfill for existing issued tickets.
- `TicketService` issues the initial generation per commercial unit, preserves unit identity across reissuance and invalidates active-generation tickets after confirmed refund.
- DB constraints reject cross-order links, duplicate unit/generation ticket issuance and multiple active generations per order.
- `CommercialIssuanceIT` historically contained 14 scenarios for multi-unit purchases, idempotence, concurrent issuance/reissuance, refund races, constraints and migration from V15.
- **CI #278**, SHA `715af51fad107ede9e152e0ae7b63f151a806133`: `CommercialIssuanceIT` 14/14, `OperationWorkerIT` 9/9, `OrderPaymentFlowIT` 16/16, 140/140 integration and 388/388 `ticketing-api` unit tests, all successful; JaCoCo/Spotless passed.
- V16 implementation did **not** itself close F4: H75/H83 locks still required a global audit.

## Increment H81 — Phase 4 Redis, ADR-020

- Published-event detail and unfiltered popular first page cache use 60-second metadata TTL. Available stock is read from PostgreSQL for **every** catalog request.
- Event/ticket-type mutations invalidate cache after commit; venue mutation triggers a modular application event and downstream `AFTER_COMMIT` invalidation rather than a direct venue→event dependency.
- `ReservationRedisProjectionService` stores `ticketing:reservation:{id}` with ACTIVE status/expiration/remaining TTL after commit and removes it upon cancellation, expiry, confirmation, event cancellation or order expiration.
- Reservation projection/cache errors are fail-open relative to business writes; PostgreSQL remains authoritative.
- Reservation/order limits are 20/60s and 10/60s per user; login 5/60s. Redis counter increment and expiration are atomic. Rate limiting fails open during Redis outages.
- **CI #286**, SHA `65c6abf13af7eb8c1195f41c0e25f9d9e5cd2277`: 390 `ticketing-api` units, 147 integration tests, `EventCatalogCacheIT` 5/5, `RedisRateLimiterIT` 3/3 and `ReservationRedisProjectionIT` 5/5, successful Maven/JaCoCo/Spotless.
- H81 was technically implemented; F4 still required independent final acceptance.

## Global lock audit H75/H76/H83 — F4-03

- Audited `service` and `repository` paths with explicit PostgreSQL locks and implicit locks introduced by FKs and JPA flush.
- Found an implicit **EN → U** inversion on ticket reissuance: cancelling older tickets before saving the new associations could update ticket rows before acquiring FK `KEY SHARE` on commercial units. The correction persists U/new EN links **before** cancelling older tickets.
- Found an implicit **R → T** inversion when creating an order: `lockActiveForOrder` locked R before `order_items` insert could acquire an implicit T lock via `ticket_type_id` FK. The correction explicitly acquires E → T → R before inserting O/P/I.
- `TicketServiceTest` and `ReservationServiceTest` pin the corrected ordering; `OrderCreationIntegrityIT` uses real PostgreSQL to verify waiting on T before R.
- **CI #292**, SHA `24be7cbe670e7076d8e6999a9d708ef4cad09fe1`: 390 API unit and 148 integration tests; `OrderCreationIntegrityIT` 5/5, `CommercialIssuanceIT` 14/14, `EventGuardConcurrencyIT` 9/9, `OperationWorkerIT` 9/9 and both reservation concurrency suites 20/20; Spotless/JaCoCo/Maven successful.
- Technical disposition was valid for the audited schema/paths; **reopen** when a relevant FK, explicit lock or JPA flush order changes.

## Integrated payment and recovery audit H78/H79/H80/H82/H84 — F4-04

- **CI #295** on `88a8f717d4c3079d124166dff487167e373fec6d`: 390 units, 152 integrations, `OrderPaymentFlowIT` 20/20, `OperationWorkerIT` 10/10, clean Spotless, successful build.
- **CI #296** on `522a2dcf706122760ffee4fd46e8027e41e2723d`: 390 units, 153 integrations, `OperationWorkerIT` 11/11. PostgreSQL asserted configured `lock_timeout`/`statement_timeout` inside all RX/CLAIM/APPLY/PROJECT transactions.
- Historical evidence includes failed and pending refunds without invented confirmation, out-of-order provider evidence, interrupted worker recovery, semantic idempotency, fencing and late capture.
- [F4-04](phase-4/F4-04-integrated-payment-audit.md) documents H84-01: SHA `23893305` conflated operation uniqueness with commercial effect and could record `NO_OP` for a legitimate `PENDING → REFUNDED` change. Commit `4acb8240` introduced `PaymentEffectOutcome` and four integration tests; CI #298 passed 390 units and 157 integrations.
- **CI #302** then covered `FAILED → REFUNDED` and ten `PENDING/REFUNDED` races (390 units, 168 integrations; `OrderPaymentFlowIT` 35/35).
- **CI #304** added fencing against a late projection after direct refund recovery (390 units, 168 integrations; `OperationWorkerIT` 11/11).
- **CI #306**, SHA `b8f1037b9a6f923b70ab92ef0071423c0479b1c0`, verified interrupted `PENDING → REFUNDED` between APPLY and PROJECT (390 units, 169 integrations; `OperationWorkerIT` 12/12).
- **CI #309** later verified a distinct newly signed refund event after successful capture (`OrderPaymentFlowIT` 36/36, 170 integrations). Proposed ADR-022 still requires an explicit business contract verdict. **REV-DEV-01** later uncovered same-old-job replay despite these tests, and main corrected it; never treat the old CI as covering the later defect.

## One order per reservation — Flyway V11 / ADR-015

- `OrderService.create` checks whether a reservation already has an order.
- V11 adds **non-partial unique** `ux_orders_reservation_id` on `orders(reservation_id)`, including CANCELLED orders.
- A cancelled order does not make its original reservation reusable; subsequent purchases need another reservation.
- Database integrity conflicts become HTTP `409 Conflict`. See [ADR-015](adr/ADR-015-one-order-per-reservation.md).
- **CI #116** on `aabc02301deda4b983c5f3e56af00ed4ecd717ec` validated `OrderCreationIntegrityIT` four scenarios. A same-key race's 409 was inferred from SQL uniqueness in the CI log; the old test allowed 200 or 409 and did not record each HTTP result directly.

## Original Phase 4 Redis acceptance matrix

| Criterion | Evidence or implementation | Historical status |
| --- | --- | --- |
| Cache-aside metadata with configurable TTL | `TicketTypeCatalogCacheService`, `TICKET_TYPES_CACHE_TTL` default 5m; [ADR-013](adr/ADR-013-redis-catalog-cache.md) | Verified |
| No cached availability | `availableQuantity` reads PostgreSQL for every catalog request | Verified |
| Post-commit invalidation | `RedisCacheManager.transactionAware()`; eviction deferred to commit | Verified |
| Cache failures fall back to PostgreSQL | `CacheErrorHandler` catches relevant `DataAccessException` / `SerializationException` for cache operations | Verified |
| Cache hit/expiry and reload | `TicketTypeCatalogCacheIT` with real Redis and serialization/TTL | Verified |
| Login rate limit | Fixed window; fail-open during Redis failure; unit and integration tests | Verified |
| Refresh sessions fail closed | `should_failClosedForAuthenticationSessionsDuringRedisOutage` returns 503 | Verified |
| Access JWT remains locally verifiable | `should_acceptValidAccessTokenDuringRedisOutage` returns 200 | Verified |
| Failed eviction is TTL-bounded | `should_serveStaleCatalogUntilTtlAfterFailedInvalidation` | Verified |
| Lettuce timeouts and Redis isolation | `should_configureShortCommandTimeoutOnLettuceClient`, `should_useDedicatedRedisContainerInSpringContext`, 500 ms | Integration verified |
| Operating guide | [ADR-014](adr/ADR-014-redis-resilience-and-auth-degradation.md), [LOCAL_RUN](LOCAL_RUN.md), [flow.http](flow.http) | Published; subsequent local evidence has its own date/SHA |

### Historical quantitative evidence from CI #116

The [CI #116 test/coverage artifacts](https://github.com/dab960405/tickeringsystem/actions/runs/43046441594) correspond to `aabc02301deda4b983c5f3e56af00ed4ecd717ec` and completed successfully.

| Test suite | Executed | Failures | Errors | Skipped |
| --- | ---: | ---: | ---: | ---: |
| Surefire, all Maven modules | 315 | 0 | 0 | 0 |
| Failsafe, API integration | 61 | 0 | 0 | 0 |
| **Total** | **376** | **0** | **0** | **0** |

Surefire by module: API 309, common-events 5 and notification shell 1. Historical JaCoCo counters from the API package nodes in XML:

| Packages | Covered lines | Missed lines | Line coverage | Covered branches | Branch coverage |
| --- | ---: | ---: | ---: | ---: | ---: |
| `service` | 501 | 21 | **95.98%** | 126/151 | 83.44% |
| `domain` | 291 | 5 | **98.31%** | 84/101 | 83.17% |

Percentages were calculated as `covered / (covered + missed)`. **Do not apply these old percentages to the current main SHA without new JaCoCo evidence.**

Historical Redis paused latencies: **1,014 ms** for catalog and **1,023 ms** for public event GET. They are observations, **not** production SLOs or latency guarantees.

## Historic CI event register

| Run | SHA | Result | Historical interpretation |
| --- | --- | --- | --- |
| [#70](https://github.com/dab960405/tickeringsystem/actions/runs/42746676925) | `3054acf604e01fd8b4d18b1c909741e560b10274` | Failure | Spotless catalog cache formatting |
| [#71](https://github.com/dab960405/tickeringsystem/actions/runs/42747004968) | `93092b9a7696e0b1d0cb31868e3a567d0c121a6d` | Success | Format corrected |
| [#105](https://github.com/dab960405/tickeringsystem/actions/runs/42952420841) | `cab03e43900550359567517ddbd9aa269fc115dc` | Success | Runner pinned to Ubuntu 24.04 |
| [#106](https://github.com/dab960405/tickeringsystem/actions/runs/42953061576) | `a53514ec76c690dd8e34976425ff6458652485b1` | Failure | `RedisOutageIT` Spotless error; tests passed |
| [#107](https://github.com/dab960405/tickeringsystem/actions/runs/42954580181) | `24d6a514f1f8a4d467b1c457d12a478e24f75c36` | Success | Prior Redis F4 evidence, superseded in scope by later runs |
| [#108](https://github.com/dab960405/tickeringsystem/actions/runs/42955123807) | `7d65089181309fa1a8c2ca641e85f24d4f3a150b` | Success | ADR-014/decisions |
| [#109](https://github.com/dab960405/tickeringsystem/actions/runs/42955586010) | `ac6e7d061c2115ff6485937dcb371bfb25e8e55b` | Success | Local guide and HTTP example |
| [#116](https://github.com/dab960405/tickeringsystem/actions/runs/43046441594) | `aabc02301deda4b983c5f3e56af00ed4ecd717ec` | Success | Detailed historical API test/coverage evidence |
| [#117](https://github.com/dab960405/tickeringsystem/actions/runs/43048762317) | `c26a8cf5fa4b618ddd88063c05696bbe9a7ca43a` | Success | Subsequent documentation |
| [#118](https://github.com/dab960405/tickeringsystem/actions/runs/43264556420) | `244e998c6888f1f29e84c5dd2b6a27f8d8895e60` | Success | ADR-015 and correction of ADR-011 |
| [#154](https://github.com/dab960405/tickeringsystem/actions/runs/43543996946) | `06490392e86866094ee9dddbff450f4e76e646ad` | Success | Phase 2 authorization and Spotless evidence |
| #278 | `715af51fad107ede9e152e0ae7b63f151a806133` | Historical claim | V16, 388 API units and 140 integrations; use actual GitHub run link from dossier |
| #292 | `24be7cbe670e7076d8e6999a9d708ef4cad09fe1` | Historical claim | Lock audit; use dossier for exact run URL |
| [#315](https://github.com/dab960405/tickeringsystem/actions/runs/43654824223) | `9d11d83344b88007e2b5d89de698bf62899817c0` | Success | Event-cancellation rollback |
| [#317](https://github.com/dab960405/tickeringsystem/actions/runs/43655953752) | `0e6f5d21ec1665cef19f5145cfcdf97a97097da1` | Success | F3/F4 audit dossiers and 390/171 test baseline |

**Note:** The original historical register records CI #278/#292 by number and source SHA without verified GitHub run URLs. Do not invent those URLs; consult the historical dossier or GitHub Actions before citing them as direct links.

## CI stabilization #269–#281

- **#269** failed because `UserRepositoryIT`'s `@DataJpaTest` slice did not import `JpaAuditingConfig`. Commit `7629e51de62509a9fb1bab3f64070967f479dbfd` added auditing config and explicit `createdAt`/`updatedAt` assertions. In **#270**, that test passed and 387 units/140 integrations succeeded; the build was red only from Spotless formatting in other increments.
- **#280**, SHA `82032baf563c84b0d85315bfd6fa955ee4412b84`, succeeded with 388 API units/140 integrations, Spotless and JaCoCo.
- #280 nevertheless showed a test-context lifecycle warning: a cached `RedisOutageIT` Spring context kept an expiration scheduler active after dedicated PostgreSQL stopped, causing asynchronous access to a closed Hikari pool even though the Maven build succeeded.
- Commit `cc72f1bc3de90ed58f66cfb6da4c75b522208130` isolated expiration schedulers in that outage context. **#281** passed with no late access to `HikariPool-5`, `too many clients already` or unexpected scheduled-task error.
- `spring.test.context.cache.maxSize=4` was preserved. The CI evidence did not reproduce the connection exhaustion seen at #268.

## Historical public catalog cache increment — `889a5c5`

Commit `889a5c5521c6f47f0604002c2d0425e31f534031` was integrated into the old `dev` branch by fast-forward from `5e9616458230c0ec5da49194854ff26c7afb7cf0`. It added 60-second published-event/first-unfiltered-page metadata cache, live PostgreSQL availability, after-commit invalidation, `ResilientRedisCacheWriter` and `EventCatalogCacheIT` scenarios for TTL/hits/invalidation/filtered queries. The original commit's CI #43532844492 was reported successful; a later merged-tree CI was still required at the time. The subsequent H81 solution added reservation projections, reservation/order rate limits and venue invalidation, culminating in CI #286 above.

## Phase 2 authorization audit and formal closure (2026-11-13)

**Historical formal status: CLOSED with explicit recorded acceptance.** My authorization followed comparison of specification criteria with [the authorization matrix](phase-2/authorization-matrix.md), [ADR-021](adr/ADR-021-phase-2-authorization-resource-concealment.md), JWT-based ownership tests and CI evidence.

- The matrix classifies HTTP endpoints by method, functional role, ownership and expected response.
- ADR-021 maps foreign-owned and nonexistent private resources to concealed 404 while retaining 403 for missing functional roles.
- `EventAuthorizationService` throws `ResourceNotFoundException` for an organizer accessing another organizer's event. ADMIN retains global access; nonexistent events still become 404 from the business service.
- `AuthenticationFlowIT` uses real JWTs for two separate organizers and for two buyers to prove foreign-event and foreign-reservation/order denial while legitimate owners retain access.

Historical individual commits:

| SHA | Original contribution |
| --- | --- |
| `4ba7117c594e315e775247abe6ba6b0b0a6ddad3` | Organizer JWT isolation integration test |
| `f72fbe1d86646d4c827442c83b1693cdce4375cc` | Ownership concealment unit test |
| `6890df100902b432fab06c5c251573a276782bbb` | Foreign organizer event concealment implementation |
| `40007149a5a53415f8e7aedd646f6278c96057b6` | Initial HTTP authorization matrix |
| `b281bebf8df5c79e5b04a5b035133b445fae0385` | ADR-021 |
| `de05bc43ca7b512ebf677f442794a0d8ad5916f5` | Decisions register |
| `3631e0407d1c92d43f5b23314b943a7a127fa9ec` | Two-buyer real-JWT order/reservation isolation |
| `57246b3722f323c37a4f8f9e8e203bb5c8223877` | Updated matrix |
| `87d92f5a0f9c9c034c1b7aa910eb86d5289c81c0` | ADR-021 evidence |
| `75f69668859be13c3a5f8a76b5ddb98e892a4377` | README/progress correction |

The original acceptance wording in specification `22 requires a role-test matrix and proof one buyer cannot act on another buyer's resources. It does **not** demand a single exhaustive method × role × state Cartesian test suite. That broader suite remains an authorized **non-blocking improvement**, not an invented closing criterion.

### CI #154 and Spotless stabilization, historical

[#154](https://github.com/dab960405/tickeringsystem/actions/runs/43543996946) completed `success` on `06490392e86866094ee9dddbff450f4e76e646ad` (old `dev`) after three separate format commits:
- `612ed9e2cba51ff2a392e96f01958256270be16a` formatted `AuthenticationFlowIT.java`.
- `460506a560470b4e96aba896046798db9f84f593` formatted `EventAuthorizationServiceTest.java`.
- `06490392e86866094ee9dddbff450f4e76e646ad` formatted `EventAuthorizationService.java`.

CI #154 ran **479 tests** (373 `ticketing-api`, 5 `common-events`, 1 `notification-service` Surefire = 379; API Failsafe = 100), zero failures/errors/skips; JaCoCo/Spotless and report uploads succeeded. Historical [run #43545520476](https://github.com/dab960405/tickeringsystem/actions/runs/43545520476) also validated HEAD `7146517ef80f3fe350a57d00e272f66b59ffc923` with successful Maven/coverage/Spotless and 100 API integration tests.

A later document-only HEAD `c25e0d323edf32e86b3590df0131d0fe87181b29` differed from the code SHA only in this progress file; its own CI was required before calling that newer HEAD verified. The Phase 2 closure approval remained an independent recorded decision, not a consequence of CI.

## 2026-11-14 closure dossier preparation

At this checkpoint, I authorized preparation and technical validation of F3/F4, without accepting the outstanding architectural decisions. [F3-01](phase-3/F3-01-closure-review.md), [ADR-024](adr/ADR-024-event-cancellation-transactional-exception.md), the ERD up to V16 and [F4-05](phase-4/F4-05-closure-review.md) were assembled.

The rollback regression was added in `4d381899`, SQL fixture repaired in `c18d9f2` and stock baseline assertion corrected in `9d11d833`. CI #313 failed on fixture SQL; #314 failed on an incorrect initial inventory expectation. [CI #315](https://github.com/dab960405/tickeringsystem/actions/runs/43654824223) succeeded with 390 units, 171 integrations and `EventGuardConcurrencyIT` 10/10. [CI #317](https://github.com/dab960405/tickeringsystem/actions/runs/43655953752) succeeded with 390 units, 171 integrations, `OrderPaymentFlowIT` 36/36, `OperationWorkerIT` 12/12, JaCoCo and Spotless.

The [double-check policy](engineering-decision-verification.md) was applied to ADR-024 (Spring Framework, PostgreSQL and Spring Modulith) and ADR-022 (PostgreSQL, Java HMAC and IETF RFC 9110), and cross-referenced in CI #318. **None of these technical recommendations constitutes ADR acceptance or a phase closure.**

## Technical debt and deferred scope

1. **ADR-022 / H84-01:** Immutable provider reference and distinct HMAC-signed event for early refund reevaluation; no automatic financial reconciliation. Pending historical acceptance decision in issue #6. Later same-job recovery regression was implemented; verify final SHA.
2. **ADR-024 / AUD-05:** EventCancellationService's narrow transactional exception and additional cross-package accesses need explicit dispositions. Pending historical acceptance decision in issue #5.
3. **AUD-03, AUD-10, AUD-12 and BACK-01:** HTTP 201 Location semantics, HTTP correlation/MDC, additional operation-cycle requirements and case-insensitive concurrent ticket-name uniqueness. See [pending decisions](audit/PENDING-DECISIONS.md).
4. **Known hardening:** Refresh tokens are not rotated on every refresh and webhooks have no timestamp-based replay expiry. These are documented risks of the SIMULATED portfolio, not claims of production payment security.
5. **Phase 5 remains blocked:** Functional outbox publishing, Kafka, notification consumers and MongoDB persistence require later explicit authorization.

## Local evidence, limitations and next actions

- PostgreSQL/Redis integration tests use Docker/Testcontainers in GitHub Actions. The actual 2026-11-15 local [34-check smoke walkthrough](LOCAL_RUN.md) exists and must be distinguished from older claims that no local testing had occurred.
- [flow.http](flow.http) is a manual sample, **not** run automatically in CI. The HMAC signature must be generated over the exact JSON bytes.
- [Historical adversarial report](ADVERSARIAL_TESTING.md) contains reproducible red observations from an earlier SHA. Later production regressions were committed; the historical report was intentionally not overwritten.
- Angular and Python are part of the **current** CI, in addition to Java. A passing workflow still does not establish a full production penetration test, accessibility audit or mathematical proof of concurrency.
- Before closing F3/F4, review exact main HEAD and complete green CI, the current acceptance matrices, all relevant regression test XML, and the historical independent-review decision on ADR-024 and ADR-022 in that order. I would then authorize each phase's formal closure separately.
- **Do not implement Phase 5.** Its design may be reviewed and a readiness document prepared, but Kafka/outbox/Mongo functional implementation stays blocked.

## Reference commands (safe local checkout)

```bash
git status --short
git fetch origin main
git switch main
git pull --ff-only origin main
git rev-parse HEAD
./mvnw -B clean verify
(cd frontend && npm ci && npm test && npm run build && npm run format:check)
python3 -m unittest discover -s frontend -p 'test_*.py' -v
python3 -m unittest discover -s scripts -p 'test_*.py' -v
```

Review uncommitted local changes before switching/pulling. Do not delete Docker volumes or issue destructive database commands. **Only main is maintained; historical dev references are not workflow instructions.**

## Phase 4 closure candidate — 2026-11-28 (superseding current-state update)

**Verified code:** [`7168d38340b144be4308ff2d84566dd7d2aaa209`](https://github.com/dab960405/tickeringsystem/commit/7168d38340b144be4308ff2d84566dd7d2aaa209) on temporary `fix/phase4-closure`; permanent `main` remains at `1004796aac99e2f974ff37bf9b9e3c5bb46ece3c`. [CI #365](https://github.com/dab960405/tickeringsystem/actions/runs/46196577183) SUCCESS for Java, Angular and Python. API Surefire 410/410, Failsafe 198/198, OperationWorkerIT 16/16, OrderPaymentFlowIT 37/37; no failures, errors or skips; Spotless 228 API files clean, Maven clean verify/JaCoCo green. Angular 19/19, production build, Prettier and Chrome direct/reload route smoke (assets HTTP 200); Python 11+3 passed. These are CI results, not fresh local or full paid-order browser E2E tests. A subsequent documentation SHA needs its own CI.

**Verified RED/GREEN:** [#359 RED](https://github.com/dab960405/tickeringsystem/actions/runs/46195600873) reproduced PAID -> REFUNDED on stale event/job replacement (195/196 integrations); [98bd151 / #361 GREEN](https://github.com/dab960405/tickeringsystem/actions/runs/46195871178) serialized APPLY per provider event and checked durable dispositions across generations/cycles (196/196). [#363 RED](https://github.com/dab960405/tickeringsystem/actions/runs/46196219387) reproduced fencing reset (1 rather than >2; 197/198 integrations); concurrent same-event cycles test passed. [7168d38 / #365 GREEN](https://github.com/dab960405/tickeringsystem/actions/runs/46196577183) allocates the next token from MAX over participation job generations under the existing effective-job lock, with overflow failure via Math.incrementExact. Three new permanent integration tests. No migrations, external APIs or dependencies changed.

**Governance:** F3 was formally closed by the explicitly bounded owner-delegated exception ADR-027, not by independent approval. At this checkpoint, F4 remained OPEN; issue #6 and PR #7 recorded the earlier independent-review requirement on H75–H84, ADR-022 and ADR-028 (including AUD-05 and H78/AUD-12). F5 remains BLOCKED. At that point, the evidence did not authorize integration.

## Final technical candidate update — 2026-11-28

[CI #369 RED](https://github.com/dab960405/tickeringsystem/actions/runs/46197435532) at `5a274aae0ea101e4dae5b0b1a6022d5ff580e638`: 198/199 integrations, one SQLSTATE 55P03 lock timeout in `should_skipLockedJobDuringClaimAndRetryAfterRelease`. [CI #371 GREEN](https://github.com/dab960405/tickeringsystem/actions/runs/46197999259) at [`d97527f4b1886ab8dfeaf466918617df83aa977f`](https://github.com/dab960405/tickeringsystem/commit/d97527f4b1886ab8dfeaf466918617df83aa977f): all Java/Angular/Python jobs SUCCESS; API units 410/410, integrations 199/199, OperationWorkerIT 17/17, OrderPaymentFlowIT 37/37, zero failures/errors/skips, Spotless 228 API files clean, coverage gates passed. Angular 19/19, Chrome direct/reload asset smoke HTTP 200 and Prettier; Python 11+3 tests. CI #367 already verified the preceding consolidated documentation commit. Four permanent integration regressions added versus the original main baseline, with three demonstrated defects corrected. These are CI results, not a new local or full purchase browser E2E execution.

ADR-018 claim-lock discrepancy is technically corrected: CLAIM uses `FOR UPDATE OF j SKIP LOCKED`, returns empty without creating an execution when the row is contended, and can claim successfully after release. An absent job also returns empty in CLAIM; REPLACE retains its previous blocking lock and absent-job error. RENEW, failure recording, APPLY/PROJECT, fencing and timeouts are unchanged. [PostgreSQL 17 SELECT locking clause](https://www.postgresql.org/docs/17/sql-select.html#SQL-FOR-UPDATE-SHARE), [explicit locking](https://www.postgresql.org/docs/17/explicit-locking.html), [Spring Framework 6.2 propagation](https://docs.spring.io/spring-framework/reference/6.2/data-access/transaction/declarative/tx-propagation.html). SKIP LOCKED concerns row contention only, not table locks or fairness. No public API, dependency or migration change. This evidence supersedes prior pending claim-lock correction text; the independent conformance review still applies.

**Historical review gate (before ADR-029):** H78/AUD-12 original subsequent-cycle activation requirement remains unavailable; no production activation beyond the initial cycle is claimed. ADR-022 and ADR-028 (bounded AUD-05 including PE lock) remain PROPOSED. Independent H75–H84 verdict in issue #6 and formal closure remained required at that checkpoint. F3's ADR-027 exception is not extended. F4 OPEN; F5 BLOCKED. The documentation-only successor of the verified code SHA needs its own CI before integration. No merge or phase closure implied.


## Historical Phase 4 closure record (2026-11-28)

I accepted the bounded Phase 4 decisions under ADR-029. [CI #376](https://github.com/dab960405/tickeringsystem/actions/runs/46202313027) verified the integrated `main@7933874e1ded881ef3e9e1b5962a72689eab54d5`; [issue #6](https://github.com/dab960405/tickeringsystem/issues/6#issuecomment-7247643023) records formal closure. No independent review was performed. H78 production later-cycle activation remains deferred; the original detailed criterion is unavailable. Phase 5 remains unauthorized under ADR-023 and ADR-030.

## Current closure record — Phase 5

I closed Phase 5 on 2026-11-29 and authorized Phase 6 on `main@52271f1d8764397ee5ac1b899d2562cb9ba6c186` ([CI #411](https://github.com/dab960405/tickeringsystem/actions/runs/46274975303)). At that closure checkpoint Phase 6 had not begun. For the subsequent Phase 6 decision, see [owner closure](phase-6/F6-11-owner-closure-2026-12-04.md). No new runtime tests were claimed by the original closure documentation reconciliation.
