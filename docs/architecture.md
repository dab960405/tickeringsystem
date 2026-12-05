# Architecture

I organized Ticketing around a modular monolith, keeping the core purchase transaction in PostgreSQL and using Redis for auxiliary behavior. The diagrams describe the current implementation and distinguish planned components.

## Deployment direction (Phase 7, planned)

I selected a single temporary Linux EC2 instance as the cloud host for the existing Ticketing stack under [ADR-032](adr/ADR-032-phase-7-ec2-rehosting.md). The domain, event contracts, database engines and local deployment remain unchanged. Docker Compose continues to run both Spring services, PostgreSQL, Redis, Kafka, MongoDB, Prometheus and Grafana. The Angular bundle and server-side simulated payment gateway must also run on that instance; their packaging and secure access are design work, not existing cloud functionality.

```mermaid
flowchart TD
  Owner[Owner browser and administration] --> Access[Controlled access - design pending]
  subgraph AWS[AWS - proposed session resources]
    subgraph EC2[Single EC2 Linux host]
      Access --> UI[Angular and server-side demo gateway]
      UI --> API[Ticketing API]
      API --> PG[PostgreSQL / Outbox]
      API --> Redis[Redis]
      API --> Kafka[Kafka]
      Kafka --> Notification[Notification Service]
      Notification --> Mongo[MongoDB]
      Prom[Prometheus] --> API
      Prom --> Notification
      Grafana[Grafana] --> Prom
    end
    EC2 --- EBS[Encrypted EBS / session data]
  end
  GitHub[GitHub Actions - manual delivery] --> Registry[ECR - planned]
  Registry --> EC2
```

This diagram is conceptual, not an approved network or security configuration. The existing localhost-only gateway is not authorized for public exposure. The design must retain server-side payment signing, protected metrics, authentication behavior and loopback/internal service access; a private operator tunnel is a candidate. A single host and broker are not highly available. Region, capacity, costs, access, state storage and cleanup details require review before execution. See the [Phase 7 entry](phase-7/F7-00-entry.md).

## System and module overview

I closed Phase 5 on 2026-11-29 and authorized Phase 6 on `main@52271f1d8764397ee5ac1b899d2562cb9ba6c186` ([CI #411](https://github.com/dab960405/tickeringsystem/actions/runs/46274975303)). Phase 6 runs both Spring services and their four dependencies on a [project-scoped Compose bridge](phase-6/F6-02-backend-containers.md). See [F5-03](phase-5/F5-03-owner-closure-2026-11-29.md) and [project governance](adr/ADR-030-single-maintainer-governance.md).

Ticketing is a **modular monolith** implemented by `ticketing-api`: domain packages share one Java process and PostgreSQL transactions while owning separate business responsibilities. The remaining Maven modules isolate a shared event envelope and an independent Kafka notification application with MongoDB persistence.

```mermaid
flowchart TB
    client["Buyer Angular UI / OpenAPI clients"]
    subgraph api["ticketing-api · Spring Boot 3.5 · Java 21"]
      auth["auth · JWT, authorization, sessions"]
      catalog["venue · event · tickettype"]
      reservation["reservation · stock holds and TTL"]
      order["order · idempotent orders, tickets, commercial units"]
      payment["payment · signed provider evidence"]
      operation["operation · RX/CLAIM/APPLY/PROJECT, lease/fencing"]
      common["common · exceptions, rate limits, cache support"]
      auth --> catalog
      auth --> reservation
      auth --> order
      reservation --> catalog
      order --> reservation
      payment --> operation
      operation --> payment
      operation --> order
      common -. shared infrastructure .-> catalog
      common -. shared infrastructure .-> operation
    end
    postgres[("PostgreSQL 17 · Flyway V1–V17")]
    redis[("Redis 7 · sessions, rate limits, metadata cache, reservation projection")]
    client --> auth
    catalog --> postgres
    reservation --> postgres
    order --> postgres
    payment --> postgres
    operation --> postgres
    auth --> redis
    catalog -. metadata cache-aside .-> redis
    reservation -. temporary projection .-> redis

    subgraph messaging["Phase 5 · local messaging"]
      outbox[("outbox_events")]
      kafka{{"Kafka"}}
      envelope["common-events"]
      notifier["notification-service"]
      mongo[("MongoDB")]
      outbox -->|relay and broker ACK| kafka
      envelope -. version 1 contract .-> kafka
      kafka -->|keyed records| notifier
      notifier -->|journaled insert| mongo
    end
    postgres -->|commercial transaction| outbox
```

### Responsibilities

| Maven module or package | Responsibility |
| --- | --- |
| `common-events` | Shared immutable `EventEnvelope<T>` contract, without coupling the services together. |
| `ticketing-api.auth` | Registration, login, access/refresh JWTs, logout, roles and Redis-backed login limits. |
| `ticketing-api.venue` | Venue CRUD and persistence. |
| `ticketing-api.event` | Event lifecycle, organizer ownership, schedule, venue and coordinated cancellation. |
| `ticketing-api.tickettype` | Ticket-type catalog, sale windows, atomic inventory reserve/release. |
| `ticketing-api.reservation` | Reservation creation/cancellation, TTL, payment confirmation and bounded expiration. |
| `ticketing-api.order` | Idempotent order creation, one-order-per-reservation enforcement, immutable price snapshots, cancellation, commercial units and ticket issuance. |
| `ticketing-api.payment` | HMAC webhook validation, provider evidence, operation identity, semantic application identity and append-only records. |
| `ticketing-api.operation` | Durable job cycles, RX/CLAIM/APPLY/PROJECT coordination, leases, fencing and projection recovery. |
| `ticketing-api.common` | Errors, domain base types, supporting infrastructure and HTTP conventions. |
| `notification-service` | Independent Spring Kafka record listener, MongoDB notification store and loopback query. |

## Buyer flow: reservation → order → simulated payment → tickets

```mermaid
sequenceDiagram
    autonumber
    actor U as Buyer
    participant API as ticketing-api
    participant DB as PostgreSQL
    participant Sim as Simulated provider

    U->>API: Reserve ticket type and quantity
    API->>DB: Acquire event/inventory locks; conditional stock UPDATE
    Note over API,DB: available_quantity >= requested quantity
    alt Stock available
      DB-->>API: One row changed
      API->>DB: INSERT reservation ACTIVE with expires_at
      API-->>U: Temporary reservation
      U->>API: Create order with Idempotency-Key
      API->>DB: Check user/key and lock reservation
      alt New idempotency key and unbound reservation
        API->>DB: INSERT order, immutable-price items, PENDING payment
        Note over API,DB: UNIQUE reservation_id includes cancelled orders
        API-->>U: Pending payment order
        U->>Sim: Simulate capture
        Sim->>API: Signed webhook payload + X-Signature
        API->>API: HMAC over exact raw UTF-8 bytes
        API->>DB: RX (evidence), CLAIM (lease/fencing)
        API->>DB: APPLY eligible commercial effect and durable disposition
        alt Reservation can be fulfilled
          API->>DB: PAID / SUCCEEDED, confirm hold, issue ticket units
        else Expired and not recoverable
          API->>DB: Persist SUCCEEDED, UNFULFILLABLE, refund REQUIRED
          Note over API,DB: Do not issue tickets or fabricate REFUNDED evidence
        end
        API->>DB: PROJECT result without reapplying committed APPLY
        API-->>Sim: Webhook accepted (204)
      else Same key and reservation
        API-->>U: Return the existing order
      else Conflicting key or reservation already has an order
        API-->>U: HTTP 409; create a fresh reservation for a new purchase
      end
    else Stock unavailable
      DB-->>API: Zero rows changed
      API-->>U: Inventory conflict
    end
```

### Consistency and concurrency invariants

1. **Inventory:** `TicketTypeRepository.reserveStock` uses one conditional PostgreSQL `UPDATE ticket_types ... WHERE available_quantity >= :quantity`. PostgreSQL serializes concurrent row writes; the affected row count determines success. Redis is never the authority for available stock.
2. **Reservation TTL:** the hold stores `expires_at`; the expiration worker discovers bounded batches using database time and then acquires and revalidates under E → T → R locks. `FOR UPDATE SKIP LOCKED` avoids waiting on already-claimed reservation rows; the conditional state transition releases stock at most once.
3. **Orders:** the order captures an immutable unit-price snapshot in `order_items`. PostgreSQL enforces uniqueness of `(user_id, idempotency_key)` and the V11 non-partial index `ux_orders_reservation_id`. Cancelled orders still occupy the original reservation identity. Conflicts map to HTTP 409 under the documented API contract.
4. **Payment identity:** webhook requests are authenticated by HMAC-SHA256 over the exact received payload. Separate persistent identities for `provider_events`, `provider_operations` and `semantic_applications` distinguish an event, a provider operation and a commercial effect. Evidence is append-only.
5. **Durable recovery:** RX persists evidence, CLAIM uses a lease and fencing token, APPLY records the committed disposition together with the commercial effects, and PROJECT updates the technical projection. **An already-evaluated provider event is detected through its durable APPLIED/NO_OP disposition across job generations and cycles; a technical replay records NO_OP without invoking the commercial callback again.** CLAIM skips contended J rows and tokens increase per participation; APPLY serializes the event under E → PE → J → XA. A distinct valid signed event may be evaluated under accepted ADR-022.
6. **Late capture and refunds:** if a valid capture cannot fulfill a purchase, preserve financial evidence `SUCCEEDED` with `UNFULFILLABLE` and `REQUIRED` refund obligation, but issue no tickets. Only valid signed refund evidence can confirm `REFUNDED`. The provider is simulated: there is no actual monetary movement.
7. **Global locks:** all participating workflows must respect accepted [ADR-016](adr/ADR-016-global-lock-order.md), including implicit foreign-key locks and Hibernate flush behavior. Revalidate state after locking; do not infer safety from pre-lock entity snapshots.
8. **Outbox and notifications:** Each eligible commercial transition invokes a mandatory-transaction JDBC writer under its existing aggregate lock. The writer stores the complete envelope and next aggregate sequence in PostgreSQL. Delivery and consumption are tracked separately in [F5-02](phase-5/F5-02-test-and-acceptance-plan.md).

## Persistence and cache policy

The [ERD](erd.md) derives from Flyway V1–V17 (22 tables). PostgreSQL is authoritative for events, ticket types, inventory, reservations, orders, tickets, payments and durable operation state.

Redis stores hashed refresh-token identifiers, authentication/rate-limit counters, public event/ticket-type **metadata** and the temporary `ticketing:reservation:{id}` projection. `availableQuantity` is always read from PostgreSQL rather than cached. Cache and projection invalidations are coordinated after commit; venue changes trigger an `AFTER_COMMIT` application event for event-cache invalidation. Catalog and reservation-projection Redis failures allow fallback to PostgreSQL; refresh/session operations fail closed when the necessary Redis state cannot be checked.

## Local deployment and availability

I run the two packaged Spring services and PostgreSQL, Redis, Kafka and MongoDB in the `full` Compose profile. The `infra` profile still supports host-mode JARs; the Angular/Python gateway remains on the host. Container dependencies use service DNS and internal ports, while published ports bind to host loopback. The application images run as UID/GID 10001 and share a digest-pinned Java 21 runtime. Update both Dockerfiles together when adopting a tested JRE patch. I use [ADR-031](adr/ADR-031-application-health-groups.md) to distinguish process liveness from service readiness: API readiness includes PostgreSQL; notification readiness includes MongoDB when messaging is enabled. Redis and Kafka outages after startup do not alone make either service unready. The initial Compose startup still waits for dependency health. This is a single-node local deployment, not high availability. The [API metrics endpoint](phase-6/F6-04-protected-api-metrics.md) requires a dedicated scrape key. The notification collector uses its dedicated metrics key. The existing notification service key also grants access. A [local Prometheus collector](phase-6/F6-05-prometheus.md) scrapes both services over their internal network. [Grafana](phase-6/F6-06-grafana.md) queries the internal Prometheus datasource. Kafka stores partition logs and KRaft metadata in the project volume mounted at `/var/lib/kafka/data`. See the [legacy broker upgrade](phase-6/F6-09-kafka-volume-upgrade.md), [Kafka recovery](phase-6/F6-07-kafka-recovery.md) and [store outage checks](phase-6/F6-08-store-outages.md). See the [Phase 6 acceptance map](phase-6/F6-01-compose-network.md#phase-acceptance-map).

## Known architectural decisions and open questions

- All monetary operations and refunds are simulated; there is no real external gateway.
- ADR-022 (SIMULATED refund reference/semantic evidence) is accepted within the bounded contract recorded in ADR-029. ADR-028 defines the limited operation coordination exceptions and H78 scope. Later-cycle production activation is deferred.
- Coordinated event cancellation is tested, but `EventCancellationService` directly references persistence owned by other modules. [ADR-024](adr/ADR-024-event-cancellation-transactional-exception.md) records an accepted **narrow** E → T → R → O transaction exception.
- AUD-05 identified **additional** cross-module queries/coordinators beyond ADR-024. ADR-026/028 record the accepted bounded paths in the [decision register](audit/PENDING-DECISIONS.md); do not assume a blanket exception.
- AUD-10 synchronous HTTP correlation is implemented. Phase 5 preserves correlation in the stored envelope, Kafka header and consumer MDC; background work uses a technical correlation when no request correlation exists. AUD-12 later-cycle production activation is deferred; AUD-03 identifier-only Location limitation is accepted. See the decision register for boundaries and reopening criteria.
- Integration tests requiring real PostgreSQL/Redis use Testcontainers and must run with Docker. A passing CI suite tests covered scenarios, not every possible interleaving.
- The relay processes at most 50 rows per poll, one PostgreSQL transaction per Kafka ACK. The listener inserts a journaled document keyed by message UUID, acknowledges the offset and serves the internal paginated query. See [recovery procedures](LOCAL_RUN.md#phase-5-messaging-and-recovery).

**Working branch:** `main` only. Earlier `dev` references are historical; see [the remediation dossier](audit/MAIN-REMEDIATION-2026-11-21.md).
