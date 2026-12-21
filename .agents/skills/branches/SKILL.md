---
name: branches
description: >
  Which branch work goes to in M⁻ (development, Develop, main),
  how it reaches main without force, and which branches must never be
  deleted. Read it before any merge, push, release or branch deletion.
---

# Branches

This repository is a fork of `an1ndra/Messages`.

## The long-lived branches

- `development`: all work lands here. **Always kept: never delete, rename or rewrite it.**
- `Develop`: the upstream development line `development` was created from. Only updated from upstream, never committed to directly.
- `main`: full releases only (even minor: 1.2.0, 1.4.0). It only moves forward to a tested commit of `development`; nothing is committed on it directly.
- `development` is the default branch and carries the pre-releases (odd minor with a dash: 1.1.0-beta). Version rules: `.agents/skills/release`.
- Work branches (`fix/...`, `feature/...`) start from `development` and are merged back into it.

## Rules

- Push only after the user asked for it or said ok, to the current branch. Never force.
- Push with `git -c push.negotiate=true push origin <branch>` (plain pushes from cloud sessions can stall).
- Never open a pull request unless the user asks; never to upstream.
- Never delete `main`, `development` or `Develop`, and never put them into a delete command.
- Before any delete (`git push --delete`, `git branch -D`, the GitHub API): list every branch that would go, mark those with commits that are in no kept branch, and ask whether the user is really sure. Delete only after a clear yes to that list.
- Prefer `git branch -d` (refuses unmerged branches) over `-D`. For unmerged work, offer an archive tag (`archive/<name>`) first.

## Taking changes from upstream

1. `git fetch upstream Develop` (add the remote `https://github.com/an1ndra/Messages` once).
2. Merge into `development` in a merge commit, never a rebase of pushed work.
3. Conflicts in the removed features (spam scoring, keyword blocking, voice messages, the font option) are resolved by keeping them removed.
4. Run the full unit suite before pushing.

## A release

`main` fast-forwards to the release commit of `development` (`git push origin <sha>:main`); the first time this creates `main`. A new branch's push may not start Tests (its path filter sees no change): then start Tests by hand on `main` (`workflow_dispatch`), and release.yml follows. Links in a main release point to `main`, in a pre-release to `development` (`.agents/skills/release`). If `main` is not an ancestor, stop and ask. The release itself follows `.agents/skills/release`.
