#!/usr/bin/env bash
# Runs GitHub's CodeQL scan on the whole app as it is now, uncommitted changes
# included. Exits with 1 when there is something to fix. About 3 minutes; the
# first run also downloads CodeQL (700 MB).
#
#   .agents/skills/code-scanning/scripts/scan.sh
set -euo pipefail

root=$(git rev-parse --show-toplevel)
scripts="$root/.agents/skills/code-scanning/scripts"
cache="${XDG_CACHE_HOME:-$HOME/.cache}/messages-minus-codeql"
codeql="$cache/codeql"
mkdir -p "$cache"

if [ ! -x "$codeql/codeql" ]; then
  echo "Downloading CodeQL"
  curl -fsSL https://github.com/github/codeql-action/releases/latest/download/codeql-bundle-linux64.tar.gz \
    | tar xz -C "$cache"
fi

work=$(mktemp -d "$cache/scan.XXXXXX")
trap 'rm -rf "$work"' EXIT
src="$work/src"
mkdir "$src"
git -C "$root" ls-files -z --cached --others --exclude-standard \
  | (cd "$root" && xargs -0 sh -c 'for f; do [ ! -f "$f" ] || printf "%s\0" "$f"; done' sh) \
  | tar -C "$root" --null -T - -cf - | tar -C "$src" -xf -
[ ! -f "$root/local.properties" ] || cp "$root/local.properties" "$src/"

"$scripts/prepare-kotlin.sh" "$codeql" "$src"
embedded=$("$src/gradlew" -p "$src" --version 2>/dev/null | sed -nE 's/^Kotlin:[[:space:]]+([0-9.]+).*/\1/p')
project=$(sed -nE 's/^kotlin *= *"([^"]+)".*/\1/p' "$src/gradle/libs.versions.toml")
CODEQL_EXTRACTOR_KOTLIN_OVERRIDE_MAXIMUM_VERSION_LIMIT=$(printf '%s\n%s\n' "$embedded" "$project" | sort -V | tail -1 | awk -F. -v OFS=. '{ $3 = $3 + 1; print }')
export CODEQL_EXTRACTOR_KOTLIN_OVERRIDE_MAXIMUM_VERSION_LIMIT

echo "Building and reading the code"
if ! "$codeql/codeql" database create "$work/db" --language=java-kotlin --build-mode=manual --source-root="$src" \
  --command='./gradlew --no-daemon :app:compileDebugKotlin :mms:compileDebugKotlin --no-build-cache --no-configuration-cache' \
  > "$work/build.log" 2>&1; then
  grep -E ' e: |FAILED|went wrong|fatal error' -A2 "$work/build.log" | head -30 >&2
  exit 2
fi
"$scripts/check-extraction.sh" "$work/db" "$src"

echo "Looking for findings"
"$codeql/codeql" database analyze "$work/db" codeql/java-queries:codeql-suites/java-security-and-quality.qls \
  --format=sarif-latest --output="$work/results.sarif" --threads=0 > "$work/analyze.log" 2>&1 \
  || { tail -20 "$work/analyze.log" >&2; exit 2; }
python3 "$scripts/findings.py" "$work/results.sarif"
