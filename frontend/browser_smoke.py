"""Verify the production SPA on loopback, optionally buying a ticket in a disposable full stack."""

import argparse
from contextlib import contextmanager
from http.client import HTTPConnection
from http.server import ThreadingHTTPServer
import json
import os
from pathlib import Path
import re
import shutil
import subprocess
import tempfile
import threading
from urllib.parse import urlsplit

from dev_server import Handler, WEB_ROOT


class TracedHandler(Handler):
    def send_body(self, status, body, content_type="application/json"):
        self.server.responses.append((urlsplit(self.path).path, status, content_type))
        super().send_body(status, body, content_type)


@contextmanager
def local_gateway():
    server = ThreadingHTTPServer(("127.0.0.1", 0), TracedHandler)
    server.responses = []
    thread = threading.Thread(target=server.serve_forever, daemon=True)
    thread.start()
    try:
        yield server
    finally:
        server.shutdown()
        server.server_close()
        thread.join(timeout=5)


def chrome_binary():
    for binary in ("google-chrome", "google-chrome-stable", "chromium"):
        result = shutil.which(binary)
        if result:
            return result
    raise AssertionError("A real Chromium/Chrome executable is required for the browser gate")


def render(chrome, url):
    with tempfile.TemporaryDirectory(prefix="ticketing-browser-") as profile:
        result = subprocess.run(
            [
                chrome,
                "--headless=new",
                "--no-sandbox",
                "--disable-gpu",
                "--disable-dev-shm-usage",
                "--disable-background-networking",
                "--disable-extensions",
                "--no-proxy-server",
                "--no-first-run",
                "--virtual-time-budget=5000",
                "--user-data-dir=" + profile,
                "--dump-dom",
                url,
            ],
            stdout=subprocess.PIPE,
            stderr=subprocess.PIPE,
            text=True,
            timeout=40,
            check=False,
        )
    if result.returncode:
        raise AssertionError(
            "Chrome failed to render a local deep link (exit "
            + str(result.returncode)
            + "): "
            + result.stderr[-800:]
        )
    return result.stdout


def verify_rendered_page(html, path):
    if not re.search(r"<header(?:\s|>)", html):
        raise AssertionError(path + ": Angular did not bootstrap (header missing)")
    if not re.search(r"<main(?:\s|>)", html):
        raise AssertionError(path + ": Angular did not bootstrap (main missing)")
    if not re.search(r"<app-root[^>]*>\s*<", html):
        raise AssertionError(path + ": application root was not rendered")


def verify_live_purchase(server, baseline, chrome):
    if not os.environ.get("COMPOSE_PROJECT_NAME", "").startswith("ticketing-f6-test-"):
        raise ValueError("The purchase check requires a disposable ticketing-f6-test- project")
    port = int(os.environ.get("TICKETING_API_PORT", 8080))
    published = subprocess.check_output(
        ["docker", "compose", "port", "ticketing-api", "8080"], text=True).strip()
    if published != f"127.0.0.1:{port}":
        raise ValueError("Gateway port must match the disposable project API")
    api = HTTPConnection("127.0.0.1", port, timeout=10)
    allowed = os.environ.get("CORS_ALLOWED_ORIGINS", "http://localhost:5173").split(",")[0].strip()
    try:
        for origin in (allowed, "https://unlisted.invalid"):
            api.request("OPTIONS", "/api/v1/events", headers={
                "Origin": origin, "Access-Control-Request-Method": "GET"})
            response = api.getresponse()
            grant = response.getheader("Access-Control-Allow-Origin")
            response.read()
            if origin == allowed and (response.status != 200 or grant != allowed):
                raise AssertionError("Configured origin failed the API preflight")
            if origin != allowed and (response.status != 403 or grant is not None):
                raise AssertionError("Unlisted origin passed the API preflight")
    finally:
        api.close()
    subprocess.run(["node", str(Path(__file__).with_name("purchase_smoke.mjs")),
                    f"http://127.0.0.1:{server.server_port}", str(baseline), chrome],
                   env={key: os.environ[key] for key in ("PATH", "HOME", "TMPDIR") if key in os.environ},
                   check=True, timeout=150)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--purchase-baseline", type=Path, help="JSON from the disposable stack purchase smoke")
    args = parser.parse_args()
    if not (Path(WEB_ROOT) / "index.html").is_file():
        raise AssertionError("Build Angular before running the real-browser smoke gate")
    chrome = chrome_binary()
    routes = [
        "/events/00000000-0000-0000-0000-000000000001",
        "/events/00000000-0000-0000-0000-000000000001",  # fresh reload
        "/eventos/00000000-0000-0000-0000-000000000001",  # legacy bookmark
    ]

    with local_gateway() as server:
        if args.purchase_baseline:
            verify_live_purchase(server, args.purchase_baseline, chrome)
            return
        for path in routes:
            start = len(server.responses)
            html = render(chrome, f"http://127.0.0.1:{server.server_port}{path}")
            verify_rendered_page(html, path)

            requests = server.responses[start:]
            assets = [
                (requested, status)
                for requested, status, _ in requests
                if requested.endswith((".js", ".css"))
            ]
            if not assets or any(status != 200 for _, status in assets):
                raise AssertionError(path + ": JS/CSS assets missing or not HTTP 200: " + str(assets))
            if any(requested.startswith(("/events/", "/eventos/")) for requested, _ in assets):
                raise AssertionError(path + ": bundled assets resolved relative to the nested route")

    print(json.dumps({"result": "PASS", "browser": Path(chrome).name,
                      "direct_or_reload_routes": routes, "all_assets_http_200": True}))


if __name__ == "__main__":
    main()
