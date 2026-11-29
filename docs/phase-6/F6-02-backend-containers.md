# Containerized backend

The backend portion of the full profile packages the two Spring Boot JARs produced by the existing Java 21 Maven reactor. Each module supplies a Docker build context limited to its packaged JAR and build definition. CI can exercise the same JARs in host and container modes. The Temurin JRE runs as UID/GID 10001. The local image tag tracks the Maven project version. Rebuild after packaging a different revision.

Containers connect through service DNS on internal ports. Each receives only its own configuration. Host port overrides affect published endpoints, and each published endpoint binds to loopback. Messaging is enabled in full mode. Docker waits for dependency health during startup, then checks each application's HTTP health. This initial startup check does not define the separate readiness and liveness contracts for outage scenarios.

The Angular development gateway continues to run on the host and can use the loopback API endpoint. Observability services and business outage validation remain open. I subsequently verified the backend probe outage exercise in [F6-03](F6-03-health-probes.md). See [Docker build contexts](https://docs.docker.com/build/concepts/context/#dockerignore-files) and [runtime user selection](https://docs.docker.com/reference/dockerfile/#user).

## Verification

On 2026-11-29 the full profile reached healthy state on six non-default loopback host ports. After container recreation with the same named volumes, both Java containers ran as UID 10001. The smoke passed 34 API checks for order `61d9ad6e-e0a6-41cb-a581-f812ccec6cfd` and found two distinct notification records. Local Python regression passed 11 gateway and 9 tooling tests. CI rebuilds from a clean Maven reactor, checks the runtime users and repeats the purchase smoke on a fresh Compose project.

I verified the container increment in [`e5a19b6`, CI #414](https://github.com/dab960405/tickeringsystem/actions/runs/46284247825). The subsequent `main@84561cfc5a08a0fb6d1d8ef91e6b38113ca01051` ([CI #415](https://github.com/dab960405/tickeringsystem/actions/runs/46285975086)) repeated the builds, UID checks, healthy startup and 34-check purchase smoke. The gateway remains a host process; I do not claim a containerized browser or observability stack.
