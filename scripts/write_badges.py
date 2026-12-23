#!/usr/bin/env python3
"""Write the shields.io endpoint JSON for the tests and coverage badges.

Usage: write_badges.py <junit-results-dir> <jacoco-report.xml> <badges-dir>

Runs in CI after the unit tests, also when they fail: a failing run still
writes a red "passed/total" badge, a missing coverage report writes "N/A".
"""

import json
import sys
import xml.etree.ElementTree as ET
from pathlib import Path

GREY = "lightgrey"
COVERAGE_COLORS = ((90, "brightgreen"), (80, "green"), (60, "yellow"))


def badge(label: str, message: str, color: str) -> dict:
    return {"schemaVersion": 1, "label": label, "message": message, "color": color}


def tests_badge(results_dir: Path) -> dict:
    tests = failed = 0
    for path in results_dir.glob("TEST-*.xml"):
        suite = ET.parse(path).getroot()
        tests += int(suite.attrib.get("tests", 0))
        failed += int(suite.attrib.get("failures", 0)) + int(
            suite.attrib.get("errors", 0)
        )
    if tests == 0:
        return badge(label="tests", message="no results", color=GREY)
    if failed:
        return badge(
            label="tests", message=f"{tests - failed}/{tests} passed", color="red"
        )
    return badge(label="tests", message=f"{tests} passed", color="brightgreen")


def coverage_badge(report: Path) -> dict:
    if not report.exists():
        return badge(label="coverage", message="N/A", color=GREY)
    # The report-level LINE counter is a direct child of <report>, not a per-package one
    line = ET.parse(report).getroot().find("counter[@type='LINE']")
    covered, missed = int(line.attrib["covered"]), int(line.attrib["missed"])
    pct = round(100 * covered / (covered + missed), 1) if covered + missed else 0.0
    color = next((c for limit, c in COVERAGE_COLORS if pct >= limit), "red")
    return badge(label="coverage", message=f"{pct}%", color=color)


def main(argv: list[str]) -> None:
    results_dir, report, out = Path(argv[1]), Path(argv[2]), Path(argv[3])
    for name, data in (
        ("test", tests_badge(results_dir)),
        ("coverage", coverage_badge(report)),
    ):
        (out / f"{name}-badge.json").write_text(json.dumps(data) + "\n")
        print(name, data["message"])


if __name__ == "__main__":
    main(sys.argv)
