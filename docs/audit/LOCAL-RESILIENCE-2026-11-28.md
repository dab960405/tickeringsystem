# Local resilience audit — 2026-11-28

## A. Identification

This audit used the local `docs/single-maintainer-audit` checkout at `04245c1` with the previous local corrections as its baseline. HTTP checks used synthetic buyers and events on loopback. The Redis and PostgreSQL fault scenarios used disposable Testcontainers. Severity for the following findings awaits Tech Lead classification.

| Finding | Component | Impact |
| --- | --- | --- |
| RES-01 | Reservation release | A buyer could remain in the reservation step after a successful cancellation whose response was lost. |
| UI-01 | Angular simulated payment | An interrupted response could leave checkout showing an unconfirmed action even after the API issued the ticket. |
| SCRIPT-01 | Isolated integration runner | A truncated JUnit file or a failed Maven launch could suppress the integration report and hide usable evidence. |

## B. Analysis

**RES-01.** Two DELETE requests for the same owned reservation returned HTTP 204 and 409. Stock went from 20 to 19 and back to 20. The service rejected a reservation that was already `CANCELLED` with `RELEASED` inventory, even though the requested release had been applied. A buyer must be able to acknowledge that result after a retry.

**UI-01.** A lost response and an HTTP 502 both ended the payment flow before Angular read the order. The client needs the current order to distinguish a fulfilled purchase from a payment whose outcome is still unknown.

**SCRIPT-01.** An XML parser error or a Maven launch error escaped before the script wrote its JSON and Markdown results. The script must publish any usable records and mark missing evidence as inconclusive.

## C. Implemented solution

- `DELETE /api/v1/reservations/{id}` now returns HTTP 204 for an owned reservation already cancelled with inventory released. The existing lock protects the check. The repeated request performs zero stock writes. The route and empty response body are compatible with existing callers. Confirmed and expired reservations still return HTTP 409. The OpenAPI description and local guide reflect this behavior. Rolling back the reservation service and its matching API documentation restores the earlier conflict response. Previously cancelled reservations retain their persisted state.
- After a transport or upstream server error during simulated payment, Angular reads the order once and uses the confirmed state to decide what to show. A still-pending order displays an uncertainty message. The status read does not submit another payment.
- The integration runner preserves truncated XML, continues processing readable files and lists the unreadable reports in JSON and Markdown. Maven launch errors produce a diagnostic and an inconclusive result. The existing result records remain available to consumers. `unreadableReports` is an additional report field.

## D. Verification

The Maven `verify` baseline passed 417 unit tests and 200 integration tests. The focused run after the changes passed 39 Java unit tests and 15 reservation and order integrations. Angular passed 24 tests. Python passed 17 tests across the scripts and gateway suites. Chromium bootstrapped the event page through direct navigation, reload and a legacy route.

The initial HTTP run passed seven of eight scenarios across 148 requests. On the corrected live demo, all eight scenarios passed across 148 requests. In RES-01 both release requests returned HTTP 204. Stock went from 20 to 19 and back to 20. The purchase smoke script passed 34 checks after the update.

| Front | Verified outcome |
| --- | --- |
| Catalog and inventory | Passed sale boundaries, catalog visibility and concurrent reservations against limited stock. |
| Reservations and orders | Passed expiration, repeated and concurrent release, order idempotency and recovery from a lost order response. |
| Simulated payments and tickets | Passed capture and cancellation races, duplicate and late provider events, and ticket issuance and invalidation. |
| Session and interface | Passed session renewal, late responses, lost payment response reconciliation, direct routes and reload. |
| Dependencies and recovery | Passed Redis outage and recovery and operation worker recovery in the integration baseline. |
| Scripts and evidence | Passed the missing JUnit result, truncated XML and unavailable Maven regressions. Expected inconclusive results retain their diagnostic evidence. |
