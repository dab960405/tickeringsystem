# Running Ticketing locally

I use the following workflow to run and verify Ticketing locally. I keep the demo isolated from real payment systems and preserve local data unless a disposable environment is explicitly required.

This guide remains the supported local workflow. The [Phase 7 OCI direction](adr/ADR-033-phase-7-oci-portfolio.md) preserves these services but requires a separate reviewed deployment and security runbook. Do not expose the localhost-only payment simulator, development listeners, databases or observability endpoints publicly by following this local guide on a remote host.

## Guided API smoke test

On Linux/macOS with Bash and Python 3, from the repository root:

```bash
bash scripts/local.sh init
bash scripts/local.sh doctor
bash scripts/local.sh infra
SERVER_ADDRESS=127.0.0.1 bash scripts/local.sh run
```

- `init` creates `.env` with random secrets and mode 600; it leaves an existing file untouched.
- `infra` starts **only PostgreSQL and Redis**, which are sufficient for the API when messaging is disabled.
- `run` packages the application without running tests and starts the API in the foreground.
- `bash scripts/local.sh test` runs the complete `./mvnw -B clean verify` suite with Testcontainers.

With the API running, open a second terminal and execute:

```bash
bash scripts/local.sh smoke
```

The smoke script creates a synthetic future event and two buyer accounts. It checks authorization, stock/reservation transitions, idempotent order creation, HMAC signing, duplicate capture/refund processing, ticket issuance/invalidation and refresh-token revocation. It uses the development organizer and venue seeded under an **explicit `dev` Spring profile**; it preserves synthetic records for inspection and never prints credentials, tokens or signatures.

With the local gateway also running, `bash scripts/local.sh role-smoke` checks buyer persistence and the full organizer and administrator workflows. It creates a synthetic event and buyer, and deletes only the disposable venue it creates for the venue deletion check. The JSON output records the functional results and HTTP count. The script defaults to the seeded development roles. `SMOKE_ADMIN_EMAIL` and `SMOKE_ADMIN_PASSWORD` select a different local administrator fixture.

To select your own local fixtures, export `SMOKE_ORGANIZER_EMAIL`, `SMOKE_ORGANIZER_PASSWORD` and `SMOKE_VENUE_ID`. `TICKETING_BASE_URL` can select a **localhost-only** HTTP port. The smoke client rejects redirects so it cannot forward a bearer token to another origin.

Stop the API with `Ctrl+C`. `bash scripts/local.sh stop` stops PostgreSQL and Redis **without deleting persistent data**. The Compose `infra` profile contains PostgreSQL, Redis, Kafka and MongoDB; the helper explicitly selects only PostgreSQL and Redis. To run Compose directly for the API with messaging disabled, use `docker compose --profile infra up -d --wait postgres redis` (not the entire profile). Kafka/MongoDB are not required in that mode.

## Local demo safety and fixture lifetime

If a reservation release response is lost, repeat the same `DELETE /api/v1/reservations/{id}`.
The buyer receives HTTP 204 when their reservation is already cancelled and its stock has been
released. Stock is returned once. Confirmed and expired reservations still return HTTP 409.

The Python gateway and Compose-published infrastructure ports bind to loopback. Both Spring services default to `server.address=127.0.0.1`; `SERVER_ADDRESS` can override it, including through `.env`. Keep the local demo on loopback. Verify on Linux with `ss -ltnp | grep ':8080'` (or `lsof -nP -iTCP:8080 -sTCP:LISTEN`). Do not expose the public development seed credentials or simulated gateway beyond the local machine.

The repeatable development seed uses fixed IDs, relative event dates at insertion and `ON CONFLICT DO NOTHING`. Existing PostgreSQL volumes retain those dates; a months-old demo may contain no currently saleable event. Create a new future event and ticket type through the organizer API/Swagger, then publish it. Use a separate disposable database if a clean seed is needed. Do not delete an existing volume merely to refresh demo fixtures.

## Buyer interface

The Angular 22 client requires Node 24 LTS (24.15 or later) and npm. After starting PostgreSQL, Redis and the API:

```bash
cd frontend
npm ci
cd ..
bash scripts/local.sh ui
```

Open <http://localhost:5173>. The UI supports registration, sign-in, event search, ticket-type/quantity selection, reservation, order creation and simulated successful/failed payments. **My orders** supports pending-order cancellation and simulated refund requests; **My tickets** displays currently valid tickets and their codes, with copy/print actions.

**No real payments are made.** The local Python gateway signs simulated webhook payloads using the same `.env` secret as the API. The HMAC secret never enters the browser. Do not enter payment card data. Session tokens remain in memory; reloading the page requires signing in again, but purchases/tickets remain stored by the backend.

`ui` builds Angular; Python serves the compiled assets and proxies API requests. If Node is outside `PATH`, set `NODE_HOME` in `.env`; the script adds `NODE_HOME/bin`. The server binds only to localhost and is **not suitable for production deployment**. `FRONTEND_PORT` and `TICKETING_API_PORT` select local ports. Stop with `Ctrl+C`.

For architecture, test commands and official sources see the [frontend guide](../frontend/README.md).

## Prerequisites

- Java 21.
- Node 24 LTS (24.15+), npm, Python 3.10+ for the frontend.
- Maven 3.9 or newer (prefer the checked-in Maven Wrapper).
- Docker Engine/Desktop, Docker Compose v2 and a working Docker daemon for Testcontainers.
- Free local ports: PostgreSQL 5432, Redis 6379, API 8080; Kafka 9092 and MongoDB 27017 are needed **when running Phase 5 messaging**, and all may be overridden in `.env`.

## Environment setup

The **recommended** path is `bash scripts/local.sh init`, which safely creates random secrets and a private `.env`. To prepare the file manually, copy the example:

```bash
cp .env.example .env
```

PowerShell:

```powershell
Copy-Item .env.example .env
```

Replace placeholder passwords and secrets. Generate a JWT secret of at least 32 random bytes:

```bash
openssl rand -base64 32
```

Assign it to `JWT_SECRET`, and generate a **different independent** random value for `PAYMENT_WEBHOOK_SECRET`. The API rejects obviously weak HMAC secrets (fewer than 32 characters, known placeholders or repeated single characters), but length validation alone cannot establish entropy. Never commit `.env`.

Docker Compose automatically reads `.env` for interpolation. Java launched directly on the host needs those variables in its process environment.

Bash / Linux / macOS:

```bash
set -a
source ./.env
set +a
```

PowerShell:

```powershell
Get-Content .env | ForEach-Object {
  if ($_ -match '^\s*([^#][^=]*)=(.*)$') {
    [Environment]::SetEnvironmentVariable($matches[1].Trim(), $matches[2].Trim(), 'Process')
  }
}
```

Only source a **trusted, personally controlled** environment file. Reload variables in each new terminal. For local demo development choose `SPRING_PROFILES_ACTIVE=dev` **explicitly** (the example contains that setting). With no active profile, only structural migrations are loaded; demo users are not inserted. Production deployments require their own profile and clean environment. Switching a profile does **not** remove previously seeded accounts.

## Starting infrastructure

To start only the required services, prefer:

```bash
bash scripts/local.sh infra
```

Alternatively, the following starts **all four** Compose infrastructure services, including Kafka and MongoDB for Phase 5 messaging:

```bash
docker compose --profile infra up -d
docker compose ps
```

Compose creates a bridge per project. Use the same project name for subsequent runs to retain its volumes. To run a second project concurrently, choose distinct host ports for its published services. Host ports bind to `127.0.0.1`. Kafka retains its internal listener `kafka:29092`. Previously created containers must be recreated to apply host bind changes, while preserving named volumes. Do not run destructive volume removal.

When starting all four infrastructure dependencies in the `infra` profile, check that they report `healthy` before using them. The eight-service `full` profile is described in [its own procedure](#run-the-full-stack-with-compose):

```bash
docker compose ps
docker compose logs --tail=100 postgres redis kafka mongodb
```

For the relay and consumer, follow the Phase 5 procedure below.

## Phase 5 messaging and recovery

Run `bash scripts/local.sh init` and set `TICKETING_MESSAGING_ENABLED=true` in the local .env. Use a generated NOTIFICATION_API_KEY and an authenticated MONGODB_URI. Run the following from the repository root with the project's trusted .env. The application JARs use the host Kafka listener. The notification service listens on loopback.

```bash
set -a
source ./.env
set +a
docker compose --profile infra up -d --wait postgres redis kafka mongodb
./mvnw -B package -DskipTests
# In separate terminals with the same environment loaded
java -jar ticketing-api/target/ticketing-api-0.1.0-SNAPSHOT.jar
java -jar notification-service/target/notification-service-0.1.0-SNAPSHOT.jar
SMOKE_NOTIFICATIONS=true bash scripts/local.sh smoke
```

The smoke registers a fresh buyer, signs simulated capture and refund callbacks, repeats both requests and polls the protected query for two distinct notifications. It prints their message IDs. The [internal query contract](openapi/notifications-v1.yaml) defines page limits and fields. Services expose health on /actuator/health. Use the same X-Api-Key for the notification service's /actuator/prometheus. The local notification image can be built with `docker build -t ticketing-notifications notification-service` after packaging. On Linux use host networking to preserve loopback addressing for the service and dependencies.

**Broker recovery.** Check the age and count of unpublished outbox rows. Start Kafka, check its advertised host port and check that all three topics and their DLTs exist with three partitions. On first startup the API provisions the topics. If a send fails, the scheduler repeats topic provisioning outside the database transaction at most once per 30 seconds. The relay retries pending rows on its next poll. An uncertain send may have reached Kafka. Preserve the stored UUID and payload.

**Mongo or DLT recovery.** Restore Mongo connectivity and its writable journal. Compare consumer-group offsets with the topic end offsets. Delivery failures and failed DLT publications increment the notification service counters. A DLT publication failure leaves the source offset pending. A confirmed DLT record requires operator review. After fixing the cause, replay its original key and value into the original source partition. Preserve message identity and correlation. Conflicting evidence requires investigation against the outbox. A replay after later events can arrive out of order. Stop the two JARs and use `docker compose --profile infra stop` to retain local data.

## Executing tests

Different commands validate different scopes:

```bash
# Surefire unit tests only (*Test.java):
./mvnw test

# Maven verify without Failsafe integration tests (*IT.java):
./mvnw clean verify -DskipITs

# Full verification: unit + integration tests, JaCoCo and Spotless:
./mvnw -B clean verify
```

- `test` does not run the Failsafe integration-test lifecycle.
- `clean verify -DskipITs` excludes integration tests and cannot demonstrate Testcontainers correctness.
- `clean verify` runs integration tests against disposable Testcontainers PostgreSQL and Redis, plus Kafka and MongoDB in the dedicated messaging suites, and enforces Spotless plus JaCoCo line coverage in `service`/`domain` packages.

The GitHub Actions workflow also runs Angular and Python tests. A **green run against the exact source SHA** is required before a claim of whole-repository CI success.

## Packaging and starting the Java API

With environment variables exported and PostgreSQL/Redis available:

```bash
./mvnw -pl ticketing-api -am package -DskipTests
java -jar ticketing-api/target/ticketing-api-0.1.0-SNAPSHOT.jar
```

The Maven command packages shared module dependencies but deliberately skips tests. Java binds to `SERVER_ADDRESS` (default `127.0.0.1`) and `TICKETING_API_PORT` (default 8080). Keep the terminal open to view diagnostics.

Check health from a separate terminal:

```bash
curl -i http://localhost:8080/actuator/health
```

When Actuator and its reported dependencies are healthy, expect HTTP 200 and `"status":"UP"`. Adjust the port for your configuration. API documentation is available at:

- Swagger UI: <http://localhost:8080/swagger-ui.html>
- OpenAPI JSON: <http://localhost:8080/v3/api-docs>

## Relevant Phase 4 parameters

| Variable | Default | Meaning |
| --- | --- | --- |
| `TICKET_TYPES_CACHE_TTL` | `5m` | Ticket-type metadata cache TTL; Spring duration formats such as `30s` or `5m` |
| `LOGIN_MAX_ATTEMPTS` | `5` | Maximum login attempts per IP/email in a fixed window |
| `LOGIN_WINDOW_SECONDS` | `60` | Login rate-limit window length in seconds |

API Redis command timeout is 500 ms in `application.yml`. Outage integration tests also exercise Lettuce command and connect timeouts configured specifically for the test context.

## Generating the exact webhook HMAC for flow.http

The `POST /api/v1/payments/webhook` endpoint requires `X-Signature` containing the lowercase hexadecimal HMAC-SHA256 of the **exact raw request body**. VS Code REST Client does **not** compute it; generate it separately and copy the digest into `@webhookSignature` in [flow.http](flow.http).

With `PAYMENT_WEBHOOK_SECRET` exported, substitute the real order `id`, `totalAmount` and `currency` from the API response. A single seeded General ticket costs USD 45.00, but the actual order total depends on type and quantity. `PAYLOAD` must match the outgoing JSON **byte for byte**, including property order, spaces and the absence of a trailing newline:

```bash
PAYLOAD='{"orderId":"REPLACE_WITH_ORDER_UUID","status":"SUCCEEDED","providerReference":"smoke-provider-0001","providerEventId":"8f0d3f3d-8a0c-4f1d-a42a-b0f0a55f1001","providerOperationId":"smoke-operation-0001","operationKind":"PAYMENT_CAPTURE","amount":REPLACE_WITH_ORDER_TOTAL_AMOUNT,"currency":"REPLACE_WITH_ORDER_CURRENCY"}'
printf '%s' "$PAYLOAD" | openssl dgst -sha256 -hmac "$PAYMENT_WEBHOOK_SECRET"
```

Copy only the hexadecimal digest shown after `(stdin)=`. Re-sign after **any** raw-body change. The digest itself is not the secret; **never publish `PAYMENT_WEBHOOK_SECRET`**.

## Historical validation provenance

On **2026-11-15**, a Linux Mint host with Java 21 and Docker 29 started PostgreSQL/Redis with Compose, applied Flyway V1–V16 and the development seed, and started the API on port 8080. `scripts/local-smoke.py` recorded **34 HTTP checks** against old `dev` commit `76a0fbb`. A separate full `clean verify` ended in `BUILD SUCCESS` with **567 tests**, no failures/errors/skips and valid JaCoCo/Spotless checks.

This **historical** evidence covers the main buyer purchase/refund path on that source SHA. It is not evidence of current `main` browser verification, all infrastructure services, future-phase functionality, or adversarial recovery checks introduced afterward. Consult Surefire/Failsafe reports and GitHub CI for any later SHA.

## Local adversarial checks

With the API and frontend running, run:

```bash
bash scripts/local.sh adversarial
```

Adding `--with-integration` uses disposable Testcontainers to exercise the recovery, expiration and Redis-outage cases in addition to the local HTTP probes. The harness uses synthetic fixtures and writes JSON/Markdown reports to `reports/adversarial/`. An exit status of **1** indicates a reported failure. Read [adversarial evidence and limitations](ADVERSARIAL_TESTING.md) and the [remediation dossier](audit/MAIN-REMEDIATION-2026-11-21.md).

The older report documents defects discovered on an earlier SHA; subsequent fixes must be checked against their own regression tests and CI, not assumed from historical log files.

<a id="run-the-six-service-backend-with-compose"></a>

### Run the full stack with Compose

**Upgrading an existing Kafka project:** preserve its broker history before the first container recreation. Follow the [Kafka volume upgrade procedure](phase-6/F6-09-kafka-volume-upgrade.md). Fresh projects use the named volume directly.

Run from the repository root with Java 21 and Docker Compose. Keep the host JARs stopped when using the same published ports. The initial package step creates both application JARs from the current checkout.

```bash
bash scripts/local.sh init
./mvnw -B clean verify
docker compose --profile full build ticketing-api notification-service
docker compose --profile full up -d --wait --wait-timeout 240
SMOKE_NOTIFICATIONS=true bash scripts/local.sh smoke
docker compose --profile full down
```

The API and notification ports default to 8080 and 8081 on loopback. Use the existing host port variables for parallel projects. Container clients use the internal PostgreSQL, Redis, Kafka and MongoDB ports independently of host mappings. The generated MongoDB credentials are URI-safe. For credentials with reserved characters, set `COMPOSE_MONGODB_URI` to the percent-encoded URI using `mongodb:27017` as its host. Rebuild the application images after packaging source changes. For diagnosis, run `docker compose --profile full ps` and inspect the affected service's logs. Use the same project name to reattach existing volumes on restart.

### Interpret the backend probes

Send an unauthenticated GET to `/actuator/health/liveness` or `/actuator/health/readiness` on the application's loopback port. Both return a status without component details. HTTP 200 on liveness means the application is alive. HTTP 503 on readiness means it cannot accept its core workload. Aggregate `/actuator/health` can report additional dependency failures.

| Dependency unavailable after startup | API readiness | Notification readiness with messaging enabled |
| --- | --- | --- |
| Kafka or Redis | 200 | 200 |
| PostgreSQL | 503 | 200 |
| MongoDB | 200 | 503 |

Liveness stays independent of all four dependencies. With notification messaging disabled, readiness checks application availability alone. Check the failed datastore's service status and logs, restore it, then poll readiness again. Some database checks take a connection timeout to respond. Compose may mark a service unhealthy before its HTTP probe returns 503. The [health decision](adr/ADR-031-application-health-groups.md) explains the behavior during degradation.

### Inspect Prometheus

The full profile also starts Prometheus on `http://127.0.0.1:9090`. Override `PROMETHEUS_PORT` for another project. New environments receive both scrape keys from `local.sh init`. For an older environment, set `API_METRICS_KEY` and `NOTIFICATION_METRICS_KEY` in its owner-only `.env` to **different** fresh random values (32 bytes each). Recreate the affected services with `docker compose --profile full up -d --wait`. Keep the notification query key separate.

Open **Status → Target health** or query `up` in Prometheus. Expect both jobs to report 1. After the purchase smoke, run `python3 scripts/verify-prometheus.py` with the same exported port override. If a target reports 401, verify its scrape key was configured on both collector and application, then recreate both. Scrape data persists in the project's `prometheus-data` volume across container recreation.

### Scrape the API locally

New environments receive a dedicated random `API_METRICS_KEY` from `bash scripts/local.sh init`. For an existing environment with a missing or empty key, set it in the owner-only `.env` file to a fresh 32-byte random hex value, then recreate the API container or restart its host process. A blank value keeps metrics inaccessible. Send the key only from the server-side collector. To check the scrape from a local Bash shell:

```bash
set -a
source .env
set +a
printf 'X-Api-Key: %s\n' "$API_METRICS_KEY" |
  curl --fail --silent --show-error --header @- \
    "http://127.0.0.1:${TICKETING_API_PORT:-8080}/actuator/prometheus" |
  awk '/^jvm_memory_used_bytes/ && !seen++ {print}'
```

### View the Grafana dashboard

Start the full profile, open `http://127.0.0.1:3000/d/ticketing-backend`, and sign in as `admin` with the bootstrap password from `GRAFANA_ADMIN_PASSWORD` in your private `.env`. Set `GRAFANA_PORT` to use another loopback port. Grafana keeps its database in the project's `grafana-data` volume. Changing the bootstrap environment variable after initial setup does not rotate an existing account password.

Run the purchase smoke and allow two scrape intervals. **Scrape availability** shows one series per service, with 1 for a successful scrape and 0 for a failed scrape. **Outbox publications** and **Notification attempts** show cumulative counts for the running applications. To diagnose an empty panel, check the same expression in Prometheus and inspect its target health. Grafana connects to `http://prometheus:9090` inside the Compose network.

To reproduce the data check on a disposable project, export the Grafana port and local admin password and run `python3 scripts/verify-grafana.py` after the purchase smoke. The verifier uses Grafana's served dashboard definition and datasource query API.

### Verify purchase recovery during a Kafka outage

Use an isolated full-profile project named `ticketing-f6-test-*`. Export the credentials from its owner-only `.env` as for the purchase smoke. Start all eight services and run the normal notification-enabled smoke to establish working delivery. Then run:

```bash
python3 scripts/verify-kafka-recovery.py "$COMPOSE_PROJECT_NAME"
```

The verifier discovers the project's loopback ports, reads the baseline Prometheus relay-error counter, stops Kafka and makes a second purchase and refund. While the broker is stopped, it checks publication markers in PostgreSQL and queries notifications for the new buyer. The Grafana **Outbox polling errors** panel shows the same cumulative relay-error series. After observing an increase the verifier restarts Kafka, waits for the same rows to be marked published and checks the returned notification IDs and types. If publication stalls, inspect broker health, the API's outbox polling logs and notification consumer logs for this project. Retain the outbox and offsets for diagnosis. See [A11 evidence](phase-6/F6-07-kafka-recovery.md).

### Verify store outages

Run one notification-enabled purchase smoke in an otherwise idle, disposable `ticketing-f6-test-*` full project. Export its `.env` as for the purchase smoke. Run `python3 scripts/verify-store-outages.py "$COMPOSE_PROJECT_NAME"` from the repository root. The command discovers the project's published loopback ports.

The Redis case reads the same populated ticket catalog before and during failure and exercises login, refresh and logout. After recovery it opens and refreshes a new session. The PostgreSQL case rejects a registration during failure and checks the user count before and after retrying it. The MongoDB case sends a single synthetic order event, allows the configured retry budget to expire and reads its dead-letter record on the original partition. It verifies the consumer group's committed offset and tests fresh delivery after recovery. A dead-lettered event remains available for operator investigation. The exercise performs no DLT replay.

The MongoDB case can take several minutes with normal driver timeouts. Run it without concurrent orders or other fault exercises in that project so that counter and offset deltas belong to the test. [Acceptance evidence](phase-6/F6-08-store-outages.md).

### Recreate a stack with pending delivery

Start an isolated, otherwise idle `ticketing-f6-test-*` project with all eight services and both scrape targets UP. Keep the same exported Compose settings, ports and credentials throughout. Save a healthy notification-enabled purchase smoke from that project, then run the recreation exercise:

```bash
baseline=$(mktemp)
TICKETING_BASE_URL="http://127.0.0.1:${TICKETING_API_PORT:-8080}" \
  SMOKE_NOTIFICATIONS=true python3 scripts/local-smoke.py > "$baseline"
python3 scripts/verify-kafka-recovery.py "$COMPOSE_PROJECT_NAME" --recreate-with-baseline "$baseline"
```

The verifier creates a second order while Kafka is stopped. It stops both applications, checks their exit status, removes the project's containers and network, and starts its four infrastructure services with the same named volumes. It checks the pending rows before starting the applications. The recovered stack remains running for inspection. Do not remove volumes. A new Redis process starts with an empty ephemeral store; open a fresh session as needed. See [the evidence and verification boundaries](phase-6/F6-09-stack-recreation.md).

### Verify the release candidate on loopback

Use a fresh Compose project, free published ports, Java 21, Node 24, Python 3.11+ and installed Chrome or Chromium. From the repository root, prepare the following environment and keep it for all steps. Use the same eight port overrides in the shell if running a second stack.

```bash
bash scripts/local.sh init
set -a
source .env
set +a
export COMPOSE_PROJECT_NAME="ticketing-f6-test-rc-$(date +%s)" COMPOSE_PROFILES=full
./mvnw -B clean verify
(cd frontend && npm ci && npm test && npm run build && npm run format:check)
python3 -m unittest discover -s frontend -p 'test_*.py' -v
python3 -m unittest discover -s scripts -p 'test_*.py' -v
COMPOSE_PROFILES=infra docker compose config --quiet
docker compose config --quiet
COMPOSE_PROFILES=infra docker compose up -d --wait postgres redis
docker compose ps --services --status running
docker compose build ticketing-api notification-service
docker compose up -d --wait --wait-timeout 240
python3 scripts/verify-release-images.py
baseline=$(mktemp)
TICKETING_BASE_URL="http://127.0.0.1:${TICKETING_API_PORT:-8080}" \
  SMOKE_NOTIFICATIONS=true python3 scripts/local-smoke.py > "$baseline"
python3 frontend/browser_smoke.py --purchase-baseline "$baseline"
```

Expect only PostgreSQL and Redis at the selective startup step. Chrome opens a temporary host gateway on loopback, checks the event deep link twice, registers a fresh buyer, reserves one ticket, simulates payment and reads the issued ticket. The verifier also checks the API's configured and unlisted CORS origins. Playwright Core drives the installed browser and is a development dependency.

Run the Prometheus, Grafana, store outage and recreation checks above sequentially, then use `docker compose down` to release the ports and retain the volumes. The [CI workflow](../.github/workflows/ci.yml) includes the separate host-JAR smoke before running the full profile.
