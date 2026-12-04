import json
from pathlib import Path
import subprocess
import unittest


ROOT = Path(__file__).resolve().parents[1]


def services(profile):
    result = subprocess.check_output(
        ["docker", "compose", "--env-file", ".env.example", "--profile", profile,
         "config", "--format", "json"], cwd=ROOT, text=True,
    )
    return json.loads(result)["services"]


class ComposeBackendTest(unittest.TestCase):
    def test_infra_profile_remains_infrastructure_only(self):
        self.assertEqual(set(services("infra")), {"postgres", "redis", "kafka", "mongodb"})

    def test_collector_receives_only_scrape_credentials(self):
        service = services("full")["prometheus"]
        self.assertEqual(set(service["environment"]), {"API_METRICS_KEY", "NOTIFICATION_METRICS_KEY"})
        self.assertEqual(service["ports"][0]["host_ip"], "127.0.0.1")

    def test_grafana_is_local_and_receives_no_application_credentials(self):
        service = services("full")["grafana"]
        self.assertEqual(service["ports"][0]["host_ip"], "127.0.0.1")
        self.assertEqual(service["ports"][0]["target"], 3000)
        self.assertEqual(set(service["environment"]), {"GF_SECURITY_ADMIN_PASSWORD"})

    def test_kafka_logs_use_the_named_volume(self):
        kafka = services("infra")["kafka"]
        data, = [mount for mount in kafka["volumes"] if mount["source"] == "kafka-data"]
        self.assertEqual(kafka["environment"].get("KAFKA_LOG_DIRS"), data["target"])

    def test_container_ports_and_dependency_addresses(self):
        full = services("full")
        for name, port in (("ticketing-api", 8080), ("notification-service", 8081)):
            service = full[name]
            self.assertEqual(service["ports"][0]["target"], port)
            self.assertEqual(service["ports"][0]["host_ip"], "127.0.0.1")
            self.assertEqual(service["environment"]["KAFKA_BOOTSTRAP_SERVERS"], "kafka:29092")
            self.assertEqual(service["environment"]["TICKETING_MESSAGING_ENABLED"], "true")
        api = full["ticketing-api"]["environment"]
        notifications = full["notification-service"]["environment"]
        self.assertEqual(api["POSTGRES_HOST"], "postgres")
        self.assertEqual(api["REDIS_HOST"], "redis")
        self.assertNotIn("NOTIFICATION_API_KEY", api)
        self.assertNotIn("JWT_SECRET", notifications)
