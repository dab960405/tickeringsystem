package com.portfolio.ticketing.messaging;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.portfolio.events.*;
import java.util.UUID;
import java.util.stream.Stream;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

class NotificationWireContractTest {
  private static Stream<NotificationFact> facts() {
    UUID id = UUID.randomUUID();
    UUID user = UUID.randomUUID();
    String email = "recipient@example.test";
    String correlation = "request-42";
    return Stream.of(
        new OrderConfirmed(id, user, email, correlation),
        new OrderCancelled(id, user, email, correlation),
        new OrderRefunded(id, user, email, correlation),
        new ReservationExpired(id, user, email, correlation),
        new EventCancelled(id, user, email, correlation, "Concert"));
  }

  @ParameterizedTest
  @MethodSource("facts")
  void roundTripsPersistedV1Evidence(NotificationFact fact) throws Exception {
    ObjectMapper mapper =
        new ObjectMapper()
            .findAndRegisterModules()
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
    var expected = fact.envelope();
    var bytes = mapper.writeValueAsBytes(expected);
    var json = mapper.readTree(bytes);
    assertThat(json.size()).isEqualTo(5);
    assertThat(json.get("version").asInt()).isEqualTo(1);
    assertThat(json.get("occurredAt").isTextual()).isTrue();
    assertThat(json.get("data").has("topic")).isFalse();
    assertThat(json.get("data").has("aggregateId")).isFalse();
    var type =
        mapper.getTypeFactory().constructParametricType(EventEnvelope.class, fact.getClass());
    EventEnvelope<?> decoded = mapper.readValue(bytes, type);
    assertThat(decoded).isEqualTo(expected);
  }
}
