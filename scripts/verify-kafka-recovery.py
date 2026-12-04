"""Check purchase, outbox and notification recovery in a disposable Compose project."""
import argparse
from http.client import HTTPConnection
import json
import os
import re
from pathlib import Path
import subprocess
import sys
import time
from urllib.parse import urlencode
from uuid import UUID


ROOT = Path(__file__).resolve().parents[1]


def get_json(port, path, headers=None):
    connection = HTTPConnection("127.0.0.1", port, timeout=10)
    try:
        connection.request("GET", path, headers=headers or {})
        response = connection.getresponse()
        if response.status != 200:
            raise RuntimeError(f"Service on port {port} returned HTTP {response.status}")
        return json.load(response)
    finally:
        connection.close()


def check(condition, message):
    if not condition:
        raise RuntimeError(message)


def wait_for(condition, message):
    deadline = time.monotonic() + 120
    while time.monotonic() < deadline:
        if condition():
            return
        time.sleep(2)
    raise RuntimeError(message)


def verify(project, restart_baseline=None):
    check(project.startswith("ticketing-f6-test-") and project != "ticketing-f6-test-",
          "Pass a disposable ticketing-f6-test-* project")
    compose = ["docker", "compose", "-p", project, "--profile", "full"]
    ports = {}
    for service, internal in (("ticketing-api", 8080), ("notification-service", 8081),
                              ("prometheus", 9090)):
        binding = subprocess.check_output([*compose, "port", service, str(internal)],
                                          cwd=ROOT, text=True).strip()
        host, port = binding.rsplit(":", 1)
        check(host == "127.0.0.1", f"Expected one loopback port for {service}")
        ports[service] = int(port)

    def run(*args):
        return subprocess.check_output([*compose, *args], cwd=ROOT, text=True, timeout=360).strip()

    def sql(query):
        return subprocess.check_output(
            [*compose, "exec", "-T", "postgres", "sh", "-ec",
             'exec psql -XAt -v ON_ERROR_STOP=1 -U "$POSTGRES_USER" -d "$POSTGRES_DB"'],
            cwd=ROOT, input=query, text=True, timeout=30,
        ).strip()

    def order_state(order):
        state = sql(f"SELECT status, fulfillment_status, refund_status FROM orders WHERE id='{UUID(order)}'")
        check(state == "REFUNDED|FULFILLED|CONFIRMED", "Expected a fulfilled and refunded order")
        return state

    def outbox(order):
        query = f"""SELECT id, event_type, payload->'data'->>'recipientUserId',
                         published_at IS NOT NULL
                  FROM outbox_events WHERE aggregate_type='Order' AND aggregate_id='{UUID(order)}'
                  ORDER BY aggregate_sequence"""
        return [line.split("|") for line in sql(query).splitlines()]

    def notifications(buyer):
        page = get_json(ports["notification-service"], f"/notifications?userId={UUID(buyer)}",
                        {"X-Api-Key": os.environ["NOTIFICATION_API_KEY"]})
        check(not page["hasNext"], "Unexpected additional notifications for the fresh buyer")
        return page["content"]

    def relay_errors():
        query = urlencode({"query": 'sum(ticketing_outbox_poll_errors_total{job="ticketing-api"}) or vector(0)'})
        result = get_json(ports["prometheus"], "/api/v1/query?" + query)
        return float(result["data"]["result"][0]["value"][1])

    def historical_snapshot():
        saved = json.loads(restart_baseline.read_text())
        order = saved["orderId"]
        rows = outbox(order)
        ids = sorted(saved["notificationIds"])
        check(len(set(ids)) == 2 and len(rows) == 2 and sorted(r[0] for r in rows) == ids
              and all(r[3] == "t" for r in rows), "Baseline order does not match published rows")
        docs = notifications(rows[0][2])
        check(sorted(d["eventId"] for d in docs) == ids, "Baseline notifications do not match")
        return order_state(order), rows, sorted(docs, key=lambda d: d["eventId"])

    def kafka_offsets():
        result = run("exec", "-T", "kafka", "/opt/kafka/bin/kafka-get-offsets.sh",
                     "--bootstrap-server", "kafka:29092", "--topic", "ticketing.orders")
        offsets = {int(p): int(n) for _, p, n in (line.split(":") for line in result.splitlines())}
        check(offsets and sum(offsets.values()) > 0, "Expected a nonempty orders topic")
        return offsets

    def infrastructure_snapshot(at):
        description = run("exec", "-T", "kafka", "/opt/kafka/bin/kafka-topics.sh",
                          "--bootstrap-server", "kafka:29092", "--describe", "--topic", "ticketing.orders")
        topic = re.search(r"TopicId:\s*(\S+)", description)
        check(topic is not None, "Missing orders topic ID")
        query = urlencode({"query": 'timestamp(up{job="ticketing-api"} == 1)', "time": at})
        data = get_json(ports["prometheus"], "/api/v1/query?" + query)["data"]["result"]
        check(len(data) == 1, "Expected one healthy API scrape at the baseline timestamp")
        grafana_db = run("exec", "-T", "grafana", "stat", "-c", "%d:%i", "/var/lib/grafana/grafana.db")
        return {"orders topic ID": topic.group(1), "historical scrape timestamp": data[0]["value"][1],
                "Grafana database identity": grafana_db}

    def container_ids():
        return set(run("ps", "--all", "--quiet").splitlines())

    if restart_baseline:
        # The preceding probe exercise can finish while the API is reconnecting to Redis.
        # Readiness deliberately excludes Redis, but the purchase smoke needs full health.
        def all_dependencies_up():
            connection = HTTPConnection("127.0.0.1", ports["ticketing-api"], timeout=45)
            try:
                connection.request("GET", "/actuator/health")
                response = connection.getresponse()
                if response.status == 503:
                    return False
                check(response.status == 200, f"Unexpected aggregate health response: {response.status}")
                return json.load(response)["status"] == "UP"
            finally:
                connection.close()

        wait_for(all_dependencies_up, "API dependencies did not recover before the restart exercise")
        original = historical_snapshot()
        timestamp = time.time()
        infrastructure = infrastructure_snapshot(timestamp)
        old_offsets = kafka_offsets()
        old_containers = container_ids()
        check(len(old_containers) == 8, "Expected eight baseline containers")

    running = subprocess.check_output([*compose, "ps", "--status", "running", "--services", "kafka"],
                                      cwd=ROOT, text=True).strip()
    check(running == "kafka", "Expected a running Kafka broker before the outage")
    baseline = relay_errors()
    try:
        subprocess.run([*compose, "stop", "kafka"], check=True, cwd=ROOT)
        smoke = json.loads(subprocess.check_output(
            [sys.executable, "scripts/local-smoke.py"], cwd=ROOT, text=True, timeout=180,
            env={**os.environ, "TICKETING_BASE_URL": f"http://127.0.0.1:{ports['ticketing-api']}",
                 "SMOKE_NOTIFICATIONS": "false"},
        ))
        order = smoke["orderId"]
        rows = outbox(order)
        check([r[1] for r in rows] == ["OrderConfirmed", "OrderRefunded"],
              "Expected one confirmation followed by one refund")
        buyer = rows[0][2]
        check(all(r[2:] == [buyer, "f"] for r in rows), "Expected two pending rows for one buyer")
        check(not notifications(buyer), "Notification visible while Kafka is offline")
        wait_for(lambda: relay_errors() > baseline, "Prometheus did not observe a relay error")
        print(f"Order {order}: {smoke['http_checks']} HTTP checks, two pending events, zero notifications.")
        if restart_baseline:
            order_state(order)
            run("stop", "--timeout", "60", "ticketing-api", "notification-service")
            for service in ("ticketing-api", "notification-service"):
                container = run("ps", "--all", "--quiet", service)
                state = subprocess.check_output(
                    ["docker", "inspect", "--format", "{{.State.Status}} {{.State.ExitCode}}", container],
                    text=True,
                ).strip()
                check(state in {"exited 0", "exited 143"}, f"{service} shutdown state: {state}")
            run("down", "--timeout", "60")
            run("up", "-d", "--pull", "never", "--wait", "--wait-timeout", "240",
                "postgres", "redis", "mongodb", "kafka")
            check(outbox(order) == rows, "Pending outbox changed before application restart")
            order_state(order)
            check(kafka_offsets() == old_offsets, "Orders topic end offsets did not survive recreation")
            print("Recreated infrastructure retained the refunded order and both pending rows.")
    finally:
        if restart_baseline:
            run("up", "-d", "--pull", "never", "--no-recreate", "--wait", "--wait-timeout", "300")
        else:
            subprocess.run([*compose, "start", "kafka"], check=True, cwd=ROOT)

    published = [row[:3] + ["t"] for row in rows]
    wait_for(lambda: outbox(order) == published, "Expected the same two rows to become published")
    expected = sorted((row[0], row[1]) for row in rows)

    def delivered():
        docs = notifications(buyer)
        return (sorted((doc["eventId"], doc["type"]) for doc in docs) == expected
                and all(doc["status"] == "SENT" and order in doc["body"] for doc in docs))

    wait_for(delivered, "Notification IDs, types, status or order did not match the published rows")
    if restart_baseline:
        new_containers = container_ids()
        check(len(new_containers) == 8 and not old_containers.intersection(new_containers),
              "Expected eight new containers")
        check(historical_snapshot() == original, "Prior order or notification documents changed")
        recovered_infrastructure = infrastructure_snapshot(timestamp)
        for name, previous in infrastructure.items():
            current = recovered_infrastructure[name]
            check(current == previous, f"{name} changed from {previous} to {current}")
        print("All eight containers replaced; prior order and both original notifications preserved.")
    print(f"Kafka restored: both rows published; exactly two matching notifications for order {order}.")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("project")
    parser.add_argument("--recreate-with-baseline", type=Path, metavar="SMOKE_JSON",
                        help="Recreate this disposable stack using its existing volumes during the outage")
    args = parser.parse_args()
    verify(args.project, args.recreate_with_baseline)
