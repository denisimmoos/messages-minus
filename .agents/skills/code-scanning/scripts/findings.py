#!/usr/bin/env python3
"""Prints the findings of a scan that are not in accepted.tsv.

    findings.py <results.sarif> [--write <file>]

Exits with 1 when something is left. With --write it saves the results without
the accepted findings instead, for the upload to GitHub, and exits with 0.
"""

import json
import sys
from pathlib import Path

ACCEPTED = Path(__file__).resolve().parent.parent / "accepted.tsv"


def accepted_entries():
    lines = ACCEPTED.read_text(encoding="utf-8").splitlines()
    return [line.split("\t") for line in lines if line.strip() and not line.startswith("#")]


def place(result):
    if not result.get("locations"):
        return "(no file)", 1
    location = result["locations"][0]["physicalLocation"]
    return location["artifactLocation"]["uri"], location.get("region", {}).get("startLine", 1)


def main():
    source = Path(sys.argv[1])
    sarif = json.loads(source.read_text(encoding="utf-8"))
    unused = accepted_entries()
    open_findings = []
    for run in sarif["runs"]:
        kept = []
        for result in run["results"]:
            path, line = place(result)
            text = result["message"]["text"]
            match = next(
                (e for e in unused if e[0] == result["ruleId"] and path.endswith("/" + e[1]) and e[2] in text),
                None,
            )
            if match:
                unused.remove(match)
                continue
            kept.append(result)
            open_findings.append(f"{path}:{line}: {result['ruleId']}: {text.splitlines()[0]}")
        run["results"] = kept

    codeql = any(run["tool"]["driver"]["name"] == "CodeQL" for run in sarif["runs"])
    for entry in unused if codeql else []:
        print(f"No longer found, remove it from accepted.tsv: {entry[0]} {entry[1]}")
    print("\n".join(sorted(open_findings)))
    print(f"{len(open_findings)} findings to fix")

    if len(sys.argv) > 3 and sys.argv[2] == "--write":
        Path(sys.argv[3]).write_text(json.dumps(sarif), encoding="utf-8")
        return 0
    return 1 if open_findings else 0


if __name__ == "__main__":
    sys.exit(main())
