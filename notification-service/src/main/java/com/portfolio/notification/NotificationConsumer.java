package com.portfolio.notification;

import io.micrometer.core.instrument.MeterRegistry;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.Acknowledgment;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "ticketing.messaging.enabled", havingValue = "true")
class NotificationConsumer {
  private static final Logger LOG = LoggerFactory.getLogger(NotificationConsumer.class);
  private final NotificationDecoder decoder;
  private final NotificationStore store;
  private final MeterRegistry metrics;

  NotificationConsumer(
      NotificationDecoder decoder, NotificationStore store, MeterRegistry metrics) {
    this.decoder = decoder;
    this.store = store;
    this.metrics = metrics;
  }

  @KafkaListener(
      id = "ticketing-notifications",
      topics = {"ticketing.orders", "ticketing.events", "ticketing.reservations"})
  void receive(ConsumerRecord<String, String> record, Acknowledgment acknowledgment) {
    var event = decoder.decode(record.value(), record.topic(), record.key());
    String previous = MDC.get("correlationId");
    try {
      MDC.put("correlationId", event.fact().correlationId());
      metrics
          .counter(
              "ticketing.notification.attempts",
              "virtual",
              Boolean.toString(Thread.currentThread().isVirtual()))
          .increment();
      store.record(event);
      acknowledgment.acknowledge();
      LOG.info("Recorded notification eventId={} type={}", event.id(), event.type());
    } finally {
      if (previous == null) MDC.remove("correlationId");
      else MDC.put("correlationId", previous);
    }
  }
}
