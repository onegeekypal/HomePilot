#!/usr/bin/env bash
# Fails when Android screens build raw colours instead of using theme tokens (DESIGN.md).
# Only the theme (MyApplicationTheme.kt, Theme*.kt files and any `theme/` package) may build colours.
# Color.Transparent, Color.Unspecified and colours built from data (calendar or light
# colours passed as a variable) are allowed.
#
# scripts/android-color-baseline.txt lists the raw colours that were in screens when this
# check was added (before HP-33). New ones fail; a listed line that no longer exists fails
# too, so the list only shrinks. HP-33 removes the file.
#   --write-baseline   rewrite the baseline from the current sources (only to shrink it)
set -euo pipefail
root="$(cd "$(dirname "$0")/.." && pwd)"
cd "$root"
baseline="scripts/android-color-baseline.txt"
src="HomePilotAndroid/src/main"

named='White|Black|Red|Green|Blue|Gray|DarkGray|LightGray|Yellow|Cyan|Magenta'
pattern="Color\\(0x[0-9A-Fa-f]"
pattern="$pattern|Color\\((red|green|blue|alpha) *="
pattern="$pattern|Color\\([0-9.]+f? *,"
pattern="$pattern|Color\\.($named)\\b"
pattern="$pattern|Color\\.(hsv|hsl)\\("
pattern="$pattern|android\\.graphics\\.Color\\b|parseColor\\("

# "path: trimmed line", one per raw colour, theme files excluded.
found="$(grep -rnE "$pattern" --include='*.kt' "$src" \
  | grep -vE '^[^:]*(/theme/|/MyApplicationTheme\.kt:|/Theme[A-Za-z]*\.kt:)' \
  | sed -E 's/^([^:]*):[0-9]+:[[:space:]]*/\1: /; s/[[:space:]]+$//' \
  | LC_ALL=C sort || true)"

if [ "${1:-}" = "--write-baseline" ]; then
  if [ -n "$found" ]; then
    {
      echo "# Raw colours in Android screens before HP-33. Do not add lines; see check-android-colors.sh."
      printf '%s\n' "$found"
    } > "$baseline"
  else
    rm -f "$baseline"
  fi
  echo "Baseline written: $(printf '%s' "$found" | grep -c . || true) line(s)."
  exit 0
fi

listed=""
if [ -f "$baseline" ]; then listed="$(grep -v '^#' "$baseline" | grep . | LC_ALL=C sort || true)"; fi

new="$(LC_ALL=C comm -23 <(printf '%s\n' "$found" | grep . || true) <(printf '%s\n' "$listed" | grep . || true))"
stale="$(LC_ALL=C comm -13 <(printf '%s\n' "$found" | grep . || true) <(printf '%s\n' "$listed" | grep . || true))"

status=0
if [ -n "$new" ]; then
  printf '%s\n' "$new" >&2
  echo "Raw colours found. Use a theme token (DESIGN.md) instead." >&2
  status=1
fi
if [ -n "$stale" ]; then
  printf '%s\n' "$stale" >&2
  echo "These baseline lines are gone. Delete them from $baseline (run with --write-baseline)." >&2
  status=1
fi
exit $status
