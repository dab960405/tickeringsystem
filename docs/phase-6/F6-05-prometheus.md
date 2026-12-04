# Local Prometheus collector

The full profile runs a versioned Prometheus image with a project-scoped data volume and a loopback port. It scrapes both applications over Compose DNS and stores JVM memory and selected delivery counters. Each job has its own read-only credential. The notification service continues to accept its existing server key; the additional metrics credential only grants GET on the scrape endpoint.

To preserve existing environments, a missing scrape key leaves its target DOWN while the collector and application can start. The collector receives only the two scrape variables. Its entrypoint writes private header files on tmpfs before starting Prometheus. Neither key appears in the versioned configuration or process arguments. Access to the Docker daemon remains privileged.

See [Prometheus HTTP header configuration](https://prometheus.io/docs/prometheus/latest/configuration/configuration/#http_config) and [Docker Compose tmpfs mounts](https://docs.docker.com/reference/compose-file/services/#tmpfs).

## Verification

On 2026-12-04, promtool accepted the mounted configuration inside the pinned image. An isolated seven-service project passed 34 API checks for order `efa74edf-2718-4c5e-8d78-c5ea673bb9cb` and returned two distinct notification IDs. PromQL reported both jobs UP, at least two API publications and at least two notification attempts. Publication series carried job and instance labels. Notification attempt series added a boolean virtual-thread label. The checks also passed after recreating the collector on the same volume.

Local Maven verification passed 12 shared-contract tests, five notification unit tests and four delivery integrations. The HTTP test verified that the notification scrape credential cannot query business notifications. Python passed 10 tooling and 11 gateway tests. CI repeats promtool and PromQL verification after its packaged purchase smoke.
