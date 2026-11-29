package com.portfolio.events;

import java.util.UUID;

public record EventCancelled(
    UUID eventId, UUID recipientUserId, String recipientEmail, String correlationId, String title)
    implements NotificationFact {
  public EventCancelled {
    FactValidation.validate(eventId, recipientUserId, recipientEmail, correlationId);
    if (title == null || title.isBlank() || title.codePointCount(0, title.length()) > 200) {
      throw new IllegalArgumentException("Invalid event title");
    }
  }

  @Override
  public UUID aggregateId() {
    return eventId;
  }

  @Override
  public String topic() {
    return "ticketing.events";
  }
}
