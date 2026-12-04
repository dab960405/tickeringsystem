"""Verify the provisioned dashboard via Grafana after the local purchase smoke."""
import argparse
import base64
from http.client import HTTPConnection
import json
import os
import time


def request(path, payload=None, authenticated=True):
    headers = {"Content-Type": "application/json"}
    if authenticated:
        credential = "admin:" + os.environ["GRAFANA_ADMIN_PASSWORD"]
        headers["Authorization"] = "Basic " + base64.b64encode(credential.encode()).decode()
    connection = HTTPConnection("127.0.0.1", int(os.getenv("GRAFANA_PORT", "3000")), timeout=8)
    try:
        connection.request("GET" if payload is None else "POST", path,
                           json.dumps(payload) if payload is not None else None, headers)
        response = connection.getresponse()
        return response.status, response.read()
    finally:
        connection.close()


def panel_samples(panel):
    target, = panel["targets"]
    if target["datasource"]["uid"] != "ticketing-prometheus":
        raise ValueError("Unexpected panel datasource")
    query = dict(target, intervalMs=5000, maxDataPoints=180)
    status, body = request("/api/ds/query", {"from": "now-15m", "to": "now", "queries": [query]})
    if status != 200:
        raise ValueError(f"Panel query returned HTTP {status}")
    result = json.loads(body)["results"][target["refId"]]
    if result.get("error"):
        raise ValueError(f"Query failed for {panel['title']}")
    for frame in result["frames"]:
        for field, values in zip(frame["schema"]["fields"], frame["data"]["values"]):
            if field["type"] == "number" and values:
                yield field.get("labels", {}), values


def verify(notifications_down, after_kafka_outage):
    path = "/api/dashboards/uid/ticketing-backend"
    if request(path, authenticated=False)[0] != 401:
        raise ValueError("Anonymous dashboard request did not return HTTP 401")
    deadline = time.monotonic() + 90
    while time.monotonic() < deadline:
        status, body = request(path)
        if status == 404:
            time.sleep(2)
            continue
        if status != 200:
            raise ValueError(f"Dashboard request returned HTTP {status}")
        panels = {p["title"]: p for p in json.loads(body)["dashboard"]["panels"]}
        jobs = {labels["job"]: values[-1] for labels, values in panel_samples(panels["Scrape availability"])}
        if jobs == {"ticketing-api": 1, "notification-service": int(not notifications_down)}:
            thresholds = {} if notifications_down else {"Outbox publications": 2, "Notification attempts": 2}
            if after_kafka_outage:
                thresholds["Outbox polling errors"] = 1
            if all(any(value is not None and value >= minimum
                       for _, values in panel_samples(panels[title]) for value in values)
                   for title, minimum in thresholds.items()):
                print(f"Grafana dashboard verified. Scrape availability: {jobs}")
                return
        time.sleep(2)
    raise SystemExit("Dashboard did not show the expected delivery counters or target states")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--notifications-down", action="store_true")
    parser.add_argument("--after-kafka-outage", action="store_true")
    args = parser.parse_args()
    verify(args.notifications_down, args.after_kafka_outage)
