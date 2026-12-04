"""Verify collection on a local stack after its purchase smoke."""
import json
import os
import time
from urllib.parse import urlencode
from urllib.request import urlopen


def query(expression):
    port = int(os.environ.get("PROMETHEUS_PORT", "9090"))
    url = f"http://127.0.0.1:{port}/api/v1/query?" + urlencode({"query": expression})
    with urlopen(url, timeout=5) as response:
        return json.load(response)["data"]["result"]


def verify():
    jobs = {"ticketing-api", "notification-service"}
    deadline = time.monotonic() + 90
    while time.monotonic() < deadline:
        healthy = {row["metric"]["job"] for row in query("up == 1")}
        published = query('ticketing_outbox_published_total{job="ticketing-api"}')
        attempts = query('ticketing_notification_attempts_total{job="notification-service"}')
        if healthy == jobs and all(sum(float(row["value"][1]) for row in series) >= 2
                                   for series in (published, attempts)):
            base_labels = {"__name__", "job", "instance"}
            if any(set(row["metric"]) != base_labels for row in published):
                raise SystemExit("Unexpected labels on the outbox publication counter")
            for row in attempts:
                if (set(row["metric"]) != base_labels | {"virtual"}
                        or row["metric"]["virtual"] not in {"true", "false"}):
                    raise SystemExit("Unexpected notification attempt labels")
            print("Both targets are UP. Delivery counters and their label sets passed.")
            return
        time.sleep(2)
    raise SystemExit("Timed out verifying targets or delivery counters")


if __name__ == "__main__":
    verify()
