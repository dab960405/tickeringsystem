# Compose network and notification listener

The entry baseline is [833d455, CI #412](https://github.com/dab960405/tickeringsystem/actions/runs/46278339792). I verified this increment on [`d14af4a`, CI #413](https://github.com/dab960405/tickeringsystem/actions/runs/46280294702). The first increment prepares the infrastructure profile for running under a distinct Compose project name and makes notification listener configuration explicit.

Let Compose allocate its bridge name from the project name. Keep service discovery through Compose service names and keep the named volume declarations. Distinct projects can then start and stop their own networks independently. Host port mappings still need distinct port numbers when projects run concurrently. Existing projects pick up the new bridge when their services are recreated. Preserve their project names and volumes.

Keep the notification listener on loopback by default. Select a container-wide bind through the standard Spring Boot environment property `SERVER_ADDRESS` on the individual container. This reuses the API convention and avoids a second competing environment variable.

| Acceptance check | Evidence |
| --- | --- |
| Two project names resolve to different bridge names and all four dependencies join their project's bridge | `scripts/test_compose_network.py` |
| Notification configuration resolves an explicit bind address | NotificationServiceApplicationTest |
| Existing API and notification flow works with this configuration | CI purchase-to-notification smoke |

The [second increment](F6-02-backend-containers.md) adds the six-service backend to the full profile. See [health probes](F6-03-health-probes.md) for degraded operation. The collector now scrapes protected metrics. The dashboard is provisioned. See A11–A13 below for business recovery. See [Compose networks](https://docs.docker.com/reference/compose-file/networks/#name) and [Spring Boot external configuration](https://docs.spring.io/spring-boot/3.5/reference/features/external-config.html).

## Phase acceptance map

The original six-service checkpoint is recorded in [CI #415](https://github.com/dab960405/tickeringsystem/actions/runs/46285975086). [CI #424](https://github.com/dab960405/tickeringsystem/actions/runs/47441551439) verified the subsequent observability and recovery increments. The [technical closure candidate](F6-10-technical-readiness.md) records the final verification of A02–A14 on `38b3f6b` in [CI #425](https://github.com/dab960405/tickeringsystem/actions/runs/47446513985). A01 retains its original governance evidence. I recorded [formal acceptance on the dossier revision](F6-11-owner-closure-2026-12-04.md) after CI #426 passed.

| ID | Verification | Current evidence / remaining work |
| --- | --- | --- |
| A01 | Owner closure and exact baseline CI | Verified: closure and CI #412 |
| A02 | Validate infra/full configuration and selective PostgreSQL/Redis startup | CI rendered both profiles and verified that only PostgreSQL and Redis started before adding the other six services |
| A03 | Build application images, verify runtime user and secret exclusion | The image gate verified UID/GID, JAR digests, image metadata/history and application-owned resources against the nine runtime credentials |
| A04 | Start full stack, resolve service names and check published addresses | Eight live services, loopback bindings on every published listener, internal DNS exercised by health, delivery and scrape traffic |
| A05 | Run host JARs and verify SPA deep links, CSP and CORS | Host-JAR smoke plus live Chrome registration, purchase and ticket on the host gateway against Compose, including direct navigation, reload, CSP and API preflight |
| A06 | Trace purchase through outbox, Kafka and protected notification query | Host and containerized backend smokes each passed 34 HTTP checks and matched delivery in CI #425 |
| A07 | Verify liveness and readiness through dependency failure and recovery | [HTTP and Compose probes](F6-03-health-probes.md) repeated in CI #425 across all four dependency outages |
| A08 | Verify scrape authorization, endpoint exposure and browser credential boundaries | [Dedicated API scrape authorization](F6-04-protected-api-metrics.md) and the existing notification access filter. [Collector-only credentials](F6-05-prometheus.md) for both jobs |
| A09 | Inspect Prometheus targets and series under traffic for bounded labels and sensitive values | [Two UP targets and delivery counter label checks](F6-05-prometheus.md) |
| A10 | Provision Grafana, verify data source, panels and persistence | [Provisioned dashboard and recreation checks](F6-06-grafana.md) |
| A11 | Stop and restore Kafka, observe backlog and verify delivery without duplication | [Order-scoped outage and recovery check](F6-07-kafka-recovery.md) |
| A12 | Exercise Redis fallback, session rejection, Mongo delivery recovery and safe PostgreSQL failure | [Full-profile store outages](F6-08-store-outages.md) |
| A13 | Restart services and confirm retained data and relay recovery | [Full-stack recreation with pending delivery](F6-09-stack-recreation.md) |
| A14 | Run Maven, Angular, Python and full-stack smoke on the release candidate | [Module counts, coverage, local and CI results](F6-10-technical-readiness.md#regression-and-coverage) |
| A15 | Verify runbook and record evidence against the release candidate SHA | [Candidate dossier and operating limits](F6-10-technical-readiness.md) and [reproduction steps](../LOCAL_RUN.md#verify-the-release-candidate-on-loopback) |

## Local network exercise

On 2026-11-29, two disposable projects started Redis with tmpfs storage and no published ports. Docker reported bridge IDs `a194f0c04245` and `796be319d3d4`. Through service DNS name `redis`, authenticated SET returned OK in the first project and EXISTS returned 0 in the second. After the first project's teardown, authenticated PING in the second returned PONG. Both projects were removed. This exercise covers independent bridge lifecycle for Redis. The four-service membership check uses the rendered Compose configuration.

Local regression passed with Java 21: 432 Surefire cases and 213 Failsafe cases, zero failures, errors or skips. Angular passed 26 tests, production build, formatting and Chrome deep-link/reload checks. Python passed 11 gateway and 7 tooling cases. Both Compose profiles passed config validation.
