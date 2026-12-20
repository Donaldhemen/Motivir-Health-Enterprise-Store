#!/usr/bin/env python3
"""Fail if any required Testcontainers integration test class did not execute.

Reads Maven Surefire XML reports and exits 1 when a required class is
missing, ran zero tests, or reports skipped, failed, or errored tests.
This prevents a green CI build from silently skipping the database
integration tests (for example when Docker is unavailable or its API
version is incompatible with the Testcontainers client).
"""

import sys
import xml.etree.ElementTree as ET
from pathlib import Path

REQUIRED_CLASSES = [
    "com.motivir.store.auth.AuthIntegrationTest",
    "com.motivir.store.persistence.SchemaMigrationIntegrationTest",
    "com.motivir.store.persistence.DevSeedIntegrationTest",
]

DEFAULT_REPORTS_DIR = Path("backend/target/surefire-reports")


def count(root, attribute):
    return int(root.get(attribute, "0"))


def main():
    reports_dir = Path(sys.argv[1]) if len(sys.argv) > 1 else DEFAULT_REPORTS_DIR
    problems = []

    print(f"Checking Surefire reports in {reports_dir}")
    for class_name in REQUIRED_CLASSES:
        report = reports_dir / f"TEST-{class_name}.xml"
        if not report.is_file():
            print(f"  MISSING  {class_name} ({report} not found)")
            problems.append(f"{class_name}: report missing")
            continue

        try:
            root = ET.parse(report).getroot()
            tests = count(root, "tests")
            skipped = count(root, "skipped")
            failures = count(root, "failures")
            errors = count(root, "errors")
        except (ET.ParseError, ValueError) as exc:
            print(f"  UNREADABLE {class_name} ({exc})")
            problems.append(f"{class_name}: report unreadable ({exc})")
            continue

        print(f"  {class_name}: tests={tests} skipped={skipped} "
              f"failures={failures} errors={errors}")

        if tests == 0:
            problems.append(f"{class_name}: ran zero tests")
        if skipped > 0:
            problems.append(f"{class_name}: {skipped} test(s) skipped")
        if failures > 0:
            problems.append(f"{class_name}: {failures} failure(s)")
        if errors > 0:
            problems.append(f"{class_name}: {errors} error(s)")

    if problems:
        print("\nIntegration test verification FAILED:")
        for problem in problems:
            print(f"  - {problem}")
        return 1

    print("\nIntegration test verification passed: all required classes executed.")
    return 0


if __name__ == "__main__":
    sys.exit(main())
