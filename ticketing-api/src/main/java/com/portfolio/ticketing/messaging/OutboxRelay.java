package com.portfolio.ticketing.messaging;

import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@ConditionalOnProperty(name = "ticketing.messaging.enabled", havingValue = "true")
public class OutboxRelay {
  private static final Map<String, String> TOPICS =
      Map.of(
          "Order",
          "ticketing.orders",
          "Reservation",
          "ticketing.reservations",
          "Event",
          "ticketing.events");
  private final JdbcTemplate jdbc;
  private final KafkaTemplate<String, String> kafka;

  public OutboxRelay(JdbcTemplate jdbc, KafkaTemplate<String, String> kafka) {
    this.jdbc = jdbc;
    this.kafka = kafka;
  }

  @Transactional(timeout = 8)
  public boolean publishNext() {
    var rows =
        jdbc.query(
            """
            SELECT o.id,o.aggregate_id,o.aggregate_type,o.payload::text AS payload,
                   o.payload->'data'->>'correlationId' AS correlation
            FROM outbox_events o
            WHERE o.published_at IS NULL AND NOT EXISTS (
              SELECT 1 FROM outbox_events p WHERE p.aggregate_type=o.aggregate_type
              AND p.aggregate_id=o.aggregate_id AND p.published_at IS NULL
              AND p.aggregate_sequence<o.aggregate_sequence)
            ORDER BY o.created_at,o.id LIMIT 1 FOR UPDATE OF o SKIP LOCKED
            """,
            (rs, i) ->
                new Pending(
                    rs.getObject("id", UUID.class),
                    rs.getString("aggregate_id"),
                    TOPICS.get(rs.getString("aggregate_type")),
                    rs.getString("payload"),
                    rs.getString("correlation")));
    if (rows.isEmpty()) return false;
    var row = rows.getFirst();
    var record = new ProducerRecord<>(row.topic(), row.key(), row.payload());
    record.headers().add("X-Correlation-Id", row.correlation().getBytes(StandardCharsets.UTF_8));
    try {
      kafka.send(record).get(4, TimeUnit.SECONDS);
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      throw new IllegalStateException("Relay interrupted", e);
    } catch (TimeoutException | ExecutionException e) {
      throw new IllegalStateException("Relay send unconfirmed", e);
    }
    jdbc.update(
        "UPDATE outbox_events SET published_at=clock_timestamp(),updated_at=clock_timestamp() WHERE id=?",
        row.id());
    return true;
  }

  private record Pending(UUID id, String key, String topic, String payload, String correlation) {}
}
