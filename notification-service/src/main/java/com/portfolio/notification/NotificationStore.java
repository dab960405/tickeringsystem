package com.portfolio.notification;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.mongodb.MongoWriteException;
import com.mongodb.WriteConcern;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.model.*;
import com.portfolio.events.*;
import jakarta.annotation.PostConstruct;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.UUID;
import org.bson.Document;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "ticketing.messaging.enabled", havingValue = "true")
class NotificationStore {
  private final MongoCollection<Document> notifications;
  private final ObjectMapper json;

  NotificationStore(MongoTemplate mongo, ObjectMapper json) {
    this.notifications =
        mongo.getCollection("notifications").withWriteConcern(WriteConcern.W1.withJournal(true));
    this.json = json;
  }

  @PostConstruct
  void ensureQueryIndex() {
    notifications.createIndex(
        Indexes.compoundIndex(
            Indexes.ascending("recipientUserId"), Indexes.descending("createdAt", "_id")));
  }

  void record(NotificationDecoder.Decoded event) {
    var fact = event.fact();
    String subject =
        switch (fact) {
          case OrderConfirmed ignored -> "Order confirmed";
          case OrderCancelled ignored -> "Order cancelled";
          case OrderRefunded ignored -> "Order refunded";
          case ReservationExpired ignored -> "Reservation expired";
          case EventCancelled ignored -> "Event cancelled";
        };
    String body =
        fact instanceof EventCancelled cancelled
            ? subject + ": " + cancelled.title()
            : subject + ": " + fact.aggregateId();
    var doc =
        new Document("_id", event.id().toString())
            .append("type", event.type())
            .append("recipientUserId", fact.recipientUserId().toString())
            .append("recipientEmail", fact.recipientEmail())
            .append("subject", subject)
            .append("body", body)
            .append("status", "SENT")
            .append("createdAt", Date.from(Instant.now()))
            .append("evidence", event.evidence().toString());
    try {
      notifications.insertOne(doc);
    } catch (MongoWriteException ex) {
      if (ex.getError().getCode() != 11000) throw ex;
      var stored = notifications.find(Filters.eq("_id", doc.getString("_id"))).first();
      if (stored == null) throw new IllegalStateException("Duplicate evidence unavailable");
      try {
        if (!event.evidence().equals(json.readTree(stored.getString("evidence"))))
          throw new NotificationDecoder.InvalidFact();
      } catch (JsonProcessingException e) {
        throw new IllegalStateException("Stored notification evidence is unreadable");
      }
    }
  }

  List<View> query(UUID user, int skip, int size) {
    return notifications
        .find(Filters.eq("recipientUserId", user.toString()))
        .projection(Projections.include("_id", "type", "subject", "body", "status", "createdAt"))
        .sort(Sorts.descending("createdAt", "_id"))
        .skip(skip)
        .limit(size)
        .map(d ->
            new View(
                d.getString("_id"),
                d.getString("type"),
                d.getString("subject"),
                d.getString("body"),
                d.getString("status"),
                d.getDate("createdAt").toInstant()))
        .into(new java.util.ArrayList<>());
  }

  record View(
      String eventId, String type, String subject, String body, String status, Instant createdAt) {}
}
