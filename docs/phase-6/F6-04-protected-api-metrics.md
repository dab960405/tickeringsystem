# Protected API metrics

The API uses the Spring Boot managed Micrometer Prometheus registry. Spring Security authorizes the Actuator endpoint with a dedicated server-side credential. GET requires an exact match on X-Api-Key. An empty configured key disables scrape access. The key grants no business permissions. The development gateway only forwards business API paths, and the API CORS allowlist excludes this header.

Use a distinct API scrape key in the collector. Keep the existing notification query and scrape contract during this increment. Collector provisioning, notification credential separation for the collector, dashboard series and outage recovery evidence are tracked separately in the [acceptance map](F6-01-compose-network.md).

See [Spring Boot 3.5 Prometheus export](https://docs.spring.io/spring-boot/3.5/reference/actuator/metrics.html#actuator.metrics.export.prometheus).

## Verification

On 2026-12-04 the packaged API in an isolated Compose project returned HTTP 401 to an anonymous scrape and exported JVM memory samples with the configured key. Recreating the API with a blank key returned HTTP 401 for a supplied credential. The HTTP integration test also rejects an incorrect key and rejects the scrape key on the authenticated ticket query. Maven clean verify passed 433 unit and 215 integration tests with zero failures, errors or skips. Python passed 20 tests. The CI container smoke checks for the outbox publication counter after the simulated purchase.
