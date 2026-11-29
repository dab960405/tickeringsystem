package com.portfolio.notification;

import io.micrometer.core.instrument.MeterRegistry;
import java.time.Duration;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.common.TopicPartition;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.task.SimpleAsyncTaskExecutor;
import org.springframework.kafka.config.ConcurrentKafkaListenerContainerFactory;
import org.springframework.kafka.core.ConsumerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.*;
import org.springframework.kafka.support.LoggingProducerListener;
import org.springframework.kafka.support.ProducerListener;
import org.springframework.util.backoff.FixedBackOff;

@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(name = "ticketing.messaging.enabled", havingValue = "true")
class NotificationKafkaConfiguration {
  @Bean
  ProducerListener<Object, Object> safeProducerLogging() {
    var listener = new LoggingProducerListener<Object, Object>();
    listener.setIncludeContents(false);
    return listener;
  }

  @Bean
  SimpleAsyncTaskExecutor notificationThreads() {
    var executor = new SimpleAsyncTaskExecutor("notification-consumer-");
    executor.setVirtualThreads(true);
    return executor;
  }

  @Bean
  ConcurrentKafkaListenerContainerFactory<String, String> kafkaListenerContainerFactory(
      ConsumerFactory<String, String> consumers,
      KafkaTemplate<String, String> producer,
      SimpleAsyncTaskExecutor notificationThreads,
      MeterRegistry metrics) {
    var recoverer =
        new DeadLetterPublishingRecoverer(
            producer, (r, ex) -> new TopicPartition(r.topic() + ".DLT", r.partition()));
    recoverer.setFailIfSendResultIsError(true);
    recoverer.setWaitForSendResultTimeout(Duration.ofSeconds(4));
    recoverer.setVerifyPartition(false);
    recoverer.setLogRecoveryRecord(false);
    var handler = new DefaultErrorHandler(recoverer, new FixedBackOff(1000, 2));
    // A single Mongo outage can change from a socket error to a server-selection timeout.
    handler.setResetStateOnExceptionChange(false);
    handler.setResetStateOnRecoveryFailure(false);
    handler.addNotRetryableExceptions(NotificationDecoder.InvalidFact.class);
    handler.setCommitRecovered(true);
    handler.setRetryListeners(
        new RetryListener() {
          @Override
          public void failedDelivery(ConsumerRecord<?, ?> record, Exception ex, int attempt) {
            metrics.counter("ticketing.notification.delivery.errors").increment();
          }

          @Override
          public void recoveryFailed(
              ConsumerRecord<?, ?> record, Exception original, Exception failure) {
            metrics.counter("ticketing.notification.dlt.errors").increment();
          }
        });
    var factory = new ConcurrentKafkaListenerContainerFactory<String, String>();
    factory.setConsumerFactory(consumers);
    factory.setCommonErrorHandler(handler);
    factory.getContainerProperties().setAckMode(ContainerProperties.AckMode.MANUAL_IMMEDIATE);
    factory.getContainerProperties().setSyncCommits(true);
    factory.getContainerProperties().setListenerTaskExecutor(notificationThreads);
    return factory;
  }
}
