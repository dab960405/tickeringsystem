package com.portfolio.events;

import java.util.UUID;

public record OrderRefunded(
    UUID orderId, UUID recipientUserId, String recipientEmail, String correlationId)
    implements NotificationFact {
  public OrderRefunded {
    FactValidation.validate(orderId, recipientUserId, recipientEmail, correlationId);
  }

  @Override
  public UUID aggregateId() {
    return orderId;
  }

  @Override
  public String topic() {
    return "ticketing.orders";
  }
}
