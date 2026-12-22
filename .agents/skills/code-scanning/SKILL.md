---
name: code-scanning
description: >
  Check GitHub's security scans of M⁻ (Semgrep, Trivy) after every push that
  touches code, and fix what they find right away. Also read it when GitHub
  shows code scanning alerts.
---

# Code scanning

GitHub runs Semgrep and Trivy (`.github/workflows/security.yml`) on every push to `development` that touches code, every Monday, for every release tag, and when started by hand. It takes about a minute.

- **Semgrep** finds risky code patterns and passwords in the code.
- **Trivy** finds libraries with known security holes. Update the library.

## After the push

1. Check the Security Scan run of the pushed commit. A job is red when there is something to fix, and its last step lists the findings.
2. **Fix every finding right away**, in the same work, also one that was there before. Don't only report it. A fix in the code gets a test. The push still needs Denis's ok (`.agents/skills/branches`).
3. If a finding can't be fixed, tell Denis which one and why. Don't hide it.
4. A job that failed in another step (a download, a service) is no finding: run it again.

A cloud session can't read or dismiss the alerts on GitHub. The logs of the run have the same findings.

There is no CodeQL and no MobSF: Denis removed both on 2026-12-22. Don't bring them back without asking.
