---
name: docs-style
description: >
  How to write user help in Messages⁻ with progressive disclosure:
  README, docs pages and in-app texts. Read before writing or changing any
  user-facing explanation.
---

# Documentation style: progressive disclosure

Show what most people need first. Hide the rest one tap away.

## Three layers

| Layer | Where | Holds |
|---|---|---|
| 1 | README, visible | What the app is, install, one line per feature |
| 2 | README, `<details>` under a feature | Up to 5 controls: bold name, then what it does |
| 3 | `docs/<topic>.md` | Formats, examples, edge cases |

- Layer 1 must work alone.
- A `<details>` section has a `<summary>` that names what is inside, as a code pill: `<summary><code>Mark as spam and Spammers</code></summary>`.
- A topic gets its own page when layer 2 would need more than 5 points. Every such page starts with a link back to its README section.

## Controls: bold name, then the action

```markdown
**Mark as spam**\
In the long-press menu of a conversation. New messages from the number are deleted as they arrive, or kept silently in the Blocked folder.
```

- The control's name in bold on its own line, as the app shows it, ending with `\`.
- Then 2 or 3 short sentences: what it does, what the user notices, where it is when that is not obvious.

## Sentences

- One idea per sentence, at most about 15 words.
- Lists at most 5 items, never nested.
- Never just repeat a button label. Say what happens.

## In-app texts

- Short and in all 14 locales (`.agents/skills/translations`).
- Dialogs say what happens to the user's messages, plainly ("Never stored, no notification").

## Check before committing

1. Read only layer 1. Can a new user start?
2. Each `<details>` has at most 5 controls.
3. Links between README and `docs/` work both ways.

## README layout

The README follows denisimmoos/mighty-calendar-alarms: badges, one paragraph, the fork line, a `[!NOTE]` on why the fork exists and that it is vibe coded, 🚀 Quick start (3 steps), a Contents table, one `###` per feature with its `<details>`, then 🔒 Privacy and permissions, 🐞 Common issues, 📥 Install, 📜 License, 🏅 Credits and a closing badge row. The original app and its developer, an1ndra, are always credited and linked. Check every path and default against the code before writing it (`RetentionPolicy.DEFAULT_DAYS`, the settings screens in `SettingsSearch`).
