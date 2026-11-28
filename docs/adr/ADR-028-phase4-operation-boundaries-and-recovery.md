# ADR-028 — Phase 4 operation boundaries and recovery scope

- Date: 2026-11-28.
- Status: PROPOSED for independent Phase 4 Tech Lead review; owner authorized the developer to resolve H78, H84-01 and residual AUD-05. This is not an independent verdict, not an ADR-027 extension, and not phase closure.
- Related: ADR-016/018/019/022/024/026, [F4-06](../phase-4/F4-06-remaining-decisions-review.md), [issue #6](https://github.com/dab960405/tickeringsystem/issues/6).
- Source baseline: [1004796](https://github.com/dab960405/tickeringsystem/commit/1004796aac99e2f974ff37bf9b9e3c5bb46ece3c); regression candidate: [5c38a57](https://github.com/dab960405/tickeringsystem/commit/5c38a57b8dfdf4c377654289730f3ec50dc6252d).

## Context and alternatives

H78's detailed 03-E source is not available in the repository history according to [F4-00](../phase-4/F4-00-baseline.md). The original specification sections 10, 11 and 22 require simulated payments, safe reservation and Redis operations, not a public cycle-management workflow. Accepted ADR-018 additionally supports multiple persistent cycles, generations, recovery and semantic identities. It does not define a new-cycle business trigger. Do not silently replace it or claim the original H78 criterion was recovered.

Options for H78: retain initial-cycle-only activation and support technical job recovery/replacement; implement a separately authorized internal subsequent-cycle trigger with explicit eligibility/authority/locking; or expose new public/admin endpoints. Select the first as the developer's owner-authorized **scope proposal** for the simulated portfolio unless the original H78 criterion or independent reviewer requires more. Preserve existing schema and cross-cycle idempotency test; do not add speculative endpoints, schedulers or SQL mutations. Any mandatory subsequent-cycle activation remains a blocker until its requirements and tests are agreed.

For H84-01, retain ADR-022's stable provider operation reference/digest, HTTP 409 on incompatible evidence, early refund NO_OP and subsequent independently signed event for legitimate reevaluation. Reject silent null-reference enrichment and automatic reconciliation for this scope. This preserves immutable evidence, not real financial settlement. ADR-022 remains PROPOSED pending independent review.

For AUD-05, prefer four precise coordination/read boundaries below over a broad exemption or a cross-module refactor that alters the physical transaction. Module-owned interfaces remain a viable alternative if required by review; interfaces must share the existing transaction and preserve the same locks.

## Boundaries and invariants

| Path | Proposed exception | Invariant and revisit trigger |
| --- | --- | --- |
| ProviderEventInboxService.requireOrder | Order existence read in RX only | No business mutation; provider identity/operation/event append-only; review if FK or order lifecycle changes |
| PaymentOperationService.findEventIdForOrder | Identifier-only discovery across orders/reservations/ticket types | Acquire E before J/XA and preserve under-lock commercial validation; review if mutable relationship assumptions change |
| PaymentOperationService.loadCommercialEvidence | Read-only order/payment status snapshot for PROJECT | No commercial callback or financial invention; K updated under current fencing; review if projection semantics change |
| OperationJobService.lockJob | Join immutable provider evidence in claim/replacement with explicit FOR UPDATE OF j | J before XA; retain effective-job and lease checks; implicit FK and table locks still require review |

No blanket permission for direct foreign writes. Existing ADR-024/026 exceptions remain untouched. All accepted ADR-016 lock order and rollback requirements remain in force.

## Verified recovery corrections (candidate implementation)

1. **Stale event replay across job replacement:** the historical check used job_id, allowing an already-evaluated early refund to be reprocessed after capture. CI #359 reproduced REFUNDED instead of PAID. The correction locks the immutable provider-event row with FOR NO KEY UPDATE before J/XA (E → PE → J → XA), then queries durable APPLIED/NO_OP dispositions across all participations/jobs for that event. A new distinct signed provider event remains eligible; no new financial evidence is fabricated. CI #361 passed.
2. **Fencing reset across generations:** CI #363 reproduced a replacement token of 1 after token 2. The correction computes Math.incrementExact(MAX(fencing_token)) across the participation's retained job history under the effective-job lock. It also handles pre-existing reset counters, unlike seeding only new replacements. CI #365 passed. Requires preserved job history, READ COMMITTED visibility and the single-effective-job constraint; any retention or lock protocol change requires review.
3. **Concurrent same-event cycles:** test uses two SQL-created participations of one event, one semantic identity and ticket, APPLIED/NO_OP and two completed projections. CI #363/#365 passed. This proves the tested invariant, not a production subsequent-cycle activation mechanism.

The APPLY provider-event lock is an additional specific cross-module coordination boundary for AUD-05: no payload mutation, no arbitrary provider write, no new schema. FOR NO KEY UPDATE conflicts with another APPLY lock while allowing KEY SHARE FK checks. Review the full transaction including implicit FK locks; do not claim exhaustive interleaving proof. [PostgreSQL 17 READ COMMITTED](https://www.postgresql.org/docs/17/transaction-iso.html) supports the visibility assumptions. The accepted ADR-016/018 requirements remain in force; this proposed supplement records observed implementation and does not retroactively approve a new business scope.

## External verification (primary and independent sources consulted 2026-11-28)

| Mechanism | Sources | Application and limits |
| --- | --- | --- |
| Idempotent retries and stable intent | Malcolm Featonby, [Making retries safe with idempotent APIs, Amazon Builders' Library](https://aws.amazon.com/builders-library/making-retries-safe-with-idempotent-APIs/); [PostgreSQL 17 INSERT / ON CONFLICT](https://www.postgresql.org/docs/17/sql-insert.html) and [unique constraints](https://www.postgresql.org/docs/17/ddl-constraints.html) | A new technical job identifier is not a new caller intent; persist stable identity and detect conflicting evidence. Database uniqueness alone does not prevent repeated callbacks. |
| Fencing | Martin Kleppmann, [How to do distributed locking (2016)](https://martin.kleppmann.com/2016/02/08/how-to-do-distributed-locking.html); [PostgreSQL 17 explicit locking](https://www.postgresql.org/docs/17/explicit-locking.html) | Monotonically increasing fences must be checked by the protected resource; a lease alone is not sufficient. Verify the scope of fencing tokens against the participation projection key, not merely a job's local counter. |
| Transaction ownership and modularity | [Spring Framework 6.2 transaction propagation](https://docs.spring.io/spring-framework/reference/6.2/data-access/transaction/declarative/tx-propagation.html); [PostgreSQL 17 SELECT locking clause](https://www.postgresql.org/docs/17/sql-select.html); [Spring Modulith 1.4 verification](https://docs.spring.io/spring-modulith/reference/1.4/verification.html) | REQUIRED participates in the physical transaction; OF j limits explicit row locking to the job in the join, not all possible locks. Modulith guidance favors module APIs and acyclic dependencies; it is a design reference, not a claim this project uses or passes Modulith. |
| Signed evidence and conflict | [Java 21 Mac](https://docs.oracle.com/en/java/javase/21/docs/api/java.base/javax/crypto/Mac.html), [MessageDigest](https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/security/MessageDigest.html); [IETF RFC 9110 section 15.5.10](https://www.rfc-editor.org/rfc/rfc9110.html#section-15.5.10) | HMAC authenticates payload integrity, not chronological freshness; conflicts in immutable evidence are consistent with HTTP 409. Sources do not select Ticketing's refund policy. |

## Acceptance and consequences

CI #365 passed on the exact code SHA; the consolidated documentation SHA requires its own CI. Retain all existing tests. For a demonstrated defect, use RED -> GREEN and full Maven verify with PostgreSQL/Redis Testcontainers; do not skip checks or change applied migrations. Final independent review must resolve H78 scope, ADR-022 and these narrow AUD-05 exceptions and review the verified corrections and residual limitations. Owner authorization to work is not an independent Tech Lead verdict. F4 remains OPEN and F5 BLOCKED; no merge or Kafka implementation in this ADR.

## Phase 4 closure candidate — 2026-11-28 (superseding current-state update)

**Verified code:** [`7168d38340b144be4308ff2d84566dd7d2aaa209`](https://github.com/dab960405/tickeringsystem/commit/7168d38340b144be4308ff2d84566dd7d2aaa209) on temporary `fix/phase4-closure`; permanent `main` remains at `1004796aac99e2f974ff37bf9b9e3c5bb46ece3c`. [CI #365](https://github.com/dab960405/tickeringsystem/actions/runs/46196577183) SUCCESS for Java, Angular and Python. API Surefire 410/410, Failsafe 198/198, OperationWorkerIT 16/16, OrderPaymentFlowIT 37/37; no failures, errors or skips; Spotless 228 API files clean, Maven clean verify/JaCoCo green. Angular 19/19, production build, Prettier and Chrome direct/reload route smoke (assets HTTP 200); Python 11+3 passed. These are CI results, not fresh local or full paid-order browser E2E tests. A subsequent documentation SHA needs its own CI.

**Verified RED/GREEN:** [#359 RED](https://github.com/dab960405/tickeringsystem/actions/runs/46195600873) reproduced PAID -> REFUNDED on stale event/job replacement (195/196 integrations); [98bd151 / #361 GREEN](https://github.com/dab960405/tickeringsystem/actions/runs/46195871178) serialized APPLY per provider event and checked durable dispositions across generations/cycles (196/196). [#363 RED](https://github.com/dab960405/tickeringsystem/actions/runs/46196219387) reproduced fencing reset (1 rather than >2; 197/198 integrations); concurrent same-event cycles test passed. [7168d38 / #365 GREEN](https://github.com/dab960405/tickeringsystem/actions/runs/46196577183) allocates the next token from MAX over participation job generations under the existing effective-job lock, with overflow failure via Math.incrementExact. Three new permanent integration tests. No migrations, external APIs or dependencies changed.

**Governance:** F3 was formally closed by the explicitly bounded owner-delegated exception ADR-027, not by independent approval. F4 remains OPEN; issue #6 and PR #7 require an independent verdict on H75–H84, ADR-022 and ADR-028 (including AUD-05 and H78/AUD-12). F5 remains BLOCKED. No merge is authorized by this developer evidence.
