# ADR-028 — Phase 4 operation boundaries and recovery scope

I investigated recovery across job generations and cycles, then accepted the narrow coordination and scope decisions documented below. The evidence distinguishes corrections from deferred functionality.

- Date: 2026-11-28.
- Status: ACCEPTED within the scope recorded in ADR-029, 2026-11-28; no independent review performed.
- Related: ADR-016/018/019/022/024/026, [F4-06](../phase-4/F4-06-remaining-decisions-review.md), [issue #6](https://github.com/dab960405/tickeringsystem/issues/6).
- Source baseline: [1004796](https://github.com/dab960405/tickeringsystem/commit/1004796aac99e2f974ff37bf9b9e3c5bb46ece3c); regression candidate: [5c38a57](https://github.com/dab960405/tickeringsystem/commit/5c38a57b8dfdf4c377654289730f3ec50dc6252d).

## Context and alternatives

H78's detailed 03-E source is not available in the repository history according to [F4-00](../phase-4/F4-00-baseline.md). The original specification sections 10, 11 and 22 require simulated payments, safe reservation and Redis operations, not a public cycle-management workflow. Accepted ADR-018 additionally supports multiple persistent cycles, generations, recovery and semantic identities. It does not define a new-cycle business trigger. Do not silently replace it or claim the original H78 criterion was recovered.

Options for H78: initial-cycle activation and technical recovery/replacement; a separately authorized internal later-cycle trigger; public/admin endpoints. I accepted the first for this release under ADR-029. Production later-cycle activation is deferred, not implemented. The original detailed requirement remains unavailable; reopen if recovered evidence conflicts.

For H84-01, retain ADR-022's stable provider operation reference/digest, HTTP 409 on incompatible evidence, early refund NO_OP and subsequent independently signed event for legitimate reevaluation. Reject silent null-reference enrichment and automatic reconciliation for this scope. This preserves immutable evidence, not real financial settlement. ADR-022 is accepted under ADR-029.

For AUD-05, accept four precise coordination/read boundaries below and the event-specific PE lock over a broad exemption or a cross-module refactor that alters the physical transaction. Module-owned interfaces remain a viable alternative if required by future evidence; interfaces must share the existing transaction and preserve the same locks.

## Boundaries and invariants

| Path | Accepted bounded exception | Invariant and revisit trigger |
| --- | --- | --- |
| ProviderEventInboxService.requireOrder | Order existence read in RX only | No business mutation; provider identity/operation/event append-only; review if FK or order lifecycle changes |
| PaymentOperationService.findEventIdForOrder | Identifier-only discovery across orders/reservations/ticket types | Acquire E before J/XA and preserve under-lock commercial validation; review if mutable relationship assumptions change |
| PaymentOperationService.loadCommercialEvidence | Read-only order/payment status snapshot for PROJECT | No commercial callback or financial invention; K updated under current fencing; review if projection semantics change |
| OperationJobService.lockJob | Join immutable provider evidence; CLAIM uses FOR UPDATE OF j SKIP LOCKED; REPLACE uses FOR UPDATE OF j | J before XA; retain effective-job and lease checks; implicit FK and table locks must remain compatible |
| PaymentOperationService.apply | Event-specific PE FOR NO KEY UPDATE and committed outcome lookup across participations/jobs | E → PE → J → XA; no provider payload mutation; preserve KEY SHARE compatibility and revalidate current execution |

No blanket permission for direct foreign writes. Existing ADR-024/026 exceptions remain untouched. All accepted ADR-016 lock order and rollback requirements remain in force.

## Verified recovery corrections

1. **Stale event replay across job replacement:** the historical check used job_id, allowing an already-evaluated early refund to be reprocessed after capture. CI #359 reproduced REFUNDED instead of PAID. The correction locks the immutable provider-event row with FOR NO KEY UPDATE before J/XA (E → PE → J → XA), then queries durable APPLIED/NO_OP dispositions across all participations/jobs for that event. A new distinct signed provider event remains eligible; no new financial evidence is fabricated. CI #361 passed.
2. **Fencing reset across generations:** CI #363 reproduced a replacement token of 1 after token 2. The correction computes Math.incrementExact(MAX(fencing_token)) across the participation's retained job history under the effective-job lock. It also handles pre-existing reset counters, unlike seeding only new replacements. CI #365 passed. Requires preserved job history, READ COMMITTED visibility and the single-effective-job constraint; any retention or lock protocol change requires review.
3. **Concurrent same-event cycles:** test uses two SQL-created participations of one event, one semantic identity and ticket, APPLIED/NO_OP and two completed projections. CI #363/#365 passed. This proves the tested invariant, not a production subsequent-cycle activation mechanism.

The APPLY provider-event lock is an additional specific cross-module coordination boundary for AUD-05: no payload mutation, no arbitrary provider write, no new schema. FOR NO KEY UPDATE conflicts with another APPLY lock while allowing KEY SHARE FK checks. Review the full transaction including implicit FK locks; do not claim exhaustive interleaving proof. [PostgreSQL 17 READ COMMITTED](https://www.postgresql.org/docs/17/transaction-iso.html) supports the visibility assumptions. The accepted ADR-016/018 requirements remain in force; this bounded supplement records observed implementation and does not retroactively approve a new business scope.

## External verification (primary and independent sources consulted 2026-11-28)

| Mechanism | Sources | Application and limits |
| --- | --- | --- |
| Idempotent retries and stable intent | Malcolm Featonby, [Making retries safe with idempotent APIs, Amazon Builders' Library](https://aws.amazon.com/builders-library/making-retries-safe-with-idempotent-APIs/); [PostgreSQL 17 INSERT / ON CONFLICT](https://www.postgresql.org/docs/17/sql-insert.html) and [unique constraints](https://www.postgresql.org/docs/17/ddl-constraints.html) | A new technical job identifier is not a new caller intent; persist stable identity and detect conflicting evidence. Database uniqueness alone does not prevent repeated callbacks. |
| Fencing | Martin Kleppmann, [How to do distributed locking (2016)](https://martin.kleppmann.com/2016/02/08/how-to-do-distributed-locking.html); [PostgreSQL 17 explicit locking](https://www.postgresql.org/docs/17/explicit-locking.html) | Monotonically increasing fences must be checked by the protected resource; a lease alone is not sufficient. Verify the scope of fencing tokens against the participation projection key, not merely a job's local counter. |
| Transaction ownership and modularity | [Spring Framework 6.2 transaction propagation](https://docs.spring.io/spring-framework/reference/6.2/data-access/transaction/declarative/tx-propagation.html); [PostgreSQL 17 SELECT locking clause](https://www.postgresql.org/docs/17/sql-select.html); [Spring Modulith 1.4 verification](https://docs.spring.io/spring-modulith/reference/1.4/verification.html) | REQUIRED participates in the physical transaction; OF j limits explicit row locking to the job in the join, not all possible locks. Modulith guidance favors module APIs and acyclic dependencies; it is a design reference, not a claim this project uses or passes Modulith. |
| Signed evidence and conflict | [Java 21 Mac](https://docs.oracle.com/en/java/javase/21/docs/api/java.base/javax/crypto/Mac.html), [MessageDigest](https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/security/MessageDigest.html); [IETF RFC 9110 section 15.5.10](https://www.rfc-editor.org/rfc/rfc9110.html#section-15.5.10) | HMAC authenticates payload integrity, not chronological freshness; conflicts in immutable evidence are consistent with HTTP 409. Sources do not select Ticketing's refund policy. |

## Acceptance and consequences

CI #365 passed on the exact code SHA; the consolidated documentation SHA requires its own CI. Retain all existing tests. For a demonstrated defect, use RED -> GREEN and full Maven verify with PostgreSQL/Redis Testcontainers; do not skip checks or change applied migrations. I accepted H78 scope, ADR-022 and the bounded AUD-05 exceptions under ADR-029. Preserve the risks, tests and reopening triggers.

## Phase 4 closure candidate — 2026-11-28 (superseding current-state update)

**Verified code:** [`7168d38340b144be4308ff2d84566dd7d2aaa209`](https://github.com/dab960405/tickeringsystem/commit/7168d38340b144be4308ff2d84566dd7d2aaa209) on temporary `fix/phase4-closure`; permanent `main` remains at `1004796aac99e2f974ff37bf9b9e3c5bb46ece3c`. [CI #365](https://github.com/dab960405/tickeringsystem/actions/runs/46196577183) SUCCESS for Java, Angular and Python. API Surefire 410/410, Failsafe 198/198, OperationWorkerIT 16/16, OrderPaymentFlowIT 37/37; no failures, errors or skips; Spotless 228 API files clean, Maven clean verify/JaCoCo green. Angular 19/19, production build, Prettier and Chrome direct/reload route smoke (assets HTTP 200); Python 11+3 passed. These are CI results, not fresh local or full paid-order browser E2E tests. A subsequent documentation SHA needs its own CI.

**Verified RED/GREEN:** [#359 RED](https://github.com/dab960405/tickeringsystem/actions/runs/46195600873) reproduced PAID -> REFUNDED on stale event/job replacement (195/196 integrations); [98bd151 / #361 GREEN](https://github.com/dab960405/tickeringsystem/actions/runs/46195871178) serialized APPLY per provider event and checked durable dispositions across generations/cycles (196/196). [#363 RED](https://github.com/dab960405/tickeringsystem/actions/runs/46196219387) reproduced fencing reset (1 rather than >2; 197/198 integrations); concurrent same-event cycles test passed. [7168d38 / #365 GREEN](https://github.com/dab960405/tickeringsystem/actions/runs/46196577183) allocates the next token from MAX over participation job generations under the existing effective-job lock, with overflow failure via Math.incrementExact. Three new permanent integration tests. No migrations, external APIs or dependencies changed.

**Historical checkpoint:** the prior closure candidate required a separate acceptance decision. The final decision and CI are recorded below.

## Final technical candidate update — 2026-11-28

[CI #369 RED](https://github.com/dab960405/tickeringsystem/actions/runs/46197435532) at `5a274aae0ea101e4dae5b0b1a6022d5ff580e638`: 198/199 integrations, one SQLSTATE 55P03 lock timeout in `should_skipLockedJobDuringClaimAndRetryAfterRelease`. [CI #371 GREEN](https://github.com/dab960405/tickeringsystem/actions/runs/46197999259) at [`d97527f4b1886ab8dfeaf466918617df83aa977f`](https://github.com/dab960405/tickeringsystem/commit/d97527f4b1886ab8dfeaf466918617df83aa977f): all Java/Angular/Python jobs SUCCESS; API units 410/410, integrations 199/199, OperationWorkerIT 17/17, OrderPaymentFlowIT 37/37, zero failures/errors/skips, Spotless 228 API files clean, coverage gates passed. Angular 19/19, Chrome direct/reload asset smoke HTTP 200 and Prettier; Python 11+3 tests. CI #367 already verified the preceding consolidated documentation commit. Four permanent integration regressions added versus the original main baseline, with three demonstrated defects corrected. These are CI results, not a new local or full purchase browser E2E execution.

ADR-018 claim-lock discrepancy is technically corrected: CLAIM uses `FOR UPDATE OF j SKIP LOCKED`, returns empty without creating an execution when the row is contended, and can claim successfully after release. An absent job also returns empty in CLAIM; REPLACE retains its previous blocking lock and absent-job error. RENEW, failure recording, APPLY/PROJECT, fencing and timeouts are unchanged. [PostgreSQL 17 SELECT locking clause](https://www.postgresql.org/docs/17/sql-select.html#SQL-FOR-UPDATE-SHARE), [explicit locking](https://www.postgresql.org/docs/17/explicit-locking.html), [Spring Framework 6.2 propagation](https://docs.spring.io/spring-framework/reference/6.2/data-access/transaction/declarative/tx-propagation.html). SKIP LOCKED concerns row contention only, not table locks or fairness. No public API, dependency or migration change. This evidence supersedes prior pending claim-lock correction text; the independent conformance review still applies.

**Final disposition:** Phase 4 was closed on 2026-11-28 under ADR-029, following [CI #376](https://github.com/dab960405/tickeringsystem/actions/runs/46202313027) on `main@7933874e1ded881ef3e9e1b5962a72689eab54d5`. See [closure record](https://github.com/dab960405/tickeringsystem/issues/6#issuecomment-7247643023). No independent review was performed. I accepted the bounded scope and residual risks. H78 later-cycle production activation remains deferred; Phase 5 is not authorized.

## Current closure evidence

Phase 4 was closed on 2026-11-28 under ADR-029, following [CI #376](https://github.com/dab960405/tickeringsystem/actions/runs/46202313027) on `main@7933874e1ded881ef3e9e1b5962a72689eab54d5`. See [closure record](https://github.com/dab960405/tickeringsystem/issues/6#issuecomment-7247643023). No independent review was performed. I accepted the bounded scope and residual risks.
