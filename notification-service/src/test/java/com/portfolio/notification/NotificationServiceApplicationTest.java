package com.portfolio.notification;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.actuate.observability.AutoConfigureObservability;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

@AutoConfigureObservability
@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = "ticketing.notification.metrics-key=test-scrape-only")
class NotificationServiceApplicationTest {

  @Autowired private TestRestTemplate restTemplate;

  @Test
  void scrapeKeyOnlyAuthorizesMetrics() {
    var headers = new HttpHeaders();
    headers.set("X-Api-Key", "test-scrape-only");
    var request = new HttpEntity<>(headers);
    var get = HttpMethod.GET;
    var scrape = restTemplate.exchange("/actuator/prometheus", get, request, String.class);
    assertThat(scrape.getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(scrape.getBody()).contains("jvm_memory_used_bytes");
    assertThat(restTemplate.exchange("/notifications", get, request, String.class).getStatusCode())
        .isEqualTo(HttpStatus.UNAUTHORIZED);
    assertThat(restTemplate.getForEntity("/actuator/prometheus", String.class).getStatusCode())
        .isEqualTo(HttpStatus.UNAUTHORIZED);
  }

  @Test
  void notificationListenerUsesTheConfiguredBindAddress() {
    new ApplicationContextRunner()
        .withInitializer(new ConfigDataApplicationContextInitializer())
        .withPropertyValues("SERVER_ADDRESS=127.0.0.2")
        .run(context ->
            assertThat(context.getEnvironment().getProperty("server.address"))
                .isEqualTo("127.0.0.2"));
  }

  @Test
  void functionalConfigurationRequiresAServerSideKey() {
    new ApplicationContextRunner()
        .withUserConfiguration(NotificationAccessFilter.class)
        .withPropertyValues("ticketing.messaging.enabled=true", "ticketing.notification.api-key=")
        .run(context ->
            assertThat(context.getStartupFailure())
                .hasRootCauseInstanceOf(IllegalStateException.class));
  }

  @Test
  void availabilityProbesArePublicAndStatusOnly() {
    for (String probe : java.util.List.of("liveness", "readiness")) {
      ResponseEntity<String> response =
          restTemplate.getForEntity("/actuator/health/" + probe, String.class);
      assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
      assertThat(response.getBody()).isEqualTo("{\"status\":\"UP\"}");
    }
    assertThat(restTemplate.getForEntity("/actuator/health/db", String.class).getStatusCode())
        .isEqualTo(HttpStatus.UNAUTHORIZED);
  }

  @Test
  void should_reportUp_when_healthEndpointIsCalled() {
    ResponseEntity<String> response = restTemplate.getForEntity("/actuator/health", String.class);

    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
  }
}
