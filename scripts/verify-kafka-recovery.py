"""Check purchase, outbox and notification recovery in a disposable Compose project."""
import argparse
from http.client import HTTPConnection
import json
import os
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


def verify(project):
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

    def outbox(order):
        sql = f"""SELECT id, event_type, payload->'data'->>'recipientUserId',
                         published_at IS NOT NULL
                  FROM outbox_events WHERE aggregate_type='Order' AND aggregate_id='{UUID(order)}'
                  ORDER BY aggregate_sequence"""
        rows = subprocess.check_output(
            [*compose, "exec", "-T", "postgres", "sh", "-ec",
             'exec psql -XAt -v ON_ERROR_STOP=1 -U "$POSTGRES_USER" -d "$POSTGRES_DB"'],
            cwd=ROOT, input=sql, text=True,
        )
        return [line.split("|") for line in rows.splitlines()]

    def notifications(buyer):
        page = get_json(ports["notification-service"], f"/notifications?userId={UUID(buyer)}",
                        {"X-Api-Key": os.environ["NOTIFICATION_API_KEY"]})
        check(not page["hasNext"], "Unexpected additional notifications for the fresh buyer")
        return page["content"]

    def relay_errors():
        query = urlencode({"query": 'sum(ticketing_outbox_poll_errors_total{job="ticketing-api"}) or vector(0)'})
        result = get_json(ports["prometheus"], "/api/v1/query?" + query)
        return float(result["data"]["result"][0]["value"][1])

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
    finally:
        subprocess.run([*compose, "start", "kafka"], check=True, cwd=ROOT)

    published = [row[:3] + ["t"] for row in rows]
    wait_for(lambda: outbox(order) == published, "Expected the same two rows to become published")
    expected = sorted((row[0], row[1]) for row in rows)

    def delivered():
        docs = notifications(buyer)
        return (sorted((doc["eventId"], doc["type"]) for doc in docs) == expected
                and all(doc["status"] == "SENT" and order in doc["body"] for doc in docs))

    wait_for(delivered, "Notification IDs, types, status or order did not match the published rows")
    print(f"Kafka restored: both rows published; exactly two matching notifications for order {order}.")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("project")
    verify(parser.parse_args().project)
