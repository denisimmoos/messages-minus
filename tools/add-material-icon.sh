#!/usr/bin/env bash
# Copies Material icons into the app from material-icons-extended's sources.
#
# The app depends on material-icons-core only; every other icon it uses is a
# source file under app/src/main/java/androidx/compose/material/icons/, in the
# same package as the library's, so `import androidx.compose.material.icons.
# rounded.Foo` and `Icons.Rounded.Foo` keep working unchanged.
#
# Usage:  tools/add-material-icon.sh rounded/AutoDelete [outlined/Star automirrored/rounded/Send ...]
# Themes: filled outlined rounded sharp twotone, each optionally under automirrored/.
set -euo pipefail

VERSION="${ICONS_VERSION:-1.7.8}"
BASE="https://dl.google.com/android/maven2/androidx/compose/material"
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
DEST="$ROOT/app/src/main/java/androidx/compose/material/icons"
CACHE="${XDG_CACHE_HOME:-$HOME/.cache}/material-icons-$VERSION"

[ $# -gt 0 ] || { sed -n '2,10p' "$0"; exit 1; }

mkdir -p "$CACHE"
fetch() {
    local jar="$CACHE/$1-sources.jar"
    [ -s "$jar" ] || curl -sSfLo "$jar" "$BASE/$1-android/$VERSION/$1-android-$VERSION-sources.jar"
    echo "$jar"
}
EXT="$(fetch material-icons-extended)"
CORE="$(fetch material-icons-core)"

status=0
for icon in "$@"; do
    icon="${icon%.kt}"
    entry="commonMain/androidx/compose/material/icons/$icon.kt"
    if unzip -l "$CORE" "$entry" >/dev/null 2>&1; then
        echo "skip  $icon (already in material-icons-core)"
    elif unzip -l "$EXT" "$entry" >/dev/null 2>&1; then
        mkdir -p "$DEST/$(dirname "$icon")"
        unzip -p "$EXT" "$entry" > "$DEST/$icon.kt"
        echo "added $icon"
    else
        echo "error $icon: no such icon in material-icons-extended $VERSION" >&2
        status=1
    fi
done
exit $status
