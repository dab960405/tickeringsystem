package com.portfolio.ticketing;

import static org.assertj.core.api.Assertions.assertThat;

import com.portfolio.ticketing.support.AbstractIntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class TicketingApiApplicationIT extends AbstractIntegrationTest {

  @Autowired private TestRestTemplate restTemplate;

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
