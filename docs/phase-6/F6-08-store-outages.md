# Store outages in the full profile

A12 exercises three existing failure policies in a disposable project after a successful purchase smoke. The acceptance oracles are the public catalog and session API for Redis, the registration response and persisted user count for PostgreSQL, and the Kafka dead-letter record, committed consumer offset and stored notification for MongoDB. Each dependency is restored before the next outage. This increment adds operational verification to the existing contracts.

The consumer uses three failed attempts and commits a recovered offset after confirmed dead-letter publication. The existing integration test separately checks that a failed DLT send holds the offset. See [ADR-023](../adr/ADR-023-phase-5-outbox-and-notification-delivery.md) and [Spring Kafka error handling](https://docs.spring.io/spring-kafka/reference/kafka/annotation-error-handling.html).

## Local evidence

On 2026-12-04 the eight-service project passed the purchase baseline. With Redis stopped, a populated ticket catalog matched its pre-outage response, and login, refresh and logout each returned 503. Fresh login and refresh succeeded after recovery. With PostgreSQL stopped, registration returned a server error while API liveness stayed available. After restart the generated email had zero rows. Retrying the same registration returned 201 and produced exactly one row.

With MongoDB stopped, a synthetic OrderConfirmed caused exactly three failed deliveries. The orders DLT grew by one on partition 1 with the same key and payload as the source record. The notification group committed offset 1 on that source partition. After restoration the buyer had no sent notification for the quarantined event. A fresh event for that buyer produced exactly one SENT entry with its own ID. No offsets, data rows or retry timeouts were modified by the verifier.

During development the deprecated console formatter flag emitted a warning on stdout, interfering with record comparison. The final run uses the supported formatter and reader flags and checks the exact DLT growth. Local tooling and gateway regression passed 22 tests. CI repeats all three outages after the Kafka recovery exercise. See the [runbook](../LOCAL_RUN.md#verify-store-outages).

[CI #421](https://github.com/dab960405/tickeringsystem/actions/runs/47435462775) observed a transient HTTP 503 on the first login after Redis passed its container health check. The verifier now waits up to 30 seconds for a fresh session and then requires a successful refresh. Outage expectations remain strict.
