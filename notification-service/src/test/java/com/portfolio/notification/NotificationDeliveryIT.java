package com.portfolio.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.portfolio.events.*;
import io.micrometer.core.instrument.MeterRegistry;
import java.time.Duration;
import java.time.Instant;
import java.util.*;
import java.util.Date;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;
import org.apache.kafka.clients.admin.*;
import org.apache.kafka.clients.consumer.*;
import org.apache.kafka.common.TopicPartition;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.bson.Document;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.http.*;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.MongoDBContainer;
import org.testcontainers.junit.jupiter.*;
import org.testcontainers.kafka.KafkaContainer;
import org.testcontainers.utility.DockerImageName;

@Testcontainers
@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = {
      "ticketing.messaging.enabled=true",
      "ticketing.notification.api-key=local-it-key"
    })
class NotificationDeliveryIT {
  @Container
  static final KafkaContainer kafka =
      new KafkaContainer("apache/kafka:4.4.0").withEnv("KAFKA_AUTO_CREATE_TOPICS_ENABLE", "false");

  @Container
  static final MongoDBContainer mongo = new MongoDBContainer(DockerImageName.parse("mongo:7.0.45"));

  @DynamicPropertySource
  static void setup(DynamicPropertyRegistry r) throws Exception {
    try (var admin =
        Admin.create(
            Map.of(AdminClientConfig.BOOTSTRAP_SERVERS_CONFIG, kafka.getBootstrapServers()))) {
      List<NewTopic> topics = new ArrayList<>();
      for (String name :
          List.of("ticketing.orders", "ticketing.events", "ticketing.reservations")) {
        topics.add(new NewTopic(name, 3, (short) 1));
        topics.add(new NewTopic(name + ".DLT", 3, (short) 1));
      }
      admin.createTopics(topics).all().get(15, TimeUnit.SECONDS);
    }
    r.add("spring.kafka.bootstrap-servers", kafka::getBootstrapServers);
    r.add(
        "spring.data.mongodb.uri",
        () ->
            mongo.getReplicaSetUrl("ticketing")
                + "?serverSelectionTimeoutMS=1500&socketTimeoutMS=1500&retryWrites=false");
  }

  @Autowired KafkaTemplate<String, String> producer;
  @Autowired ObjectMapper json;
  @Autowired MongoTemplate db;
  @Autowired MeterRegistry metrics;
  @Autowired TestRestTemplate http;

  @Test
  void deduplicatesAndQuarantinesConflictsBeforeCommittingOffsets() throws Exception {
    var fact =
        new OrderConfirmed(UUID.randomUUID(), UUID.randomUUID(), "buyer@example.test", "notify-it");
    var envelope = fact.envelope();
    String payload = json.writeValueAsString(envelope);
    send(fact, payload);
    send(fact, payload);
    send(fact, payload.replace("buyer@example.test", "other@example.test"));
    long invalidOffset = send(fact, payload.replace("\"version\":1", "\"version\":2"));
    await()
        .atMost(Duration.ofSeconds(30))
        .untilAsserted(() -> assertThat(offset()).isEqualTo(invalidOffset + 1));
    var docs = db.getCollection("notifications");
    assertThat(docs.countDocuments(new Document("_id", envelope.eventId().toString()))).isOne();
    var doc = docs.find(new Document("_id", envelope.eventId().toString())).first();
    assertThat(doc.getString("recipientEmail")).isEqualTo(fact.recipientEmail());
    assertThat(
            metrics.get("ticketing.notification.attempts").tag("virtual", "true").counter().count())
        .isGreaterThanOrEqualTo(3d);
    try (var reader =
        new KafkaConsumer<String, String>(
            Map.of(
                ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG,
                kafka.getBootstrapServers(),
                ConsumerConfig.GROUP_ID_CONFIG,
                "dlt-inspector",
                ConsumerConfig.AUTO_OFFSET_RESET_CONFIG,
                "earliest"),
            new StringDeserializer(),
            new StringDeserializer())) {
      reader.subscribe(List.of("ticketing.orders.DLT"));
      List<String> dlts = new ArrayList<>();
      await()
          .atMost(Duration.ofSeconds(20))
          .untilAsserted(() -> {
            reader
                .poll(Duration.ofMillis(300))
                .forEach(rec -> {
                  if (rec.key().equals(fact.aggregateId().toString())) dlts.add(rec.value());
                });
            assertThat(dlts)
                .containsExactly(
                    payload.replace("buyer@example.test", "other@example.test"),
                    payload.replace("\"version\":1", "\"version\":2"));
          });
    }
    String path = "/notifications?userId=" + fact.recipientUserId();
    assertThat(http.getForEntity(path, String.class).getStatusCode())
        .isEqualTo(HttpStatus.UNAUTHORIZED);
    assertThat(get(path, "wrong").getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    var body = json.readTree(get(path, "local-it-key").getBody());
    assertThat(body.get("content").size()).isOne();
    assertThat(body.at("/content/0/eventId").asText()).isEqualTo(envelope.eventId().toString());
    assertThat(get(path + "&size=101", "local-it-key").getStatusCode())
        .isEqualTo(HttpStatus.BAD_REQUEST);
    assertThat(
            json.readTree(
                    get("/notifications?userId=" + UUID.randomUUID(), "local-it-key").getBody())
                .get("content")
                .size())
        .isZero();
  }

  @Test
  void pagesOneRecipientInStableOrderWhenTimestampsMatch() throws Exception {
    UUID user = UUID.randomUUID();
    var first =
        new OrderConfirmed(UUID.randomUUID(), user, "test@example.test", "page-one").envelope();
    var second =
        new OrderRefunded(first.data().aggregateId(), user, "test@example.test", "page-two")
            .envelope();
    send(first.data(), json.writeValueAsString(first));
    long last = send(second.data(), json.writeValueAsString(second));
    await()
        .atMost(Duration.ofSeconds(30))
        .untilAsserted(() -> assertThat(offset()).isEqualTo(last + 1));
    db.getCollection("notifications")
        .updateMany(
            new Document("recipientUserId", user.toString()),
            new Document("$set", new Document("createdAt", Date.from(Instant.EPOCH))));
    var ids =
        Stream.of(first.eventId(), second.eventId())
            .map(UUID::toString)
            .sorted(Comparator.reverseOrder())
            .toList();
    String path = "/notifications?userId=" + user + "&size=1&page=";
    var one = json.readTree(get(path + "0", "local-it-key").getBody());
    var two = json.readTree(get(path + "1", "local-it-key").getBody());
    assertThat(one.at("/content/0/eventId").asText()).isEqualTo(ids.getFirst());
    assertThat(one.get("hasNext").booleanValue()).isTrue();
    assertThat(two.at("/content/0/eventId").asText()).isEqualTo(ids.getLast());
    assertThat(two.get("hasNext").booleanValue()).isFalse();
  }

  @Test
  void confirmsDeadLetterAfterThreeFailedWrites() throws Exception {
    var fact =
        new OrderConfirmed(
            UUID.randomUUID(), UUID.randomUUID(), "buyer@example.test", "mongo-outage");
    String payload = json.writeValueAsString(fact.envelope());
    double before = counter("ticketing.notification.delivery.errors");
    var docker = mongo.getDockerClient();
    docker.pauseContainerCmd(mongo.getContainerId()).exec();
    try {
      long source = send(fact, payload);
      await()
          .atMost(Duration.ofSeconds(45))
          .untilAsserted(() -> assertThat(offset()).isEqualTo(source + 1));
      assertThat(counter("ticketing.notification.delivery.errors") - before).isEqualTo(3d);
      try (var reader =
          new KafkaConsumer<String, String>(
              Map.of(
                  ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG,
                  kafka.getBootstrapServers(),
                  ConsumerConfig.GROUP_ID_CONFIG,
                  "mongo-outage-dlt",
                  ConsumerConfig.AUTO_OFFSET_RESET_CONFIG,
                  "earliest"),
              new StringDeserializer(),
              new StringDeserializer())) {
        reader.subscribe(List.of("ticketing.orders.DLT"));
        await()
            .atMost(Duration.ofSeconds(20))
            .until(() -> {
              for (var record : reader.poll(Duration.ofMillis(300))) {
                if (record.value().equals(payload) && record.partition() == 0) return true;
              }
              return false;
            });
      }
    } finally {
      docker.unpauseContainerCmd(mongo.getContainerId()).exec();
    }
  }

  @Test
  void holdsOffsetWhenDeadLetterTopicIsUnavailable() throws Exception {
    var fact =
        new OrderConfirmed(
            UUID.randomUUID(), UUID.randomUUID(), "buyer@example.test", "dlt-outage");
    double before = counter("ticketing.notification.dlt.errors");
    long source;
    try (var admin =
        Admin.create(
            Map.of(AdminClientConfig.BOOTSTRAP_SERVERS_CONFIG, kafka.getBootstrapServers()))) {
      admin.deleteTopics(List.of("ticketing.orders.DLT")).all().get(10, TimeUnit.SECONDS);
      try {
        source = send(fact, "{}");
        await()
            .atMost(Duration.ofSeconds(30))
            .until(() -> counter("ticketing.notification.dlt.errors") > before);
        assertThat(offset()).isLessThanOrEqualTo(source);
      } finally {
        admin
            .createTopics(List.of(new NewTopic("ticketing.orders.DLT", 3, (short) 1)))
            .all()
            .get(10, TimeUnit.SECONDS);
      }
    }
    await()
        .atMost(Duration.ofSeconds(30))
        .untilAsserted(() -> assertThat(offset()).isEqualTo(source + 1));
  }

  private double counter(String name) {
    var meter = metrics.find(name).counter();
    return meter == null ? 0 : meter.count();
  }

  private ResponseEntity<String> get(String path, String key) {
    var h = new HttpHeaders();
    h.set("X-Api-Key", key);
    return http.exchange(path, HttpMethod.GET, new HttpEntity<>(h), String.class);
  }

  private long send(NotificationFact fact, String payload) throws Exception {
    return producer
        .send(fact.topic(), 0, fact.aggregateId().toString(), payload)
        .get(10, TimeUnit.SECONDS)
        .getRecordMetadata()
        .offset();
  }

  private long offset() throws Exception {
    try (var admin =
        Admin.create(
            Map.of(AdminClientConfig.BOOTSTRAP_SERVERS_CONFIG, kafka.getBootstrapServers()))) {
      var offsets =
          admin
              .listConsumerGroupOffsets("ticketing-notifications")
              .partitionsToOffsetAndMetadata()
              .get(5, TimeUnit.SECONDS);
      var entry = offsets.get(new TopicPartition("ticketing.orders", 0));
      return entry == null ? -1 : entry.offset();
    }
  }
}
