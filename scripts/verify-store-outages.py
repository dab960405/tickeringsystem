"""Exercise Redis, PostgreSQL and MongoDB failure policies on a disposable full stack."""
import argparse
from contextlib import contextmanager
from datetime import datetime, timezone
from http.client import HTTPConnection
import json
import os
from pathlib import Path
import secrets
import subprocess
import time
from urllib.parse import urlencode
from uuid import UUID, uuid4


ROOT = Path(__file__).resolve().parents[1]


def require(condition, message):
    if not condition:
        raise RuntimeError(message)


def eventually(test, message, timeout=180):
    deadline = time.monotonic() + timeout
    while time.monotonic() < deadline:
        if test():
            return
        time.sleep(2)
    raise RuntimeError(message)


class Stack:
    def __init__(self, project):
        require(project.startswith("ticketing-f6-test-") and project != "ticketing-f6-test-",
                "Expected a disposable ticketing-f6-test-* project")
        self.command = ["docker", "compose", "-p", project, "--profile", "full"]
        self.ports = {}
        for name, port in (("ticketing-api", 8080), ("notification-service", 8081), ("prometheus", 9090)):
            host, mapped = self.run("port", name, str(port)).strip().rsplit(":", 1)
            require(host == "127.0.0.1", "Expected a loopback port")
            self.ports[name] = int(mapped)

    def run(self, *args, stdin=None, timeout=60):
        return subprocess.check_output([*self.command, *args], cwd=ROOT, input=stdin,
                                       text=True, timeout=timeout)

    @contextmanager
    def outage(self, service):
        require(self.run("ps", "--status", "running", "--services", service).strip() == service,
                f"{service} must be running before the exercise")
        try:
            self.run("stop", service)
            yield
        finally:
            self.run("up", "-d", "--no-deps", "--no-recreate", "--pull", "never",
                     "--wait", "--wait-timeout", "150", service, timeout=180)

    def http(self, path, *, service="ticketing-api", body=None, headers=None, expected=(200,)):
        connection = HTTPConnection("127.0.0.1", self.ports[service], timeout=60)
        try:
            connection.request("GET" if body is None else "POST", path,
                               None if body is None else json.dumps(body),
                               {"Content-Type": "application/json", **(headers or {})})
            response = connection.getresponse()
            require(response.status in expected, f"{path.split('?')[0]} returned HTTP {response.status}")
            raw = response.read()
            return json.loads(raw) if raw else {}
        finally:
            connection.close()

    def sql(self, query):
        return self.run("exec", "-T", "postgres", "sh", "-ec",
                        'exec psql -XAt -v ON_ERROR_STOP=1 -U "$POSTGRES_USER" -d "$POSTGRES_DB"',
                        stdin=query).strip()

    def kafka(self, tool, *args, stdin=None):
        return self.run("exec", "-T", "kafka", "/opt/kafka/bin/kafka-" + tool + ".sh",
                        "--bootstrap-server", "kafka:29092", *args, stdin=stdin)


def account():
    return {"email": f"f6-{uuid4()}@example.com", "password": "Test1!" + secrets.token_hex(16),
            "fullName": "Store Outage Smoke"}


def redis(stack):
    user = account()
    stack.http("/api/v1/auth/register", body=user, expected=(201,))
    login = {key: user[key] for key in ("email", "password")}
    session = stack.http("/api/v1/auth/login", body=login)
    refresh = {"refreshToken": session["refreshToken"]}
    event = UUID(stack.sql("SELECT e.id FROM events e JOIN ticket_types t ON t.event_id=e.id "
                           "WHERE e.status='PUBLISHED' ORDER BY e.created_at DESC LIMIT 1"))
    path = f"/api/v1/events/{event}"
    catalog = stack.http(path)["ticketTypes"]
    require(catalog, "Expected a published event with a ticket catalog")
    with stack.outage("redis"):
        require(stack.http(path)["ticketTypes"] == catalog, "Catalog changed with Redis offline")
        for action, body in (("login", login), ("refresh", refresh), ("logout", refresh)):
            reply = stack.http("/api/v1/auth/" + action, body=body, expected=(503,))
            require(not ({"accessToken", "refreshToken"} & reply.keys()), "Session issued during outage")
    def fresh_session():
        # Redis can pass PING before Lettuce reconnects. Only 503 is transient here.
        recovered = stack.http("/api/v1/auth/login", body=login, expected=(200, 503))
        if "refreshToken" not in recovered:
            return False
        stack.http("/api/v1/auth/refresh", body={"refreshToken": recovered["refreshToken"]})
        return True

    eventually(fresh_session, "Session service did not recover after Redis restart", timeout=30)
    print("Redis: catalog preserved, login/refresh/logout rejected, fresh session recovered.", flush=True)


def postgres(stack):
    user = account()
    with stack.outage("postgres"):
        stack.http("/api/v1/auth/register", body=user, expected=(500, 503))
        stack.http("/actuator/health/liveness")
    count = "SELECT count(*) FROM users WHERE email='" + user["email"] + "'"
    require(stack.sql(count) == "0", "Failed registration left a user row")
    stack.http("/api/v1/auth/register", body=user, expected=(201,))
    require(stack.sql(count) == "1", "Recovered registration did not create exactly one row")
    print("PostgreSQL: failed registration persisted zero rows; retry created exactly one.", flush=True)


def mongo(stack):
    topic = "ticketing.orders"
    buyer = str(uuid4())

    def offsets(name):
        result = stack.kafka("get-offsets", "--topic", name)
        return {int(part): int(end) for _, part, end in (s.split(":") for s in result.splitlines())}

    def publish():
        order = str(uuid4())
        fact = {"eventId": str(uuid4()), "eventType": "OrderConfirmed", "version": 1,
                "occurredAt": datetime.now(timezone.utc).isoformat(),
                "data": {"orderId": order, "recipientUserId": buyer, "recipientEmail": "f6@example.com",
                         "correlationId": "f6-" + str(uuid4())}}
        stack.kafka("console-producer", "--sync", "--topic", topic, "--reader-property", "parse.key=true",
                    stdin=order + "\t" + json.dumps(fact) + "\n")
        return fact

    def errors():
        q = urlencode({"query": 'sum(ticketing_notification_delivery_errors_total) or vector(0)'})
        return float(stack.http("/api/v1/query?" + q, service="prometheus")["data"]["result"][0]["value"][1])

    def stored():
        return stack.http("/notifications?userId=" + buyer, service="notification-service",
                          headers={"X-Api-Key": os.environ["NOTIFICATION_API_KEY"]})["content"]

    dlt = topic + ".DLT"
    before, dlt_before, failures = offsets(topic), offsets(dlt), errors()
    with stack.outage("mongodb"):
        failed = publish()
        after = offsets(topic)
        changed = [p for p in before if after[p] != before[p]]
        require(len(changed) == 1 and after[changed[0]] == before[changed[0]] + 1,
                "Expected one source record on an otherwise idle orders topic")
        part = changed[0]
        eventually(lambda: errors() >= failures + 3, "Three failed deliveries were not observed")
        record = stack.kafka("console-consumer", "--topic", dlt, "--partition", str(part),
                             "--offset", str(dlt_before[part]), "--max-messages", "1",
                             "--timeout-ms", "20000", "--formatter-property", "print.key=true")
        key, value = record.rstrip().split("\t", 1)
        require(key == failed["data"]["orderId"] and json.loads(value) == failed,
                "DLT partition, key or payload did not match the source")

        def committed():
            result = stack.kafka("consumer-groups", "--group", "ticketing-notifications", "--describe")
            return any(len(c) >= 4 and c[:3] == ["ticketing-notifications", topic, str(part)]
                       and c[3] == str(after[part]) for c in map(str.split, result.splitlines()))

        eventually(committed, "Consumer did not commit the recovered source offset")
        expected_dlt = dict(dlt_before)
        expected_dlt[part] += 1
        require(offsets(dlt) == expected_dlt, "Expected exactly one new dead-letter record")
        require(errors() == failures + 3, "Unexpected delivery error count")
    require(not stored(), "Dead-lettered event was stored as a sent notification")
    good = publish()
    eventually(lambda: [(r["eventId"], r["status"]) for r in stored()] == [(good["eventId"], "SENT")],
               "Fresh notification was not stored after Mongo recovery")
    print(f"MongoDB: three failed deliveries, matching DLT record on partition {part}, "
          f"committed offset {after[part]}, fresh event delivered.", flush=True)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("project")
    stack = Stack(parser.parse_args().project)
    redis(stack)
    postgres(stack)
    mongo(stack)
