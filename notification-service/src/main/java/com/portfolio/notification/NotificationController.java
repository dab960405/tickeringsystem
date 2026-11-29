package com.portfolio.notification;

import java.util.List;
import java.util.UUID;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@ConditionalOnProperty(name = "ticketing.messaging.enabled", havingValue = "true")
class NotificationController {
  private final NotificationStore store;

  NotificationController(NotificationStore store) {
    this.store = store;
  }

  @GetMapping("/notifications")
  Page notifications(
      @RequestParam UUID userId,
      @RequestParam(defaultValue = "0") int page,
      @RequestParam(defaultValue = "20") int size) {
    long offset = (long) page * size;
    if (page < 0 || size < 1 || size > 100 || offset > Integer.MAX_VALUE)
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid page or size");
    var docs = store.query(userId, (int) offset, size + 1);
    return new Page(page, size, docs.size() > size, docs.stream().limit(size).toList());
  }

  record Page(int page, int size, boolean hasNext, List<NotificationStore.View> content) {}
}
