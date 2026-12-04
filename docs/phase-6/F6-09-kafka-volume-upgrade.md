# Preserve an existing local Kafka broker on upgrade

Fresh projects already use the named volume. Before recreating a pre-F6-09 broker with history you want to keep, inspect its active log directory. The old profile mounted `kafka-data` but omitted `KAFKA_LOG_DIRS`. The running environment-based configuration put Kafka logs and KRaft metadata in `/tmp/kafka-logs` in our test. Container recreation discarded those files even though PostgreSQL could still publish pending events into a newly created topic.

Use the **same Compose project, cluster ID, node ID and credentials**. Keep the old container until its stopped broker directory is archived. Do not run `down` or recreate Kafka first. Pause application traffic and other Kafka writers/consumers. From the updated checkout, set `COMPOSE_PROFILES=full` and export the original project and port settings. In Bash, inspect the effective path and orders topic before proceeding:

```bash
docker compose exec -T kafka /opt/kafka/bin/kafka-log-dirs.sh \
  --bootstrap-server kafka:29092 --broker-list 1 --describe
docker compose exec -T kafka /opt/kafka/bin/kafka-topics.sh \
  --bootstrap-server kafka:29092 --describe --topic ticketing.orders
docker compose exec -T kafka /opt/kafka/bin/kafka-get-offsets.sh \
  --bootstrap-server kafka:29092 --topic ticketing.orders
```

These steps apply when the active path is `/tmp/kafka-logs` and the destination volume is empty. For a custom layout, inspect its data and metadata paths before choosing a migration. Record the topic ID and end offsets with writers idle. Run the copy with error checking and retain the private archive until verification completes:

```bash
set -euo pipefail
broker=$(docker compose ps -q kafka)
docker compose exec -T kafka sh -ec 'test -s /tmp/kafka-logs/meta.properties && test -z "$(ls -A /var/lib/kafka/data)"'
docker compose stop --timeout 60 ticketing-api notification-service
docker compose stop --timeout 60 kafka
backup=$(mktemp "$HOME/ticketing-kafka.XXXXXXXX.tar")
echo "Kafka backup: $backup"
docker cp "$broker:/tmp/kafka-logs/." - > "$backup"
docker compose run --rm --no-deps -T --entrypoint sh kafka -ec '
  test -z "$(ls -A /var/lib/kafka/data)"
  tar -xf - -C /var/lib/kafka/data
  test -s /var/lib/kafka/data/meta.properties
' < "$backup"
docker compose up -d --no-deps --pull never --wait --wait-timeout 240 kafka
```

Repeat the three inspection commands. The log directory should now be `/var/lib/kafka/data` and the topic ID and partition end offsets should match your record. Restart the applications with `docker compose start ticketing-api notification-service` after verification. If any check fails, keep traffic stopped and retain the archive and volume for recovery. Never merge two formatted broker directories.
