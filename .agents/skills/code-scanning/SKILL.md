---
name: code-scanning
description: >
  Run GitHub's CodeQL scan on the whole M⁻ app before every push that touches
  code, check all scans on GitHub after it, and fix what they find right away:
  the command, how to fix each kind of finding, and the few that are accepted. Also read it when GitHub shows code
  scanning alerts or when Kotlin or CodeQL is updated.
---

# Code scanning

## Before every push that touches code

```bash
.agents/skills/code-scanning/scripts/scan.sh
```

- It scans the whole app, uncommitted changes included, with the same rules as GitHub. It needs the Android SDK and takes about 3 minutes, plus the CodeQL download the first time.
- Skip it only when the push changes nothing under `app/src/main`, `mms/src/main`, the Gradle files or this skill (docs, release notes, unit tests).
- **Fix every finding right away**, in the same work, also one that was there before. Don't only report it. Then scan again: push only at `0 findings to fix`.
- The push itself still needs Denis's ok (`.agents/skills/branches`).
- If the scan can't run (no download, no SDK), say so before the push. Don't push as if it had passed.

## Fixing

| Rule | What to do |
|---|---|
| `whitespace-contradicts-precedence` | Put parentheses around the bit operation: `(flags and MASK) != 0`. `CodeScanningTest` checks this too. |
| `local-variable-is-never-read` | Delete the variable. First check that the call has no effect that is needed. For a `data object`, use a plain `object`. |
| `ignored-error-status-of-call` | Use a call that throws: `Files.move` instead of `File.renameTo`. Add a test that makes it fail. |
| `deprecated-call` | Use the replacement. If it needs a newer Android than the min SDK, see below. |
| Anything else | Read the rule's help on GitHub and fix the cause. A security finding always gets a test. |

A finding can be a real bug behind a dull title. Ask what happens to a message when the flagged call fails.

## Accepted findings

`accepted.tsv` lists the findings that can't be fixed, each with its reason. The scan here and the one on GitHub both leave them out, so GitHub closes those alerts too.

- One line covers one finding. A second one of the same kind still shows up.
- Add a line only when no fix exists, never to save time, and tell Denis which one and why.
- The scan names lines that no longer match. Remove them.

## The Kotlin trap

CodeQL can't read a Kotlin version that is newer than it knows. It then finds nothing, stays green, and GitHub closes every alert. This happened with Kotlin 2.5.0.

- `prepare-kotlin.sh` scans with the newest Kotlin that CodeQL reads. It changes only the copy that is scanned, never the app.
- `check-extraction.sh` fails the scan when a Kotlin file could not be read. Never remove it.
- When the scan stops building because the code needs the newer Kotlin, wait for CodeQL to support it or write that line in the older way.

## After the push

GitHub runs CodeQL, Semgrep and Trivy (`.github/workflows/security.yml`) on every push to `development` that touches code, every Monday, for every release tag, and when started by hand. It takes about 5 minutes.

1. Check the Security Scan run of the pushed commit. A job is red when there is something to fix, and its last step lists the findings.
2. Fix them right away, like the ones found before the push, and push the fix after Denis's ok.
3. A job that failed in another step (a download, a service) is no finding: run it again.

- Semgrep finds risky code patterns and passwords in the code. Trivy finds libraries with known security holes: update the library.
- `accepted.tsv` works for all three.
- A cloud session can't read or dismiss the alerts on GitHub. The logs of the run have the same findings.
