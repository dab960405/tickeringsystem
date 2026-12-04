# Full-stack recreation with pending delivery

A13 verifies graceful application shutdown and retention in a single local Compose project. A completed order with two published notifications supplies the baseline. A second purchase while Kafka is offline supplies two durable, unpublished rows. The verifier stops both applications while those rows are still pending, recreates infrastructure using the original project and volumes, and inspects PostgreSQL before allowing the relay to start. After application startup it checks both orders and matches notification IDs through the protected service API.

Redis is ephemeral in this topology. A13 covers durable business data and relay recovery; the Redis session failure policy is covered in [F6-08](F6-08-store-outages.md). This exercise recreates containers on the same Docker host. Host loss and restoration from backups are separate failure modes. See [Docker Compose down and volume retention](https://docs.docker.com/reference/cli/docker/compose/down/).

## Kafka defect and upgrade

On the original configuration, recreation changed the `ticketing.orders` topic ID even though the relay could republish from PostgreSQL. The named Kafka volume was empty. The running broker's KRaft files were under `/tmp/kafka-logs`. Setting `KAFKA_LOG_DIRS=/var/lib/kafka/data` places new logs and metadata on the mounted volume. A Compose regression checks the resolved directory against the volume target in the infra profile. Follow the [upgrade procedure](F6-09-kafka-volume-upgrade.md) before recreating an existing broker that contains history.

## Local evidence

On 2026-12-04 the stopped-broker migration preserved topic ID `d3BgjZZfQtW5_uKREs_hFw` and orders end offsets 0, 2 and 0 for partitions 0, 1 and 2. The subsequent recreation verified all eight container IDs changed. Before the applications restarted, the orders partition end offsets were unchanged. PostgreSQL still held order `e915378a-03ca-4d7e-8937-ffbe4bbb6773` as refunded and fulfilled, with its original two pending rows.

After restart both rows were published and exactly two matching SENT records were returned. For the earlier order `fe23d088-b84e-46ec-8be1-657e9cf2171f`, the order state, published event IDs and both stored notification responses matched the baseline. The Kafka orders topic ID, the historical Prometheus scrape at a fixed instant and the Grafana database file identity also matched. The project was then taken down with volumes retained. All 12 Python tooling and 11 gateway regression tests passed.

[CI #423](https://github.com/dab960405/tickeringsystem/actions/runs/47439921728) found that the prior dependency outage exercise could finish while aggregate API health still returned 503. A13 now waits for aggregate health to return UP before introducing the independent Kafka outage. The readiness contract and the persistence assertions are unchanged.
