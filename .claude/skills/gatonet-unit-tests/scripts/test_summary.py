#!/usr/bin/env python3
"""Summarizes Gradle test results per suite: total, failures and the useful part of the error.

Usage (from the project root): python3 test_summary.py [unit|ui|all]   (default: all)
  unit → core/build/test-results/test                  (./gradlew :core:test)
         app/build/test-results/testDebugUnitTest      (./gradlew :app:testDebugUnitTest)
  ui   → app/build/outputs/androidTest-results          (./gradlew :app:connectedDebugAndroidTest)
Parses the XML properly (an instrumented file holds several <testsuite>; file names contain
spaces and parentheses). Exits with code 1 if there are failures or no results.
"""
import sys
import xml.etree.ElementTree as ET
from pathlib import Path

DIRS = {
    "unit": [Path("core/build/test-results/test"), Path("app/build/test-results/testDebugUnitTest")],
    "ui": [Path("app/build/outputs/androidTest-results")],
}
NOISE = ("at androidx.", "at org.junit.", "at java.", "at android.", "at kotlin.", "at kotlinx.", "at jdk.")


def suites(root):
    return [root] if root.tag == "testsuite" else list(root.iter("testsuite"))


def main(kind):
    kinds = ["unit", "ui"] if kind == "all" else [kind]
    total = failed = files = 0
    for d in (d for k in kinds for d in DIRS[k]):
        k = "unit" if d in DIRS["unit"] else "ui"
        xmls = sorted(d.rglob("TEST-*.xml")) if d.is_dir() else []
        print(f"== {k}: {d}" + ("" if xmls else "  (no results)"))
        for f in xmls:
            files += 1
            for s in suites(ET.parse(f).getroot()):
                n = int(s.get("tests", 0))
                bad = [c for c in s.iter("testcase") if c.find("failure") is not None or c.find("error") is not None]
                total += n
                failed += len(bad)
                print(f"  {s.get('name', '?').rsplit('.', 1)[-1]:<32} {n:>3} tests  {len(bad)} failures")
                for c in bad:
                    node = c.find("failure") if c.find("failure") is not None else c.find("error")
                    lines = [l for l in (node.text or node.get("message", "")).splitlines()
                             if l.strip() and not l.strip().startswith(NOISE)]
                    print(f"    ✗ {c.get('name')}")
                    for l in lines[:8]:
                        print(f"        {l.strip()}")
    print(f"TOTAL: {total} tests, {failed} failures")
    return 0 if files and failed == 0 else 1


if __name__ == "__main__":
    arg = sys.argv[1] if len(sys.argv) > 1 else "all"
    if arg not in ("unit", "ui", "all"):
        sys.exit(__doc__)
    sys.exit(main(arg))
