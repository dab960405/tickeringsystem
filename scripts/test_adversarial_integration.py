"""Report integration selections that did not produce a JUnit result."""

import contextlib
import importlib.util
import io
import json
from pathlib import Path
import subprocess
import sys
import tempfile
import unittest
from unittest.mock import patch
import xml.etree.ElementTree as ET


spec = importlib.util.spec_from_file_location(
    "adversarial_integration", Path(__file__).with_name("adversarial-integration.py")
)
runner = importlib.util.module_from_spec(spec)
spec.loader.exec_module(runner)


class IntegrationRunnerTests(unittest.TestCase):
    def test_preserves_readable_evidence_when_a_junit_report_is_truncated(self):
        def maven_with_truncated_report(command, *, cwd, **_):
            reports = cwd / "ticketing-api/target/failsafe-reports"
            reports.mkdir(parents=True)
            (reports / "TEST-RedisOutageIT.xml").write_text("<testsuite>")
            suite = ET.Element("testsuite")
            ET.SubElement(suite, "testcase", classname="ReservationLifecycleConcurrencyIT",
                          name="existingTest", time="0.01")
            ET.ElementTree(suite).write(reports / "TEST-ReservationLifecycleConcurrencyIT.xml")
            return subprocess.CompletedProcess(command, 1)

        with tempfile.TemporaryDirectory() as directory:
            output = Path(directory)
            self.assertEqual(self.run_with_maven(output, maven_with_truncated_report), 2)
            report = json.loads((output / "integration.json").read_text())
            self.assertEqual(report["results"][0]["test"], "existingTest")
            self.assertEqual(report["unreadableReports"], ["TEST-RedisOutageIT.xml"])
            self.assertTrue((output / "TEST-RedisOutageIT.xml").is_file())
            self.assertIn("TEST-RedisOutageIT.xml", (output / "integration.md").read_text())

    def test_reports_when_maven_cannot_be_started(self):
        def missing_maven(*_, **__):
            raise FileNotFoundError("fake Maven executable")

        with tempfile.TemporaryDirectory() as directory:
            output = Path(directory)
            self.assertEqual(self.run_with_maven(output, missing_maven), 2)
            report = json.loads((output / "integration.json").read_text())
            self.assertEqual(report["results"], [])
            self.assertIn("FileNotFoundError", (output / "integration.log").read_text())

    def test_green_maven_with_a_missing_selected_method_is_inconclusive(self):
        missing = "OperationWorkerIT#should_notReevaluateEarlyRefundWhenRecoveringProjectionAfterCapture"

        def maven_with_partial_results(command, *, cwd, **_):
            selection = next(arg for arg in command if arg.startswith("-Dit.test="))
            reports = cwd / "ticketing-api/target/failsafe-reports"
            reports.mkdir(parents=True)
            for selector in selection.split("=", 1)[1].split(","):
                if selector == missing:
                    continue
                suite, _, method = selector.partition("#")
                xml = ET.Element("testsuite")
                ET.SubElement(
                    xml, "testcase", classname=f"com.portfolio.ticketing.{suite}",
                    name=method or "aTestInTheSelectedSuite", time="0.01",
                )
                ET.ElementTree(xml).write(reports / f"TEST-{suite}.xml")
            return subprocess.CompletedProcess(command, 0)

        with tempfile.TemporaryDirectory() as directory:
            output = Path(directory)
            self.assertEqual(self.run_with_maven(output, maven_with_partial_results), 2)
            report = json.loads((output / "integration.json").read_text())
            self.assertEqual(report["missingSelections"], [missing])
            self.assertIn(missing, (output / "integration.md").read_text())

    @staticmethod
    def run_with_maven(output, run):
        with (
            patch.object(sys, "argv", ["adversarial-integration.py", "--output", str(output)]),
            patch.dict(runner.os.environ, {"DOCKER_HOST": "unix:///var/run/docker.sock"}),
            patch.object(runner.subprocess, "run", side_effect=run),
            contextlib.redirect_stdout(io.StringIO()),
        ):
            return runner.main()
