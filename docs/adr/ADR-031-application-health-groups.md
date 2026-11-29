# ADR-031 — Application liveness and readiness

Accepted for the Phase 6 local deployment.

## Context

Compose previously used aggregate health to decide whether each backend service was ready. The API can still serve catalog reads during Redis failure and commit outbox records during Kafka failure. PostgreSQL is required for core API requests. MongoDB underpins both the notification query and persistence when messaging is enabled.

## Decision

Use Spring Boot's application availability state for both services' liveness. API readiness requires the accepting-traffic state and PostgreSQL. Notification readiness requires the accepting-traffic state and, when messaging is enabled, MongoDB. Kafka outages affect delivery timeliness while stored notifications remain queryable. Compose checks readiness on each service's main HTTP port. Keep aggregate health available for diagnosis and expose only the exact public probe paths, with status-only responses.

## Consequences

A ready API can still reject operations that require Redis. Readiness gives no guarantee that the outbox or notification consumer has caught up. Container health can turn unhealthy during a database outage without requiring the application process to restart. Credential, retry, delivery and data contracts are unchanged. See [Spring Boot 3.5 health groups and external state](https://docs.spring.io/spring-boot/3.5/reference/actuator/endpoints.html#actuator.endpoints.kubernetes-probes.external-state).
