package com.portfolio.ticketing.messaging;

import io.micrometer.core.instrument.MeterRegistry;
import java.time.Instant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.core.KafkaAdmin;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "ticketing.messaging.enabled", havingValue = "true")
public class RelayScheduler {
  private static final Logger LOG = LoggerFactory.getLogger(RelayScheduler.class);
  private final OutboxRelay relay;

  private final KafkaAdmin admin;
  private final MeterRegistry meters;
  private Instant nextProvisioningAttempt = Instant.MIN;

  public RelayScheduler(OutboxRelay relay, KafkaAdmin admin, MeterRegistry meters) {
    this.admin = admin;
    this.meters = meters;
    this.relay = relay;
  }

  @Scheduled(
      fixedDelayString = "${ticketing.messaging.poll-ms:1000}",
      initialDelayString = "${ticketing.messaging.poll-ms:1000}")
  public void run() {
    try {
      for (int i = 0; i < 50; i++) {
        if (!relay.publishNext()) return;
        meters.counter("ticketing.outbox.published").increment();
      }
    } catch (RuntimeException e) {
      meters.counter("ticketing.outbox.poll.errors").increment();
      LOG.warn(
          "Outbox polling interrupted. Pending rows will be retried ({})",
          e.getClass().getSimpleName());
      var now = Instant.now();
      if (now.isAfter(nextProvisioningAttempt)) {
        nextProvisioningAttempt = now.plusSeconds(30);
        admin.initialize();
      }
    }
  }
}
