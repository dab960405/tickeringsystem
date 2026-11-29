package com.portfolio.ticketing.messaging;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.portfolio.events.*;
import java.util.UUID;
import org.slf4j.MDC;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Call after obtaining the aggregate lock that serializes its commercial transitions. */
@Service
@Transactional(propagation = Propagation.MANDATORY)
public class OutboxWriter {
  private final JdbcTemplate jdbc;
  private final ObjectMapper json;

  public OutboxWriter(JdbcTemplate jdbc, ObjectMapper json) {
    this.jdbc = jdbc;
    this.json = json;
  }

  public void orderConfirmed(UUID order, UUID user) {
    append("Order", new OrderConfirmed(order, user, email(user), correlation()));
  }

  public void orderCancelled(UUID order, UUID user) {
    append("Order", new OrderCancelled(order, user, email(user), correlation()));
  }

  public void orderRefunded(UUID order, UUID user) {
    append("Order", new OrderRefunded(order, user, email(user), correlation()));
  }

  public void reservationExpired(UUID reservation, UUID user) {
    append("Reservation", new ReservationExpired(reservation, user, email(user), correlation()));
  }

  public void eventCancelled(UUID eventId, String title) {
    String correlation = correlation();
    // A single statement snapshots eligible recipients before any child state changes.
    var recipients =
        jdbc.query(
            """
            SELECT u.id, u.email FROM users u JOIN (
              SELECT organizer_id AS user_id FROM events WHERE id = ?
              UNION
              SELECT r.user_id FROM reservations r JOIN ticket_types t ON t.id=r.ticket_type_id
              WHERE t.event_id=? AND r.status='ACTIVE' AND r.inventory_disposition='HELD'
              UNION
              SELECT o.user_id FROM orders o JOIN reservations r ON r.id=o.reservation_id
              JOIN ticket_types t ON t.id=r.ticket_type_id
              WHERE t.event_id=? AND (o.status='PENDING_PAYMENT' OR EXISTS (
                 SELECT 1 FROM tickets tk JOIN order_items oi ON oi.id=tk.order_item_id
                 WHERE oi.order_id=o.id AND tk.status='VALID'))
            ) recipients ON recipients.user_id=u.id ORDER BY u.id
            """,
            (rs, i) ->
                new EventCancelled(
                    eventId, rs.getObject(1, UUID.class), rs.getString(2), correlation, title),
            eventId,
            eventId,
            eventId);
    for (var fact : recipients) {
      append("Event", fact);
    }
  }

  private void append(String aggregateType, NotificationFact fact) {
    var envelope = fact.envelope();
    String payload;
    try {
      payload = json.writeValueAsString(envelope);
    } catch (JsonProcessingException ex) {
      throw new IllegalStateException("Cannot encode notification fact", ex);
    }
    jdbc.update(
        """
        INSERT INTO outbox_events(id,aggregate_type,aggregate_id,event_type,payload,aggregate_sequence)
        SELECT ?,?,?,?,CAST(? AS jsonb),COALESCE(MAX(aggregate_sequence),0)+1
        FROM outbox_events WHERE aggregate_type=? AND aggregate_id=?
        """,
        envelope.eventId(),
        aggregateType,
        fact.aggregateId(),
        envelope.eventType(),
        payload,
        aggregateType,
        fact.aggregateId());
  }

  private String email(UUID user) {
    return jdbc.queryForObject("SELECT email FROM users WHERE id=?", String.class, user);
  }

  private String correlation() {
    String current = MDC.get("correlationId");
    return current == null ? UUID.randomUUID().toString() : current;
  }
}
