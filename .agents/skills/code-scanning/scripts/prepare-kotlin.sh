#!/usr/bin/env bash
# CodeQL reads no Kotlin file, without an error, when the project's Kotlin is a
# minor version newer than its newest extractor. Then this sets the older
# version for the scan. Only for a copy of the sources that is thrown away.
#
#   prepare-kotlin.sh <CodeQL folder> <source folder>
set -euo pipefail

codeql=$1
source=$2
toml="$source/gradle/libs.versions.toml"

minor() { cut -d. -f1,2 <<<"$1"; }

project=$(sed -nE 's/^kotlin *= *"([^"]+)".*/\1/p' "$toml" | head -1)
newest=$(grep -vE -- '-' "$codeql/java/tools/kotlin-versions.list" | sort -V | tail -1)
[ -n "$project" ] && [ -n "$newest" ] || { echo "Kotlin version not found" >&2; exit 1; }

highest=$(printf '%s\n%s\n' "$(minor "$project")" "$(minor "$newest")" | sort -V | tail -1)
if [ "$(minor "$project")" = "$(minor "$newest")" ] || [ "$highest" = "$(minor "$newest")" ]; then
  echo "CodeQL can read Kotlin $project"
  exit 0
fi

echo "CodeQL reads Kotlin up to $newest: scanning with it instead of $project"
sed -i -E "s/^(kotlin *= *)\"[^\"]+\"/\1\"$newest\"/" "$toml"
cat >> "$source/build.gradle.kts" <<'GRADLE'

subprojects {
    tasks.withType<org.jetbrains.kotlin.gradle.tasks.KotlinCompile>().configureEach {
        compilerOptions.freeCompilerArgs.add("-XXLanguage:+UnnamedLocalVariables")
    }
}
GRADLE
