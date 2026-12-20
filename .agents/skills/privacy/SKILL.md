---
name: privacy
description: >
  No personal information ever goes into this repository or onto GitHub:
  skills, AGENTS.md, code, commits, issues, comments, docs, test plans,
  release notes, images. Read before every commit, issue or comment, and
  every change to a skill.
---

# Privacy

The repository and everything on its GitHub page are public. Personal information of the user, the maintainer or anyone else never goes there. A messaging app sees a lot of it, so this matters more here than elsewhere.

## What counts as personal

- Names (first names and surnames), email addresses, postal addresses, phone numbers.
- Real message texts, contact names, conversation lists, OTP codes, sender IDs from a real phone, screenshots of a real inbox.
- Device names, account names, local paths with a user name (`/home/<name>`, `/Users/<name>`, `C:\Users\<name>`).
- Dates of personal decisions tied to a person ("X decided on ...").
- Passwords, tokens, keys, keystores and their passwords.

## What to write instead

- People: "the user", "the maintainer", "the repo owner"; for GitHub checks use `author_association` (OWNER), not a login.
- Repo in commands: `repos/{owner}/{repo}`.
- Demo data, as in `app/src/debug/.../previews/SampleData.kt`: numbers from the reserved `+1 555 01xx` range, names like "Priya Raman" or "Promo Deals", sender IDs like "HDFCBK".
- Paths relative to the repo root.

## Check before every commit, issue or comment

1. Read the diff or the text once for the items above.
2. Grep the diff for names, `@`, home paths and phone numbers you know from the conversation.
3. Images: no real names, numbers or message texts; pixelate any that slip in.
4. Something found: remove it before committing. Already pushed: tell the user; never rewrite history without the user's ok.

This applies to skills too: a new rule from the user goes into a skill without the user's name and without who decided it.
