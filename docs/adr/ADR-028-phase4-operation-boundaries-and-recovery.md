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

## New regression candidate: stale provider event after job replacement

Static inspection of PaymentOperationService.apply shows that durable APPLIED/NO_OP detection is scoped to job_id. OperationJobService.replace creates a new job ID under the same participation and provider event; SemanticApplicationService calls the business callback before comparing the persisted digest. Therefore an early REFUNDED event with a committed NO_OP may be re-evaluated after a later capture if its job is replaced, despite there being no new signed event. This is a **candidate defect**, not a reproduced failure yet.

A test-only commit adds should_notReapplyEarlyRefundWhenItsJobIsReplacedAfterCapture to OperationWorkerIT: early NO_OP -> later capture -> replace job -> assert PAID/SUCCEEDED, one ticket, NO_OP, completed projection and stale execution fenced. It uses existing production methods and PostgreSQL Testcontainers fixtures. RED is not yet observed. Do not implement a production fix until CI confirms the failure and its cause. A potential repair is to scope the committed-outcome check to stable provider-event identity across job generations, with serialization/revalidation consistent with ADR-016; do not suppress a distinct signed event. Evaluate cross-cycle concurrent execution and projection-token monotonicity across replacement generations before selecting a fix. Keep existing semantic identity constraints; do not assume this SQL change alone solves all interleavings.

## External verification (primary and independent sources consulted 2026-11-28)

| Mechanism | Sources | Application and limits |
| --- | --- | --- |
| Idempotent retries and stable intent | Malcolm Featonby, [Making retries safe with idempotent APIs, Amazon Builders' Library](https://aws.amazon.com/builders-library/making-retries-safe-with-idempotent-APIs/); [PostgreSQL 17 INSERT / ON CONFLICT](https://www.postgresql.org/docs/17/sql-insert.html) and [unique constraints](https://www.postgresql.org/docs/17/ddl-constraints.html) | A new technical job identifier is not a new caller intent; persist stable identity and detect conflicting evidence. Database uniqueness alone does not prevent repeated callbacks. |
| Fencing | Martin Kleppmann, [How to do distributed locking (2016)](https://martin.kleppmann.com/2016/02/08/how-to-do-distributed-locking.html); [PostgreSQL 17 explicit locking](https://www.postgresql.org/docs/17/explicit-locking.html) | Monotonically increasing fences must be checked by the protected resource; a lease alone is not sufficient. Verify the scope of fencing tokens against the participation projection key, not merely a job's local counter. |
| Transaction ownership and modularity | [Spring Framework 6.2 transaction propagation](https://docs.spring.io/spring-framework/reference/6.2/data-access/transaction/declarative/tx-propagation.html); [PostgreSQL 17 SELECT locking clause](https://www.postgresql.org/docs/17/sql-select.html); [Spring Modulith 1.4 verification](https://docs.spring.io/spring-modulith/reference/1.4/verification.html) | REQUIRED participates in the physical transaction; OF j limits explicit row locking to the job in the join, not all possible locks. Modulith guidance favors module APIs and acyclic dependencies; it is a design reference, not a claim this project uses or passes Modulith. |
| Signed evidence and conflict | [Java 21 Mac](https://docs.oracle.com/en/java/javase/21/docs/api/java.base/javax/crypto/Mac.html), [MessageDigest](https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/security/MessageDigest.html); [IETF RFC 9110 section 15.5.10](https://www.rfc-editor.org/rfc/rfc9110.html#section-15.5.10) | HMAC authenticates payload integrity, not chronological freshness; conflicts in immutable evidence are consistent with HTTP 409. Sources do not select Ticketing's refund policy. |

## Acceptance and consequences

Baseline #354 passed; new regression and documentation require exact-SHA CI. Retain all existing tests. For a demonstrated defect, use RED -> GREEN and full Maven verify with PostgreSQL/Redis Testcontainers; do not skip checks or change applied migrations. Final independent review must resolve H78 scope, ADR-022 and these narrow AUD-05 exceptions and review the new candidate regression. Owner authorization to work is not an independent Tech Lead verdict. F4 remains OPEN and F5 BLOCKED; no merge or Kafka implementation in this ADR.
