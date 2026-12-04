"""Verify packaged Spring artifacts and published listener addresses of the running full profile."""
import hashlib
import json
import os
from pathlib import Path
import subprocess
from zipfile import ZipFile

SERVICES = ("postgres", "redis", "kafka", "mongodb", "ticketing-api", "notification-service",
            "prometheus", "grafana")
SECRET_KEYS = ("POSTGRES_PASSWORD", "REDIS_PASSWORD", "MONGO_ROOT_PASSWORD", "JWT_SECRET",
               "PAYMENT_WEBHOOK_SECRET", "NOTIFICATION_API_KEY", "API_METRICS_KEY",
               "NOTIFICATION_METRICS_KEY", "GRAFANA_ADMIN_PASSWORD")


def docker(*args):
    return subprocess.check_output(["docker", *args])


def verify():
    secrets = [os.environ[key].encode() for key in SECRET_KEYS]
    if not all(secrets):
        raise ValueError("Load all nine runtime credentials from the disposable environment")

    def exclude_credentials(data):
        if any(value in data for value in secrets):
            raise AssertionError("A configured runtime credential occurs in the application image")

    active = docker("compose", "ps", "--status", "running", "--services").decode().splitlines()
    if set(active) != set(SERVICES):
        raise AssertionError("Expected all eight full-profile services")
    for service in SERVICES:
        container = docker("compose", "ps", "-q", service).decode().strip()
        mappings = json.loads(docker("inspect", "--format", "{{json .NetworkSettings.Ports}}", container))
        bound = [item for bindings in mappings.values() if bindings for item in bindings]
        if not bound or any(item["HostIp"] != "127.0.0.1" for item in bound):
            raise AssertionError(f"{service}: expected loopback-only published ports")
        if service not in ("ticketing-api", "notification-service"):
            continue
        image = docker("inspect", "--format", "{{.Image}}", container).decode().strip()
        config = docker("image", "inspect", "--format", "{{json .Config}}", image)
        exclude_credentials(config)
        exclude_credentials(docker("image", "history", "--no-trunc", "--format", "{{.CreatedBy}}", image))
        if json.loads(config)["User"] != "10001:10001":
            raise AssertionError(f"{service}: unexpected image user")
        jar, = Path(service, "target").glob(f"{service}-*.jar")
        with jar.open("rb") as data:
            digest = hashlib.file_digest(data, "sha256").hexdigest()
        packaged = docker("compose", "exec", "-T", service, "sha256sum", f"/app/{service}.jar")
        if digest != packaged.decode().split()[0]:
            raise AssertionError(f"{service}: running JAR differs from Maven artifact")
        with ZipFile(jar) as archive:
            for name in archive.namelist():
                if Path(name).name in (".env", ".npmrc", "id_rsa"):
                    raise AssertionError(f"{service}: unexpected credential file in JAR")
                if name.startswith(("BOOT-INF/classes/", "META-INF/")):
                    exclude_credentials(archive.read(name))
    print("PASS: eight loopback-only services; two non-root images match Maven and exclude runtime credentials from inspected content.")


if __name__ == "__main__":
    verify()
