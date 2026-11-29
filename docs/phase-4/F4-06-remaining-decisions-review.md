# F4-06 — Remaining Phase 4 decisions and source evidence

I evaluated the unresolved Phase 4 decisions before the final corrections and closure. I retain the original reasoning as a historical checkpoint.

> Phase 4 closed on 2026-11-28 under ADR-029; [issue #6](https://github.com/dab960405/tickeringsystem/issues/6#issuecomment-7247643023), [CI #376](https://github.com/dab960405/tickeringsystem/actions/runs/46202313027) on `main@7933874e1ded881ef3e9e1b5962a72689eab54d5`. No independent review was performed. Phase 5 remains unauthorized. The following proposal is retained as historical reasoning, not a current pending approval.

- Date: 2026-11-28.
- Status at historical checkpoint: review candidate before final corrections; see F4-07 for closure.
- Review baseline: [1004796aac99e2f974ff37bf9b9e3c5bb46ece3c](https://github.com/dab960405/tickeringsystem/commit/1004796aac99e2f974ff37bf9b9e3c5bb46ece3c).
- Temporary work branch: `fix/phase4-closure`, created with recorded authorization from the verified baseline. At that checkpoint main remained unchanged; PR #7 subsequently merged.
- [CI #354](https://github.com/dab960405/tickeringsystem/actions/runs/44990486336): historical successful baseline, 416 Java unit and 195 integration tests; all three jobs successful. No new local test execution or independent verdict is claimed.
- [Issue #6](https://github.com/dab960405/tickeringsystem/issues/6) remains the independent Phase 4 review gate. ADR-027 applies only to the already closed Phase 3.

## A. H78 / AUD-12 — subsequent operation cycles

**Evidence:** [OperationCycleService.java lines 17–52](https://github.com/dab960405/tickeringsystem/blob/1004796aac99e2f974ff37bf9b9e3c5bb46ece3c/ticketing-api/src/main/java/com/portfolio/ticketing/operation/service/OperationCycleService.java#L17-L52) registers cycle 1 for an order, then inserts the participation, initial job and projection. [OperationWorkerIT lines 417–429 and 470–494](https://github.com/dab960405/tickeringsystem/blob/1004796aac99e2f974ff37bf9b9e3c5bb46ece3c/ticketing-api/src/test/java/com/portfolio/ticketing/operation/service/OperationWorkerIT.java#L417-L494) exercises a second cycle inserted directly via SQL, asserting one ticket, one semantic application, NO_OP and completed projection. This verifies cross-cycle deduplication in the tested scenario, not a production cycle-activation workflow.

[ADR-018](../adr/ADR-018-operation-cycles-and-worker-recovery.md) is accepted and allows a new cycle, but does not specify the business activation trigger, actor, or lifecycle. Original detailed H78 acceptance criteria were not recovered by the current repository search. Do not infer them from a table or test fixture.

**Decision requested:** recover the original H78 criterion and explicitly determine whether production activation of a subsequent cycle is required. If required, approve trigger, authority, eligibility, transaction/locking, and semantic identity rules before implementation. If not required, explicitly accept the initial-cycle-only operational scope without claiming the full activation workflow exists. Preserve historical severity.

**Conditional acceptance tests:** concurrent attempts to open the same authorized cycle, restart/retry, existing semantic application across cycles, stale worker fencing, rollback and preservation of immutable evidence. These are proposed tests, not newly executed tests.

## B. H84-01 / ADR-022 — simulated refund evidence

**Evidence:** [PaymentOperationService.java lines 77–126](https://github.com/dab960405/tickeringsystem/blob/1004796aac99e2f974ff37bf9b9e3c5bb46ece3c/ticketing-api/src/main/java/com/portfolio/ticketing/operation/service/PaymentOperationService.java#L77-L126) queries durable APPLIED/NO_OP dispositions for the same job, suppressing the business callback on recovery; the recovered execution records NO_OP. Distinct signed events may still undergo semantic evaluation. [OperationWorkerIT](https://github.com/dab960405/tickeringsystem/blob/1004796aac99e2f974ff37bf9b9e3c5bb46ece3c/ticketing-api/src/test/java/com/portfolio/ticketing/operation/service/OperationWorkerIT.java#L235-L330) includes recovery and early refund cases. Baseline CI #354 passed OrderPaymentFlowIT 37/37 and OperationWorkerIT 13/13.

**Recommendation (not approval):** accept the minimum SIMULATED contract exactly as proposed in [ADR-022](../adr/ADR-022-simulated-refund-evidence-contract.md): immutable operation identity/reference/digest; incompatible changes HTTP 409; early refund NO_OP without fictional financial movement; new signed providerEventId with consistent identity/digest to reevaluate after capture. Preserve the documented limitation for initial null-reference evidence. Do not introduce a reconciler, migrations or real financial settlement.

**Decision requested:** independent acceptance or a concrete alternative with acceptance tests. Existing green CI does not approve the business contract.

## C. AUD-05 — residual cross-module access

| Component and source | Observed boundary | Proposed limited disposition |
| --- | --- | --- |
| [ProviderEventInboxService.requireOrder (33–52)](https://github.com/dab960405/tickeringsystem/blob/1004796aac99e2f974ff37bf9b9e3c5bb46ece3c/ticketing-api/src/main/java/com/portfolio/ticketing/payment/service/ProviderEventInboxService.java#L33-L52) | Read-only existence check on orders in RX | Allow this exact check or replace with a module-owned read interface inside the same transaction; no commercial writes or new locks |
| [PaymentOperationService.apply / findEventIdForOrder (77–126, 172–183)](https://github.com/dab960405/tickeringsystem/blob/1004796aac99e2f974ff37bf9b9e3c5bb46ece3c/ticketing-api/src/main/java/com/portfolio/ticketing/operation/service/PaymentOperationService.java#L77-L183) | Cross-module order/reservation/ticket-type discovery before shared event lock; delegates commercial application to OrderPaymentService | Allow the specific discovery query and existing service delegation; no general direct foreign writes; preserve ADR-016 and under-lock business validation |
| [PaymentOperationService.project / loadCommercialEvidence (129–169, 230–245)](https://github.com/dab960405/tickeringsystem/blob/1004796aac99e2f974ff37bf9b9e3c5bb46ece3c/ticketing-api/src/main/java/com/portfolio/ticketing/operation/service/PaymentOperationService.java#L129-L245) | Reads order/payment status for participation projection; fences job/execution and projection token | Allow the specific snapshot query; no commercial callback in PROJECT, no new financial evidence or locks |
| [OperationJobService.lockJob (259–290)](https://github.com/dab960405/tickeringsystem/blob/1004796aac99e2f974ff37bf9b9e3c5bb46ece3c/ticketing-api/src/main/java/com/portfolio/ticketing/operation/service/OperationJobService.java#L259-L290) | Reads joined provider evidence with explicit FOR UPDATE OF j | Allow the exact immutable evidence join while locking J only; preserve J/XA fencing and examine implicit FK locks separately |

These proposed exceptions are not a blanket exemption and are not approved by Phase 3 ADR-024/026. The proposal called for assessment of complete transaction paths, including implicit locks. I later accepted the bounded risks under ADR-029. The proposal favored preserving the physical transaction unless evidence required a module-owned interface.

## D. Baseline verification and remaining gates

CI #354 job logs showed zero failures/errors/skips in the following suites: EventGuardConcurrencyIT 10, CommercialIssuanceIT 14, OrderPaymentFlowIT 37, OperationWorkerIT 13, ReservationConcurrencyIT 20, ReservationHttpConcurrencyIT 20, ReservationLifecycleConcurrencyIT 5, RedisOutageIT 7, EventCatalogCacheIT 5, TicketTypeCatalogCacheIT 3, ReservationRedisProjectionIT 5, RedisRateLimiterIT 3, FlywayMigrationIT 3. This is baseline evidence only; no new code/test changes in this dossier. Verify cache-hit versus cache-miss assertions and H75–H84 against original acceptance criteria during the final review; do not infer original severities.

Required sequence: resolve H78 scope; obtain ADR-022 and residual AUD-05 decisions; reproduce and correct only demonstrated defects under authorized architecture, using RED/GREEN regression evidence; verify all three CI jobs on the final exact SHA; update F4-05 and issue #6 for independent verdict; obtain owner formal closure. No waiver of the independent Phase 4 gate is implied by branch authorization. No merge into main, phase closure, or Kafka implementation is authorized by this document.
