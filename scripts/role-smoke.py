#!/usr/bin/env python3
"""Exercise the buyer, organizer and administrator flows on the local demo."""

import importlib.util
import json
import os
from pathlib import Path
import secrets
import sys
from datetime import datetime, timedelta, timezone
from urllib.error import URLError
from urllib.parse import urlencode, urlsplit
from uuid import uuid4


spec = importlib.util.spec_from_file_location("local_smoke", Path(__file__).with_name("local-smoke.py"))
smoke = importlib.util.module_from_spec(spec)
spec.loader.exec_module(smoke)


def local_origin(value):
    url = urlsplit(value)
    smoke.check(
        url.scheme == "http" and url.hostname in {"localhost", "127.0.0.1", "::1"}
        and url.username is None and url.password is None and url.path in {"", "/"}
        and not url.query and not url.fragment,
        "Use a plain loopback HTTP origin for the local role smoke test.",
    )
    return value.rstrip("/")


def run(api, frontend, frontend_origin, results):
    run_id = uuid4().hex
    now = datetime.now(timezone.utc)
    event_title = "Música local " + run_id
    account = {"email": f"role-smoke-{run_id}@example.com", "password": "Smoke1!" + secrets.token_hex(16)}

    def role_token(role):
        return api.login(
            os.environ.get(f"SMOKE_{role.upper()}_EMAIL", f"{role}@ticketing.dev"),
            os.environ.get(f"SMOKE_{role.upper()}_PASSWORD", "Password123"),
        )["accessToken"]

    def record(case, observed):
        results.append({"id": case, "status": "PASS", "observed": observed})

    api.request("POST", "/api/v1/auth/register", 400, account)
    registration = {**account, "fullName": "Synthetic Buyer"}
    buyer = api.request("POST", "/api/v1/auth/register", 201, registration)
    smoke.check(buyer["role"] == "USER", "The registered account must be a buyer")
    api.request("POST", "/api/v1/auth/register", 409, registration)
    api.request("POST", "/api/v1/auth/login", 401, {**account, "password": "WrongDemoPassword"})
    session = api.login(**account)
    token = session["accessToken"]
    organizer, admin = role_token("organizer"), role_token("admin")
    record("BUY-01", "Required field 400, signup 201, duplicate 409, invalid login 401, demo roles signed in")

    venue_body = {"name": "Role smoke " + run_id, "city": "Lima", "address": "Local test venue", "capacity": 50}
    api.request("POST", "/api/v1/auth/register", 400, b"{")
    api.request("GET", "/api/v1/events/not-a-uuid", 400)
    api.request("POST", "/api/v1/venues", 400, {**venue_body, "name": "a" * 151}, admin)
    api.request("POST", "/api/v1/venues", 400, {**venue_body, "capacity": None}, admin)
    disposable = api.request("POST", "/api/v1/venues", 201, venue_body, admin)
    disposable_path = "/api/v1/venues/" + disposable["id"]
    smoke.check(api.request("GET", disposable_path)["capacity"] == 50, "Venue was not readable")
    changed = api.request("PUT", disposable_path, body={**venue_body, "capacity": 51}, token=admin)
    smoke.check(changed["capacity"] == 51, "Venue capacity was not updated")
    api.request("DELETE", disposable_path, 204, token=admin)
    api.request("GET", disposable_path, 404)
    venue = api.request("POST", "/api/v1/venues", 201, venue_body, admin)

    event_body = {"venueId": venue["id"], "title": event_title, "category": "MUSIC",
                  "description": "Synthetic draft", "startsAt": (now + timedelta(days=2)).isoformat(),
                  "endsAt": (now + timedelta(days=2, hours=2)).isoformat()}
    api.request("POST", "/api/v1/events", 422,
                {**event_body, "endsAt": (now + timedelta(days=1)).isoformat()}, organizer)
    event = api.request("POST", "/api/v1/events", 201, event_body, organizer)
    event_path = "/api/v1/events/" + event["id"]
    api.request("GET", event_path, 404)
    edited = api.request("PUT", event_path, body={**event_body, "description": "Organizer edited"}, token=organizer)
    smoke.check(edited["description"] == "Organizer edited", "Organizer could not edit their draft")
    managed = api.request("PUT", event_path, body={**event_body, "description": "Administrator edited"}, token=admin)
    smoke.check(managed["description"] == "Administrator edited", "Administrator could not edit an organizer's draft")
    record("ADM-02", "Administrator edited organizer's draft")
    api.request("DELETE", "/api/v1/venues/" + venue["id"], 409, token=admin)
    smoke.check(api.request("GET", "/api/v1/venues/" + venue["id"])["id"] == venue["id"],
                "A venue referenced by an event was deleted")
    record("ADM-01", "Venue create, read, edit, delete and referenced venue conflict")

    type_body = {"name": "General", "price": 42.50, "totalQuantity": 8, "maxPerOrder": 2,
                 "saleStartsAt": (now - timedelta(minutes=5)).isoformat(),
                 "saleEndsAt": (now + timedelta(days=1)).isoformat()}
    ticket = api.request("POST", event_path + "/ticket-types", 201, type_body, organizer)
    ticket = api.request("PUT", "/api/v1/ticket-types/" + ticket["id"],
                         body={**type_body, "price": 45.50}, token=organizer)
    smoke.check(ticket["price"] == 45.50 and ticket["availableQuantity"] == 8 and ticket["maxPerOrder"] == 2,
                "The saved price, inventory or order limit was incorrect")
    record("ORG-01", "Draft created and edited, ticket type configured and updated")
    api.request("POST", event_path + "/publish", token=organizer)
    filter_query = {"q": event_title, "size": 1}
    page = api.request("GET", "/api/v1/events?" + urlencode(filter_query))
    later = api.request("GET", "/api/v1/events?" + urlencode({**filter_query, "page": 1}))
    smoke.check([item["id"] for item in page["content"]] == [event["id"]] and later["content"] == [],
                "Published search or pagination returned an unexpected page")
    record("BUY-03", "Published Unicode title is searchable, page 1 is empty at size 1")

    def reserve(quantity, expected=201):
        return api.request("POST", "/api/v1/reservations", expected,
                           {"ticketTypeId": ticket["id"], "quantity": quantity}, token)

    def order(reservation, key, expected=201):
        return api.request("POST", "/api/v1/orders", expected, {"reservationId": reservation["id"]},
                           token, {"Idempotency-Key": key})

    def gateway(order_id, action):
        return frontend.request("POST", "/demo/payment", body={"orderId": order_id, "action": action},
                                token=token, headers={"Origin": frontend_origin, "X-Demo-Action": "simulate"})

    for quantity, status in ((0, 400), (-1, 400), (1.5, 400), (None, 400), (2**31, 400), (3, 422)):
        reserve(quantity, status)
    record("DEF-02", "Invalid UUID, incomplete JSON, null, size, integer and date boundaries rejected")
    multiple = reserve(2)
    api.request("DELETE", "/api/v1/reservations/" + multiple["id"], 204, token=token)
    api.request("DELETE", "/api/v1/reservations/" + multiple["id"], 204, token=token)
    record("BUY-04", "One and multiple seats supported, repeated release and boundary quantities checked")

    reservation, key = reserve(1), str(uuid4())
    paid = order(reservation, key)
    smoke.check(order(reservation, key, 200)["id"] == paid["id"] and paid["totalAmount"] == 45.50,
                "Order retry or server price snapshot was incorrect")
    gateway(paid["id"], "capture")
    tickets = api.request("GET", "/api/v1/me/tickets", token=token)
    smoke.check(len(tickets) == 1 and tickets[0]["orderId"] == paid["id"], "Approved payment must issue one ticket")
    declined = order(reserve(1), str(uuid4()))
    gateway(declined["id"], "failure")
    smoke.check(api.request("GET", "/api/v1/orders/" + declined["id"], token=token)["status"] == "CANCELLED",
                "Declined payment did not cancel its order")
    pending = order(reserve(1), str(uuid4()))
    smoke.check(api.request("POST", "/api/v1/orders/" + pending["id"] + "/cancel", token=token)["status"] == "CANCELLED",
                "Buyer could not cancel a pending order")
    record("BUY-05", "Order created, retried with the same ID and pending order cancelled")

    refreshed = api.request("POST", "/api/v1/auth/refresh", body={"refreshToken": session["refreshToken"]})
    api.request("GET", "/api/v1/orders/" + paid["id"], token=refreshed["accessToken"])
    api.request("POST", "/api/v1/auth/logout", 204, {"refreshToken": refreshed["refreshToken"]})
    api.request("POST", "/api/v1/auth/refresh", 401, {"refreshToken": refreshed["refreshToken"]})
    token = api.login(**account)["accessToken"]
    history = api.request("GET", "/api/v1/orders", token=token)
    smoke.check(paid["id"] in {item["id"] for item in history["content"]} and
                len(api.request("GET", "/api/v1/me/tickets", token=token)) == 1,
                "Purchase history and ticket did not survive a new session")
    record("BUY-02", "Refresh, revocation, new login, persisted order and ticket")

    refund = api.request("POST", "/api/v1/orders/" + paid["id"] + "/cancel", token=token)
    smoke.check(refund["refundStatus"] == "REQUESTED", "Refund request was not recorded")
    gateway(paid["id"], "refund")
    refunded = api.request("GET", "/api/v1/orders/" + paid["id"], token=token)
    smoke.check(refunded["refundStatus"] == "CONFIRMED" and not api.request("GET", "/api/v1/me/tickets", token=token),
                "Refund did not invalidate the ticket")
    record("BUY-06", "Approved and declined payments, refund request and confirmation, ticket invalidated")

    pending = order(reserve(1), str(uuid4()))
    active = reserve(1)
    api.request("POST", event_path + "/cancel", token=organizer)
    api.request("GET", event_path, 404)
    cancelled = api.request("GET", "/api/v1/orders/" + pending["id"], token=token)
    smoke.check(cancelled["status"] == "CANCELLED", "Event cancellation did not resolve its pending order")
    api.request("DELETE", "/api/v1/reservations/" + active["id"], 409, token=token)
    record("ORG-02", "Published event purchased and cancelled, pending order and active hold resolved")


def main():
    results = []
    try:
        api_url = local_origin(os.environ.get("TICKETING_BASE_URL", "http://127.0.0.1:8080"))
        frontend_url = local_origin(os.environ.get("TICKETING_FRONTEND_URL", "http://127.0.0.1:5173"))
        api, frontend = smoke.Client(api_url), smoke.Client(frontend_url)
        run(api, frontend, frontend_url, results)
    except (smoke.SmokeFailure, URLError, TimeoutError, KeyError, ValueError) as error:
        problem = str(error) if isinstance(error, smoke.SmokeFailure) else type(error).__name__
        print(json.dumps({"result": "FAIL", "passed": results, "error": problem}, indent=2))
        return 1
    print(json.dumps({"result": "PASS", "httpChecks": api.count + frontend.count, "cases": results}, indent=2))
    return 0


if __name__ == "__main__":
    sys.exit(main())
