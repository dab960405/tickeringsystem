# Phase 6 technical closure candidate

**Technical verdict on 2026-12-04: GO for the local Phase 6 scope.** The candidate is `38b3f6b06d3068619821e56b9759039239b08da9`. Its [successful CI #425](https://github.com/dab960405/tickeringsystem/actions/runs/47446513985) and the module reports below identify the tested tree. I subsequently recorded my [formal acceptance](F6-11-owner-closure-2026-12-04.md) on the dossier revision. The [acceptance map](F6-01-compose-network.md#phase-acceptance-map) links each criterion to its procedure or evidence.

## Delivery and recovery

The full profile runs PostgreSQL, Redis, Kafka, MongoDB, both Spring applications, Prometheus and Grafana. All published listeners bind to host loopback. The Angular bundle and the Python payment simulator run on the host. The browser check registered a fresh buyer, reserved a ticket, created an order, simulated a successful payment and displayed its issued ticket. Direct navigation and reload returned the published smoke event under the gateway CSP. API preflights granted the configured origin and rejected an unlisted origin. Both host-JAR and full-profile HTTP smokes completed 34 checks and observed confirmation and refund notifications through the protected API.

| Failure exercised | Observed outcome |
| --- | --- |
| Kafka unavailable during capture and refund | The two order events stayed in PostgreSQL until recovery. Relay-error telemetry increased and both original event IDs matched stored SENT records after recovery. |
| Redis unavailable | The populated catalog stayed readable. Login, refresh and logout rejected requests. A new session worked after recovery. |
| PostgreSQL unavailable | Liveness stayed available. Failed registration left zero rows and retry created exactly one. |
| MongoDB unavailable | Three failed deliveries produced one matching dead-letter entry. The consumer committed the source offset. Fresh delivery succeeded after recovery. |
| All eight containers recreated | Kafka topic identity and offsets survived. PostgreSQL and MongoDB preserved the earlier order and notification evidence. Pending events drained after startup. Grafana database identity and a historical Prometheus sample survived. |

The image and port checks, both healthy scrape targets, restricted metric labels, dashboard data during the outage, and service-specific readiness are reproducible from the [runbook](../LOCAL_RUN.md#verify-the-release-candidate-on-loopback). The [workflow](../../.github/workflows/ci.yml) defines the full order of operations.

## Regression and coverage

| Module | Surefire | Failsafe | JaCoCo lines covered | Branches covered |
| --- | ---: | ---: | ---: | ---: |
| common-events | 12 | 0 | 48/48 (100%) | 17/22 |
| ticketing-api | 417 | 211 | 2,688/2,834 (94.85%) | 665/884 |
| notification-service | 5 | 4 | 165/176 (93.75%) | 50/71 |

All 434 unit and 215 integration cases passed locally and in CI, with zero failures, errors or skips. Spotless and the configured per-package JaCoCo gate passed. The line and branch counts are the module counters in the uploaded JaCoCo XML. All six coverage fractions match the previous [CI #424](https://github.com/dab960405/tickeringsystem/actions/runs/47441551439). The additional coverage is operational: browser payment, image contents, selective startup and listener bindings.

Angular passed 26 tests, its production build, formatting and Chrome route reloads. Python passed 11 gateway and 12 tooling tests. CI and a separate local full-profile run also passed the live browser purchase, protected collection and failure exercises. The local teardown released the ports and retained the named volumes. [Build, coverage and full-profile job](https://github.com/dab960405/tickeringsystem/actions/runs/47446513985/job/145437240365), [Angular job](https://github.com/dab960405/tickeringsystem/actions/runs/47446513985/job/145437240678), [Python job](https://github.com/dab960405/tickeringsystem/actions/runs/47446513985/job/145437240478).

## Operating limits and handover

- The dashboard exposes relay errors and cumulative publication and delivery counts. For an exact backlog, inspect unpublished rows and age in PostgreSQL. HTTP correlation is carried in the event envelope and restored in the consumer logging context. Match durable event IDs for delivery reconciliation.
- A restored broker can redeliver an event. Deduplication covers the stored notification. Redis sessions are ephemeral. Local container recreation tests same-host volume retention. Host-loss recovery, multi-node failover and cloud deployment are outside this release.
- An existing pre-fix Kafka installation can have its KRaft files in the old container's writable layer. Follow the [volume upgrade procedure](F6-09-kafka-volume-upgrade.md) **before removing or recreating that broker**.
- The [image inspection](F6-02-backend-containers.md#release-candidate-image-and-gateway-checks) checks application packaging against the configured runtime credentials. Chrome covers successful capture and ticket issuance. The independent HTTP smoke covers the refund path.
