#!/usr/bin/env python3
"""Prints totals, failures and skips from JUnit XML files under the given folders."""
import glob
import sys
import xml.etree.ElementTree as ET

total = failed = skipped = 0
lines = []
for root in sys.argv[1:]:
    for path in sorted(glob.glob(root + "/**/TEST-*.xml", recursive=True)):
        for case in ET.parse(path).getroot().iter("testcase"):
            name = f"{case.get('classname', '').split('.')[-1]}.{case.get('name')}"
            total += 1
            bad = case.find("failure") if case.find("failure") is not None else case.find("error")
            if bad is not None:
                failed += 1
                text = (bad.get("message") or bad.text or "").strip().splitlines()
                lines.append(f"  FAIL {name}: {' '.join(text[:3])[:400]}")
            elif case.find("skipped") is not None:
                skipped += 1
                lines.append(f"  SKIP {name}")
            else:
                lines.append(f"  PASS {name}")
print(f"TEST SUMMARY total {total}, passed {total - failed - skipped}, failed {failed}, skipped {skipped}")
print("\n".join(lines))
