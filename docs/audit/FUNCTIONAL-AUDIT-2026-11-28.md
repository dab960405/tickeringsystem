# Functional and resilience audit — 2026-11-28

## A. Identification and scope

The initial `main` commit was `7e6f40c19c881d0281c1fecac645e7d0d00227e8`. Its tree `c13db1841f1f21bf0b4730280212b90e92221379` matched the local demo and the previously verified checkpoint `979adce`. The initial GitHub Actions push passed. Testing covers the implemented Phase 0–4 workflows, using synthetic users, events, venues and simulated payments. [Initial CI evidence](https://github.com/dab960405/tickeringsystem/actions/runs/46218867594)

The API exposes organizer and administrator operations. The Angular client covers buyer workflows. Kafka and MongoDB consumers belong to the Phase 5 scope described in the architecture and ADR-023.

## B. Findings and analysis

| ID | Proposed severity | Root cause and impact |
| --- | --- | --- |
| CAT-02 | Medium | The pagination buttons used the search form value directly. Editing the field, then choosing Next, submitted the draft filter on page 2 and skipped that filter's first page. |
| CAT-03 | Medium | Catalog filters lowercased input using the JVM default locale. A Turkish JVM generated dotless characters for uppercase ASCII `I` and returned an empty result for matching title, category and city values in the demo database. |

## C. Changes

The catalog reads the applied search from the URL when changing pages. Submitting a new search starts from the first page. The routing regression drives the rendered pagination control and inspects the actual Angular HTTP request. [Angular route state documentation](https://angular.dev/guide/routing/read-route-state)

The query normalizes title, category and city with `Locale.ROOT`. The PostgreSQL regression changes the JVM locale for one test and restores it after the assertion. [Java 21 `String.toLowerCase` documentation](https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/lang/String.html#toLowerCase())

`bash scripts/local.sh role-smoke` reuses the established local HTTP client and exercises three roles. The script records group results and returns a failure exit status on a mismatch. It deletes only the disposable venue it creates for the deletion check. The synthetic event and its records remain available for inspection. Neither catalog correction changes an API contract or a migration. Each fix can be reverted independently by reverting its commit.

## D. Verification matrix

The initial HTTP and interactive browser observations are anchored to `7e6f40c` through its identical source tree. The post-fix local checks exercised the code through `5478258`. The report commit changes documentation only.

| ID | Scenario | Expected | Observed / evidence | Status |
| --- | --- | --- | --- | --- |
| BUY-01 | Registration, duplicate, required field and login | `201`, `409`, `400`, invalid login `401`; valid account signs in | Role smoke exercised all outcomes | PASS |
| BUY-02 | Refresh, logout, revocation and renewed login | Logout rejects subsequent refresh; purchases remain readable | Role smoke confirmed fresh login, order history and valid ticket | PASS |
| BUY-03 | Search, page limits and availability | Published Unicode title is returned, out-of-range page is empty, purchase stays within sales window | Role smoke and bounded business probes verified open, future and closed windows | PASS |
| BUY-04 | Single and multiple seats, limits, expiry and release | Invalid quantities rejected; inventory restored once | Role smoke checked zero, negative, decimal, maximum and repeated release; reservation integration suite covers expiry | PASS |
| BUY-05 | Creation, repeated request, lost response and cancellation | Stable order identity and one commercial effect | Role smoke, repeated requests and dropped-response probes | PASS |
| BUY-06 | Approval, decline, tickets and refund | Valid payment issues one ticket; decline cancels; confirmed refund invalidates | Role smoke operated through the actual local payment gateway | PASS |
| BUY-07a | Complete purchase and copy the ticket code in the browser | Purchase confirmation and clipboard success | Browser purchase on the identical source checkpoint and `Ticket code copied` in this audit | PASS |
| BUY-07b | Print preview | Native print preview is observable without sending a print job | The browser session did not expose the preview. `tickets.spec.ts` verifies that the rendered button calls `window.print()` | BLOCKED |
| ORG-01 | Organizer draft editing and ticket settings | Draft and ticket type editable by the organizer | Role smoke checked creation, edit, price, inventory, window and limit | PASS |
| ORG-02 | Publish and cancel a purchased event | Visible when published; cancellation resolves active hold and pending order | Role smoke observed the transitions and the public `404` after cancellation | PASS |
| ADM-01 | Venue create/read/update/delete and dependency | Disposable venue can be deleted; referenced venue returns `409` and remains readable | Role smoke verified both venue outcomes | PASS |
| ADM-02 | Administrative event management | Administrator can edit an organizer's draft | Role smoke verified the persisted new description | PASS |
| DEF-01 | Expected access denials and ownership controls | Role and ownership rules are enforced | Existing authentication/controller integration checks and source review | PASS |
| DEF-02 | Ordinary invalid inputs and Unicode | Type and boundary failures, explicit validation and literal display | Role smoke verified malformed JSON, invalid UUID, long name, null and overflow values and reversed dates. Source review covered parameter binding and rendering | PASS |
| DEF-03 | Active exploitation and brute-force probes | Live exploit reproduction | This intervention covered controls through expected-denial tests, benign boundary inputs and source review | NOT EXECUTED |
| RES-01 | Stock contention, capture versus cancellation, legitimate replay and response loss | No overbooking, duplicate tickets, or incoherent order states | Eight selected local business scenarios, 148 HTTP requests | PASS |
| RES-02 | Expiry, recovery, backoff, leasing, fencing and rollback | Durable conditional transitions maintain consistency | Existing Java worker and lifecycle tests | PASS |
| RES-03 | Redis outage, fallback, invalidation and recovery | PostgreSQL remains authoritative and sessions follow the fail-closed contract | Existing Redis outage/projection tests in disposable containers | PASS |
| RES-04 | In-flight checkout, session changes, direct routes, reload and payment response loss | Browser and server state reconcile | Angular tests and Chromium smoke | PASS |
| RES-05 | Abrupt PostgreSQL server loss during a commercial transaction | Connection recovery and consistent persisted state after restart | Java tests induced stock restoration failure and checked rollback. The local demo recovered from a planned API restart. Abrupt PostgreSQL loss was not induced | NOT EXECUTED |
| TOOL-01 | Incomplete evidence and startup errors | Runner preserves valid results and identifies inconclusive cases | Python regression suite | PASS |
| CAT-02 | Paginate with a draft search, then submit it | Page 2 retains the applied filter and explicit search starts at page 1 | Angular router request assertions | PASS |
| CAT-03 | Search under a Turkish JVM locale | Matching ASCII title, category and city remain searchable | Real PostgreSQL repository test | PASS |

### Regression and integration evidence

| Finding | Files | RED | GREEN | Commit |
| --- | --- | --- | --- | --- |
| CAT-02 | `frontend/src/app/catalog/catalog.html`, `catalog.ts`, `catalog.spec.ts` | Expected `rock`, observed `jazz` after clicking Next with the search field edited | The same router test kept `rock` on page 2 and applied `jazz` on page 1 after explicit submission | `8c86278` |
| CAT-03 | `ticketing-api/src/main/java/com/portfolio/ticketing/event/repository/EventSpecifications.java`, matching `EventRepositoryIT.java` under `src/test/java` | Expected `Indigo Night`, observed an empty result under a Turkish JVM locale | The same PostgreSQL test found the event. The focused suite passed 19 unit and 8 integration cases | `a0867bf` |

The initial Maven build passed 418 unit and 201 integration tests. The initial Angular suite passed 24 tests. The corrected client passed 26 tests, production build, Prettier and a Chromium deep-link, legacy-route and reload check. The local Python suites passed 17 tests. The updated demo passed 68 role and input checks and 34 smoke checks. The 148 business-concurrency HTTP requests exercised eight scenarios against the initial source. The updated API and its dependencies remained healthy during the candidate smoke.

The audit found two confirmed medium-severity defects and no confirmed critical or high-severity defects. The local suite used synthetic data and the existing simulated payment gateway. No Flyway, API contract, dependency or Phase 5 changes were needed.

The pull request and `main` merge checks must be recorded separately. GitHub Actions tests the generated merge ref for pull request events. [GitHub Actions event and SHA semantics](https://docs.github.com/en/actions/reference/workflows-and-actions/events-that-trigger-workflows#pull_request)
