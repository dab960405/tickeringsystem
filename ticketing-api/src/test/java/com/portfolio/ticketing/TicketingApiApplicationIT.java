package com.portfolio.ticketing;

import static org.assertj.core.api.Assertions.assertThat;

import com.portfolio.ticketing.support.AbstractIntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.actuate.observability.AutoConfigureObservability;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

@AutoConfigureObservability
@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = "ticketing.metrics.scrape-key=integration-test-scraper")
class TicketingApiApplicationIT extends AbstractIntegrationTest {

  @Autowired private TestRestTemplate restTemplate;

  @Test
  void prometheusRequiresItsOwnKey() {
    String path = "/actuator/prometheus";
    assertThat(restTemplate.getForEntity(path, String.class).getStatusCode())
        .isEqualTo(HttpStatus.UNAUTHORIZED);
    HttpHeaders headers = new HttpHeaders();
    headers.set("X-Api-Key", "wrong");
    assertThat(
            restTemplate
                .exchange(path, HttpMethod.GET, new HttpEntity<>(headers), String.class)
                .getStatusCode())
        .isEqualTo(HttpStatus.UNAUTHORIZED);
    headers.set("X-Api-Key", "integration-test-scraper");
    var request = new HttpEntity<>(headers);
    var scrape = restTemplate.exchange(path, HttpMethod.GET, request, String.class);
    assertThat(scrape.getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(scrape.getBody())
        .contains("jvm_memory_used_bytes")
        .doesNotContain("integration-test-scraper");
    assertThat(
            restTemplate
                .exchange("/api/v1/me/tickets", HttpMethod.GET, request, String.class)
                .getStatusCode())
        .isEqualTo(HttpStatus.UNAUTHORIZED);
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
