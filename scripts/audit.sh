#!/usr/bin/env bash
set -euo pipefail

echo "Running Chronicle lint, unit tests, and JaCoCo coverage..."
bash gradlew lintDebug testDebugUnitTest jacocoDebugUnitTestReport --stacktrace

python3 - <<'PY'
import glob, xml.etree.ElementTree as ET, os

tests = failures = errors = skipped = 0
for path in glob.glob("app/build/test-results/testDebugUnitTest/TEST-*.xml"):
    root = ET.parse(path).getroot()
    tests += int(root.attrib.get("tests", 0))
    failures += int(root.attrib.get("failures", 0))
    errors += int(root.attrib.get("errors", 0))
    skipped += int(root.attrib.get("skipped", 0))
passed = tests - failures - errors - skipped
print(f"TESTS: PASS={passed} FAIL={failures + errors} SKIPPED={skipped} TOTAL={tests}")

jacoco_xml = "app/build/reports/jacoco/jacocoDebugUnitTestReport/jacocoDebugUnitTestReport.xml"
if os.path.exists(jacoco_xml):
    root = ET.parse(jacoco_xml).getroot()
    for c in root.findall("counter"):
        if c.attrib["type"] == "LINE":
            missed, covered = int(c.attrib["missed"]), int(c.attrib["covered"])
            total = missed + covered
            pct = (100.0 * covered / total) if total else 0.0
            print(f"JACOCO LINE: {covered}/{total} ({pct:.1f}%)")
else:
    print("JACOCO LINE: report not found")

lint_xml = "app/build/reports/lint-results-debug.xml"
if os.path.exists(lint_xml):
    root = ET.parse(lint_xml).getroot()
    errs = sum(1 for i in root.findall("issue") if i.attrib.get("severity") in ("Error", "Fatal"))
    warns = sum(1 for i in root.findall("issue") if i.attrib.get("severity") == "Warning")
    print(f"LINT: ERRORS={errs} WARNINGS={warns}")
else:
    print("LINT: report not found")
PY
