package com.portfolio.events;

import java.util.Objects;
import java.util.UUID;
import java.util.regex.Pattern;

/** The closed set of version-one facts used for simulated notifications. */
public sealed interface NotificationFact
    permits OrderConfirmed, OrderCancelled, OrderRefunded, ReservationExpired, EventCancelled {
  UUID aggregateId();

  UUID recipientUserId();

  String recipientEmail();

  String correlationId();

  String topic();

  default EventEnvelope<NotificationFact> envelope() {
    return EventEnvelope.of(getClass().getSimpleName(), this);
  }
}

final class FactValidation {
  private static final Pattern CORRELATION = Pattern.compile("[A-Za-z0-9][A-Za-z0-9._-]{0,63}");
  private static final Pattern EMAIL = Pattern.compile("[^@\\s\\p{Cntrl}]+@[^@\\s\\p{Cntrl}]+");

  private FactValidation() {}

  static void validate(UUID aggregate, UUID user, String email, String correlation) {
    Objects.requireNonNull(aggregate, "aggregate id");
    Objects.requireNonNull(user, "recipient user id");
    if (email == null || email.length() > 255 || !EMAIL.matcher(email).matches()) {
      throw new IllegalArgumentException("Invalid recipient email");
    }
    if (correlation == null || !CORRELATION.matcher(correlation).matches()) {
      throw new IllegalArgumentException("Invalid correlation id");
    }
  }
}
