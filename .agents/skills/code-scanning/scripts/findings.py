#!/usr/bin/env python3
"""Prints the findings of a scan and exits with 1 when there are any.

    findings.py <results.sarif>
"""

import json
import sys
from pathlib import Path


def place(result):
    if not result.get("locations"):
        return "(no file)"
    location = result["locations"][0]["physicalLocation"]
    return f"{location['artifactLocation']['uri']}:{location.get('region', {}).get('startLine', 1)}"


def main():
    sarif = json.loads(Path(sys.argv[1]).read_text(encoding="utf-8"))
    findings = [
        f"{place(result)}: {result['ruleId']}: {result['message']['text'].splitlines()[0]}"
        for run in sarif["runs"]
        for result in run["results"]
    ]
    print("\n".join([*sorted(findings), f"{len(findings)} findings to fix"]))
    return 1 if findings else 0


if __name__ == "__main__":
    sys.exit(main())
