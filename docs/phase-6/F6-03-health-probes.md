# Backend health probes

[ADR-031](../adr/ADR-031-application-health-groups.md) defines the service-specific groups. [The runbook](../LOCAL_RUN.md#interpret-the-backend-probes) lists expected HTTP status codes. Compose uses readiness for its backend health checks.

## Reproduce the failure and recovery checks

Start a separate full-profile stack as described in the runbook, using a fresh project name beginning with `ticketing-f6-test-` and free loopback ports. Export the same project and port values throughout the exercise. Run:

```bash
bash scripts/verify-compose-probes.sh "$COMPOSE_PROJECT_NAME"
```

The script checks the selected project's published addresses. It verifies normal readiness, stops Redis and Kafka to check degraded service, exercises the database outages, restores the dependencies and waits for recovery. It retains volumes and leaves the project running. CI runs the exercise after its containerized purchase smoke. The Java HTTP tests cover the exact public probe paths, status-only responses and protection of a component path.

## Local evidence

On 2026-11-29, project `ticketing-f6-test-probes-1795970621` served the API and notifications on loopback ports 28800 and 28801. Both readiness probes returned 200 with Kafka and Redis stopped. During the PostgreSQL outage, API liveness returned 200, API readiness returned 503 and notification readiness returned 200. After PostgreSQL recovery, API readiness returned 200. During the MongoDB outage, notification liveness returned 200, notification readiness returned 503 and API readiness returned 200. After restoration both readiness probes returned 200. The runner removed its containers and network and preserved its named volumes.

The Java 21 clean verification passed 433 Surefire and 214 Failsafe cases with zero failures, errors or skips. Python passed 11 gateway and 9 tooling tests.

## Exact-SHA CI evidence

I verified `main@84561cfc5a08a0fb6d1d8ef91e6b38113ca01051` ([CI #415](https://github.com/dab960405/tickeringsystem/actions/runs/46285975086)): the Java job built and started the six-service backend, passed both smoke modes and ran `verify-compose-probes.sh`. The recorded HTTP responses match ADR-031, including readiness recovery after PostgreSQL and MongoDB restoration. All three jobs passed. The script observes readiness/liveness only; it does not create a purchase during an outage, assert backlog drainage, or verify persisted business state after restart. Those acceptance criteria remain open.
