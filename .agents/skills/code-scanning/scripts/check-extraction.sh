#!/usr/bin/env bash
# Fails when CodeQL could not read the app's Kotlin files, because the scan
# then finds nothing and GitHub closes every open alert.
#
#   check-extraction.sh <CodeQL database> <source folder>
set -euo pipefail

logs=("$1"/log/kotlin-extractor*.log)
[ -e "${logs[0]}" ] || { echo "CodeQL saw no Kotlin compiler" >&2; exit 1; }

for module in app mms; do
  read=$(cat "${logs[@]}" | grep -c "Extracting file $2/$module/src/main/" || true)
  failed=$(cat "${logs[@]}" | grep -c "Failed to extract '$2/$module/src/main/" || true)
  echo "$module: $read Kotlin files, $failed not readable"
  [ "$read" -gt 0 ] && [ "$failed" -eq 0 ] || { echo "CodeQL did not read $module" >&2; exit 1; }
done
