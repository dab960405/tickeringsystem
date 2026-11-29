import json
from pathlib import Path
import subprocess
import unittest


ROOT = Path(__file__).resolve().parents[1]


class ComposeNetworkTest(unittest.TestCase):
    def test_infrastructure_uses_a_project_scoped_network(self):
        for project in ("ticketing-f6-one", "ticketing-f6-two"):
            with self.subTest(project=project):
                output = subprocess.check_output(
                    ["docker", "compose", "-f", str(ROOT / "docker-compose.yml"),
                     "--env-file", str(ROOT / ".env.example"), "-p", project,
                     "--profile", "infra", "config", "--format", "json"],
                    text=True,
                )
                config = json.loads(output)
                self.assertEqual(config["networks"]["ticketing-net"]["name"],
                                 f"{project}_ticketing-net")
                for service in ("postgres", "redis", "kafka", "mongodb"):
                    self.assertIn("ticketing-net", config["services"][service]["networks"])
