# Purchase and delivery across a Kafka outage

Acceptance criterion A11 uses the full Compose profile and the existing HTTP purchase smoke. PostgreSQL outbox rows are the durable record during the outage. After recovery, verify the publication markers and match both event IDs against the protected notification query backed by MongoDB. This checks observable delivery for one order across a real broker restart. The relay and consumer retain the at-least-once transport and idempotent storage decision in [ADR-023](../adr/ADR-023-phase-5-outbox-and-notification-delivery.md). See [Kafka delivery semantics](https://kafka.apache.org/documentation/#semantics).

Use a fresh buyer for each run. Stop only Kafka in the named disposable project. Read its rows and metrics without rewriting outbox state or resetting offsets. Restore the broker on failure.

## Evidence

On 2026-12-04 the disposable eight-service project completed the baseline smoke, then passed all 34 HTTP checks for order `bf4642d3-65ab-4642-93cf-e8bfd9a50522` while Kafka was stopped. The confirmation and refund remained unpublished in aggregate sequence order. The fresh buyer had zero notifications. Prometheus observed an increase in relay polling errors and Grafana's new panel returned a positive sample while both application scrape targets stayed UP.

After broker recovery, both original outbox IDs had publication timestamps. The protected notification query returned exactly two SENT records, with the matching IDs, event types and order reference. The test reads the final stored outcome; duplicate Kafka transport attempts remain possible. Local regression passed 11 tooling and 11 gateway tests. CI repeats the scenario on its own disposable full-profile project.

See the [reproduction steps](../LOCAL_RUN.md#verify-purchase-recovery-during-a-kafka-outage).
