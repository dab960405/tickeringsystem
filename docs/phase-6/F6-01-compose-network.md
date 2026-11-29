# Compose network and notification listener

The entry baseline is [833d455, CI #412](https://github.com/dab960405/tickeringsystem/actions/runs/46278339792). The first increment prepares the infrastructure profile for running under a distinct Compose project name and makes notification listener configuration explicit.

Let Compose allocate its bridge name from the project name. Keep service discovery through Compose service names and keep the named volume declarations. Distinct projects can then start and stop their own networks independently. Host port mappings still need distinct port numbers when projects run concurrently. Existing projects pick up the new bridge when their services are recreated. Preserve their project names and volumes.

Keep the notification listener on loopback by default. Select a container-wide bind through the standard Spring Boot environment property `SERVER_ADDRESS` on the individual container. This reuses the API convention and avoids a second competing environment variable.

| Acceptance check | Evidence |
| --- | --- |
| Two project names resolve to different bridge names and all four dependencies join their project's bridge | `scripts/test_compose_network.py` |
| Notification configuration resolves an explicit bind address | NotificationServiceApplicationTest |
| Existing API and notification flow works with this configuration | CI purchase-to-notification smoke |

The [second increment](F6-02-backend-containers.md) adds the six-service backend to the full profile. See [health probes](F6-03-health-probes.md) for degraded operation. Protected API metrics, dashboards and business recovery exercises remain open. See [Compose networks](https://docs.docker.com/reference/compose-file/networks/#name) and [Spring Boot external configuration](https://docs.spring.io/spring-boot/3.5/reference/features/external-config.html).

## Phase acceptance map

| ID | Verification | Status at entry |
| --- | --- | --- |
| A01 | Owner closure and exact baseline CI | Recorded in [phase entry](F6-00-entry.md) and above |
| A02 | Validate infra/full configuration and selective PostgreSQL/Redis startup | Project isolation covered by this increment. Full profile pending |
| A03 | Build application images, verify runtime user and secret exclusion | Backend images use JAR-only application inputs and run as UID 10001. Gateway runs on host |
| A04 | Start full stack, resolve service names and check published addresses | Six-service backend covered. Observability pending |
| A05 | Run host JARs and verify SPA deep links, CSP and CORS | Existing host smoke and frontend CI. Repeat on full-profile changes |
| A06 | Trace purchase through outbox, Kafka and protected notification query | Host and containerized backend smoke in CI |
| A07 | Verify liveness and readiness through dependency failure and recovery | [HTTP and Compose outage checks](F6-03-health-probes.md) |
| A08 | Verify scrape authorization, endpoint exposure and browser credential boundaries | Pending |
| A09 | Inspect Prometheus targets and series under traffic for bounded labels and sensitive values | Pending |
| A10 | Provision Grafana, verify data source, panels and persistence | Pending |
| A11 | Stop and restore Kafka, observe backlog and verify delivery without duplication | Pending on full stack |
| A12 | Exercise Redis fallback, session rejection, Mongo delivery recovery and safe PostgreSQL failure | Pending on full stack |
| A13 | Restart services and confirm retained data and relay recovery | Pending |
| A14 | Run Maven, Angular, Python and full-stack smoke on the release candidate | Pending |
| A15 | Verify runbook and record evidence against the release candidate SHA | Pending |

## Local network exercise

On 2026-11-29, two disposable projects started Redis with tmpfs storage and no published ports. Docker reported bridge IDs `a194f0c04245` and `796be319d3d4`. Through service DNS name `redis`, authenticated SET returned OK in the first project and EXISTS returned 0 in the second. After the first project's teardown, authenticated PING in the second returned PONG. Both projects were removed. This exercise covers independent bridge lifecycle for Redis. The four-service membership check uses the rendered Compose configuration.

Local regression passed with Java 21: 432 Surefire cases and 213 Failsafe cases, zero failures, errors or skips. Angular passed 26 tests, production build, formatting and Chrome deep-link/reload checks. Python passed 11 gateway and 7 tooling cases. Both Compose profiles passed config validation.
