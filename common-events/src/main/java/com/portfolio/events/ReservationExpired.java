package com.portfolio.events;

import java.util.UUID;

public record ReservationExpired(
    UUID reservationId, UUID recipientUserId, String recipientEmail, String correlationId)
    implements NotificationFact {
  public ReservationExpired {
    FactValidation.validate(reservationId, recipientUserId, recipientEmail, correlationId);
  }

  @Override
  public UUID aggregateId() {
    return reservationId;
  }

  @Override
  public String topic() {
    return "ticketing.reservations";
  }
}
