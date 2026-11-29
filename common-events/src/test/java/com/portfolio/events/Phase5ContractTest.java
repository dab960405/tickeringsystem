package com.portfolio.events;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class Phase5ContractTest {
  private final UUID aggregate = UUID.randomUUID();
  private final UUID user = UUID.randomUUID();
  private final String email = "buyer@example.test";
  private final String correlation = "request.1";

  @Test
  void routesFactsByBusinessAggregateAndPreservesTheRecipient() {
    check(
        new OrderConfirmed(aggregate, user, email, correlation),
        "OrderConfirmed",
        "ticketing.orders");
    check(
        new OrderCancelled(aggregate, user, email, correlation),
        "OrderCancelled",
        "ticketing.orders");
    check(
        new OrderRefunded(aggregate, user, email, correlation),
        "OrderRefunded",
        "ticketing.orders");
    check(
        new ReservationExpired(aggregate, user, email, correlation),
        "ReservationExpired",
        "ticketing.reservations");
    check(
        new EventCancelled(aggregate, user, email, correlation, "Spring concert"),
        "EventCancelled",
        "ticketing.events");
  }

  private void check(NotificationFact fact, String type, String topic) {
    assertThat(fact.envelope().eventType()).isEqualTo(type);
    assertThat(fact.envelope().data()).isEqualTo(fact);
    assertThat(fact.aggregateId()).isEqualTo(aggregate);
    assertThat(fact.topic()).isEqualTo(topic);
    assertThat(fact.recipientUserId()).isEqualTo(user);
    assertThat(fact.recipientEmail()).isEqualTo(email);
    assertThat(fact.correlationId()).isEqualTo(correlation);
  }

  @Test
  void acceptsQuotedMailboxesAdmittedByRegistration() {
    String quoted = "\"buyer @ desk\"@example.test";
    assertThat(new OrderConfirmed(aggregate, user, quoted, correlation).recipientEmail())
        .isEqualTo(quoted);
  }

  @ParameterizedTest
  @ValueSource(strings = {"", "not an address", "a@b\nc", "a@@b"})
  void rejectsInvalidRecipient(String invalidEmail) {
    assertThatIllegalArgumentException()
        .isThrownBy(() -> new OrderConfirmed(aggregate, user, invalidEmail, correlation));
  }

  @Test
  void rejectsUnusableCorrelationAndTitle() {
    assertThatIllegalArgumentException()
        .isThrownBy(() -> new OrderRefunded(aggregate, user, email, "a".repeat(65)));
    assertThatIllegalArgumentException()
        .isThrownBy(() -> new EventCancelled(aggregate, user, email, correlation, " "));
  }
}
