package com.portfolio.ticketing.messaging;

import java.util.stream.Stream;
import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.KafkaAdmin;
import org.springframework.kafka.support.LoggingProducerListener;
import org.springframework.kafka.support.ProducerListener;

@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(name = "ticketing.messaging.enabled", havingValue = "true")
class NotificationTopics {
  @Bean
  ProducerListener<Object, Object> safeProducerLogging() {
    var listener = new LoggingProducerListener<Object, Object>();
    listener.setIncludeContents(false);
    return listener;
  }

  @Bean
  KafkaAdmin.NewTopics businessAndDeadLetterTopics() {
    return new KafkaAdmin.NewTopics(
        Stream.of("ticketing.orders", "ticketing.reservations", "ticketing.events")
            .flatMap(topic -> Stream.of(topic, topic + ".DLT"))
            .map(topic -> TopicBuilder.name(topic).partitions(3).replicas(1).build())
            .toArray(NewTopic[]::new));
  }
}
