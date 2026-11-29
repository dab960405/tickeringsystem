package com.portfolio.ticketing.messaging;

import static org.assertj.core.api.Assertions.*;
import static org.awaitility.Awaitility.await;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.portfolio.events.OrderConfirmed;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;
import org.apache.kafka.clients.admin.Admin;
import org.apache.kafka.clients.consumer.*;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.kafka.core.KafkaAdmin;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.kafka.KafkaContainer;

@SpringBootTest(
    properties = {"ticketing.messaging.enabled=true", "ticketing.messaging.poll-ms=3600000"})
@Testcontainers
@ActiveProfiles("test")
class OutboxRelayIT {
  @Container @ServiceConnection
  static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:17.11-alpine");

  @Container
  static final GenericContainer<?> redis =
      new GenericContainer<>("redis:7.4.12-alpine").withExposedPorts(6379);

  @Container
  static final KafkaContainer broker =
      new KafkaContainer("apache/kafka:4.4.0").withEnv("KAFKA_AUTO_CREATE_TOPICS_ENABLE", "false");

  @DynamicPropertySource
  static void broker(DynamicPropertyRegistry r) {
    r.add("spring.data.redis.host", redis::getHost);
    r.add("spring.data.redis.port", () -> redis.getMappedPort(6379));
    r.add("spring.kafka.bootstrap-servers", broker::getBootstrapServers);
  }

  @Autowired JdbcTemplate db;
  @Autowired ObjectMapper json;
  @Autowired OutboxRelay relay;
  @Autowired TransactionTemplate tx;

  @Autowired KafkaAdmin kafkaAdmin;

  @BeforeEach
  void waitForTestBrokerToProvisionTopics() {
    await().ignoreExceptions().atMost(Duration.ofSeconds(45)).until(kafkaAdmin::initialize);
  }

  @Test
  void lockedHeadBlocksOnlyItsAggregateAndRollbackAfterAckReplaysTheSameEnvelope()
      throws Exception {
    UUID order = UUID.randomUUID(), independent = UUID.randomUUID();
    var first = insert(order, 1);
    var second = insert(order, 2);
    var other = insert(independent, 1);
    try (var connection = POSTGRES.createConnection("")) {
      connection.setAutoCommit(false);
      try (var lock =
          connection.prepareStatement("SELECT id FROM outbox_events WHERE id=? FOR UPDATE")) {
        lock.setObject(1, first);
        lock.executeQuery().close();
      }
      assertThat(relay.publishNext()).isTrue();
      assertThat(published(other)).isTrue();
      assertThat(relay.publishNext()).isFalse();
      assertThat(published(second)).isFalse();
      connection.rollback();
    }
    tx.executeWithoutResult(status -> {
      assertThat(relay.publishNext()).isTrue();
      status.setRollbackOnly();
    });
    assertThat(published(first)).isFalse();
    try (var workers = Executors.newVirtualThreadPerTaskExecutor()) {
      var start = new CountDownLatch(1);
      Callable<Boolean> work =
          () -> {
            start.await();
            return relay.publishNext();
          };
      var a = workers.submit(work);
      var b = workers.submit(work);
      start.countDown();
      a.get(10, TimeUnit.SECONDS);
      b.get(10, TimeUnit.SECONDS);
    }
    if (!published(second)) assertThat(relay.publishNext()).isTrue();
    assertThat(published(first)).isTrue();
    assertThat(published(second)).isTrue();

    try (var reader =
        new KafkaConsumer<String, String>(
            Map.of(
                ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG,
                broker.getBootstrapServers(),
                ConsumerConfig.GROUP_ID_CONFIG,
                UUID.randomUUID().toString(),
                ConsumerConfig.AUTO_OFFSET_RESET_CONFIG,
                "earliest",
                ConsumerConfig.ENABLE_AUTO_COMMIT_CONFIG,
                false),
            new StringDeserializer(),
            new StringDeserializer())) {
      reader.subscribe(List.of("ticketing.orders"));
      List<UUID> ids = new ArrayList<>();
      await()
          .atMost(Duration.ofSeconds(20))
          .untilAsserted(() -> {
            for (var message : reader.poll(Duration.ofMillis(300))) {
              if (order.toString().equals(message.key())) {
                ids.add(UUID.fromString(json.readTree(message.value()).get("eventId").asText()));
                assertThat(message.headers().lastHeader("X-Correlation-Id")).isNotNull();
              }
            }
            assertThat(ids).containsExactly(first, first, second);
          });
    }
  }

  @Test
  void commitsLocalWorkWithBrokerOfflineThenPublishesAfterRecovery() throws Exception {
    var docker = broker.getDockerClient();
    UUID order = UUID.randomUUID();
    UUID event;
    docker.pauseContainerCmd(broker.getContainerId()).exec();
    try {
      event = insert(order, 1);
      assertThatThrownBy(relay::publishNext).isInstanceOf(RuntimeException.class);
      assertThat(published(event)).isFalse();
    } finally {
      docker.unpauseContainerCmd(broker.getContainerId()).exec();
    }
    await()
        .ignoreExceptions()
        .atMost(Duration.ofSeconds(30))
        .until(() -> relay.publishNext() && published(event));
  }

  @Autowired RelayScheduler scheduler;

  @Test
  void provisionsMissingTopicsAfterStartupAndDrainsPendingWork() throws Exception {
    try (var admin = Admin.create(Map.of("bootstrap.servers", broker.getBootstrapServers()))) {
      admin.deleteTopics(List.of("ticketing.orders")).all().get(15, TimeUnit.SECONDS);
      await()
          .atMost(Duration.ofSeconds(15))
          .until(() -> !admin.listTopics().names().get().contains("ticketing.orders"));
      UUID event = insert(UUID.randomUUID(), 1);
      await()
          .atMost(Duration.ofSeconds(40))
          .until(() -> {
            scheduler.run();
            return published(event);
          });
    }
  }

  private boolean published(UUID id) {
    return Boolean.TRUE.equals(
        db.queryForObject(
            "SELECT published_at IS NOT NULL FROM outbox_events WHERE id=?", Boolean.class, id));
  }

  private UUID insert(UUID order, int sequence) throws Exception {
    var envelope =
        new OrderConfirmed(order, UUID.randomUUID(), "test@example.test", "relay-it").envelope();
    db.update(
        """
        INSERT INTO outbox_events(id,aggregate_type,aggregate_id,event_type,payload,aggregate_sequence)
        VALUES (?,'Order',?,'OrderConfirmed',?::jsonb,?)
        """,
        envelope.eventId(),
        order,
        json.writeValueAsString(envelope),
        sequence);
    return envelope.eventId();
  }
}
