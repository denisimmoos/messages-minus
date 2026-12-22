# Code scanning alerts, 2026-12-22

- **Why**: GitHub's CodeQL scan showed 24 open alerts, none of them rated as a security problem.
- **Reviewed**: each alert, and the whole app again with the same CodeQL rules.
- **Outcome**: 17 of the 24 fixed, 7 can't be fixed and are accepted. Two more of the same kind in newer code are fixed too.

## What was found

| Finding | Alerts | Outcome |
| --- | --- | --- |
| Bit operations next to a comparison, or a multiplication next to a sum, without parentheses | 8 | Fixed. They were hard to read, but the result was right. |
| Variables that nobody reads | 7 | Fixed: removed. One was already gone, another looked up the contact a second time for each notification. |
| Saving a picture for faster display ignored a failed file move | 2 | Fixed: the failure is reported. One of the two was already gone. |
| Calls that Android has replaced | 5 | Accepted: the replacements need a newer Android than 10, or a permission the app does not ask for. |
| A field in the widgets that hides another | 2 | Accepted: the Compose compiler adds it, it is not in our code. |

## Also found

- CodeQL could not read any Kotlin file since the app moved to Kotlin 2.5.0. It would have found nothing and closed all alerts. The scan now uses an older Kotlin for its own copy, and fails when a file could not be read.

## So it doesn't come back

- The same scan runs on the whole app before every push that touches code, and findings are fixed right away (`.agents/skills/code-scanning`).
- GitHub runs CodeQL, Semgrep and Trivy after every such push, and the run is red when there is something to fix.
- The accepted findings and their reasons are in `.agents/skills/code-scanning/accepted.tsv`.
