package com.portfolio.notification;

import jakarta.servlet.*;
import jakarta.servlet.http.*;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Set;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
class NotificationAccessFilter extends OncePerRequestFilter {
  private final byte[] expected;

  private final byte[] metricsKey;

  NotificationAccessFilter(
      @Value("${ticketing.messaging.enabled:false}") boolean enabled,
      @Value("${ticketing.notification.api-key:}") String key,
      @Value("${ticketing.notification.metrics-key:}") String metricsKey) {
    if (enabled && key.isBlank())
      throw new IllegalStateException("NOTIFICATION_API_KEY is required");
    this.metricsKey =
        metricsKey.isBlank() ? new byte[0] : metricsKey.getBytes(StandardCharsets.UTF_8);
    expected = key.getBytes(StandardCharsets.UTF_8);
  }

  @Override
  protected void doFilterInternal(
      HttpServletRequest req, HttpServletResponse res, FilterChain chain)
      throws IOException, ServletException {
    String path = req.getRequestURI();
    if (path.equals("/actuator/health")
        || Set.of("/actuator/health/liveness", "/actuator/health/readiness").contains(path)) {
      chain.doFilter(req, res);
      return;
    }
    String supplied = req.getHeader("X-Api-Key");
    byte[] actual = supplied == null ? new byte[0] : supplied.getBytes(StandardCharsets.UTF_8);
    boolean metricsRequest = path.equals("/actuator/prometheus") && req.getMethod().equals("GET");
    if (!(expected.length > 0 && MessageDigest.isEqual(expected, actual))
        && !(metricsRequest
            && metricsKey.length > 0
            && MessageDigest.isEqual(metricsKey, actual))) {
      res.setStatus(401);
      return;
    }
    chain.doFilter(req, res);
  }
}
