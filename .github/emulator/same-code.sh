#!/usr/bin/env bash
# same-code.sh <beta commit> [<commit>]
#
# Succeeds only when <commit> (HEAD by default) builds the same app as the
# pre-release <beta commit>: nothing may differ but the versionName and
# versionCode values and files that are not part of the app (docs, skills,
# issue templates, unit tests, this script). tests.yml then lets main skip an
# emulator check that the beta already passed. Any doubt (a commit that isn't
# here, a git error) counts as different.
set -uo pipefail

different() {
  echo "Not the same code: $1"
  exit 1
}

GRADLE=app/build.gradle.kts
BETA="${1:-}"
COMMIT="${2:-HEAD}"

[[ "$BETA" =~ ^[0-9a-f]{40}$ ]] || different "'$BETA' is not a full commit id"
git cat-file -e "$BETA^{commit}" 2>/dev/null || different "commit $BETA is not here"

BETA_GRADLE=$(git show "$BETA:$GRADLE") || different "no $GRADLE in $BETA"
COMMIT_GRADLE=$(git show "$COMMIT:$GRADLE") || different "no $GRADLE in $COMMIT"

grep -qE '^[[:space:]]*versionName = "[0-9.]+-[0-9A-Za-z.]+"' <<< "$BETA_GRADLE" ||
  different "$BETA is not a pre-release"

# --no-renames: a file moved into docs/ also counts as deleted where it was.
CHANGED=$(git diff --no-renames --name-only "$BETA" "$COMMIT" -- \
  ':(top)' ':(top,exclude)docs/' ':(top,exclude).agents/' ':(top,exclude,glob)*.md' \
  ':(top,exclude).github/ISSUE_TEMPLATE/' ':(top,exclude).github/emulator/same-code.sh' \
  ':(top,exclude)app/src/test/' ':(top,exclude)mms/src/test/') ||
  different "git diff failed"
[ -z "$CHANGED" ] || [ "$CHANGED" = "$GRADLE" ] || different "changed files:"$'\n'"$CHANGED"

without_version() {
  sed -E \
    -e 's/^([[:space:]]*versionName = )"[0-9A-Za-z.-]+"/\1/' \
    -e 's/^([[:space:]]*versionCode = )[0-9]+/\1/'
}
[ "$(without_version <<< "$BETA_GRADLE")" = "$(without_version <<< "$COMMIT_GRADLE")" ] ||
  different "$GRADLE changed beyond the version"

echo "Same code as $BETA"
