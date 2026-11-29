package com.portfolio.notification;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.cfg.CoercionAction;
import com.fasterxml.jackson.databind.cfg.CoercionInputShape;
import com.fasterxml.jackson.databind.type.LogicalType;
import com.portfolio.events.*;
import java.math.BigInteger;
import java.time.Instant;
import java.util.UUID;
import org.springframework.stereotype.Component;

@Component
class NotificationDecoder {
  private final ObjectMapper json;

  NotificationDecoder(ObjectMapper mapper) {
    json =
        mapper
            .copy()
            .enable(
                DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES,
                DeserializationFeature.FAIL_ON_TRAILING_TOKENS,
                DeserializationFeature.FAIL_ON_MISSING_CREATOR_PROPERTIES,
                DeserializationFeature.FAIL_ON_NULL_CREATOR_PROPERTIES)
            .enable(JsonParser.Feature.STRICT_DUPLICATE_DETECTION);
    json.coercionConfigFor(LogicalType.Textual)
        .setCoercion(CoercionInputShape.Integer, CoercionAction.Fail)
        .setCoercion(CoercionInputShape.Float, CoercionAction.Fail)
        .setCoercion(CoercionInputShape.Boolean, CoercionAction.Fail);
  }

  Decoded decode(String raw, String topic, String key) {
    try {
      JsonNode root = json.readTree(raw);
      if (!root.isObject()
          || root.size() != 5
          || !root.path("version").isIntegralNumber()
          || !root.path("version").bigIntegerValue().equals(BigInteger.ONE)) throw invalid();
      String type = root.required("eventType").textValue();
      Class<? extends NotificationFact> target =
          switch (type) {
            case "OrderConfirmed" -> OrderConfirmed.class;
            case "OrderCancelled" -> OrderCancelled.class;
            case "OrderRefunded" -> OrderRefunded.class;
            case "EventCancelled" -> EventCancelled.class;
            case "ReservationExpired" -> ReservationExpired.class;
            default -> throw invalid();
          };
      var fact = json.treeToValue(root.required("data"), target);
      UUID id = UUID.fromString(root.required("eventId").textValue());
      if (!id.toString().equalsIgnoreCase(root.get("eventId").textValue())
          || !fact.topic().equals(topic)
          || !fact.aggregateId().toString().equals(key)) throw invalid();
      Instant occurred = Instant.parse(root.required("occurredAt").textValue());
      return new Decoded(id, type, occurred, fact, root);
    } catch (Exception ex) {
      throw invalid();
    }
  }

  static class InvalidFact extends RuntimeException {
    InvalidFact() {
      super("Invalid notification event");
    }
  }

  private static InvalidFact invalid() {
    return new InvalidFact();
  }

  record Decoded(
      UUID id, String type, Instant occurredAt, NotificationFact fact, JsonNode evidence) {}
}
