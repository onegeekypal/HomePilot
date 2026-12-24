#!/bin/bash
# PostToolUse: format the edited Kotlin file with the ktlint engine version its module pins.
# Silently does nothing when no matching ktlint CLI is available, so it never blocks work.
#
# Lookup order for the CLI: $KTLINT_SHARED / $KTLINT_ANDROID (paths to a pinned binary),
# then `ktlint` on PATH if its version matches the module's pin.

file=$(jq -r '.tool_input.file_path // empty')
[[ "$file" == *.kt || "$file" == *.kts ]] || exit 0
[[ -f "$file" ]] || exit 0

root="${CLAUDE_PROJECT_DIR:-$(pwd)}"
versions="$root/gradle/libs.versions.toml"

case "$file" in
  "$root"/shared/*)
    pin=$(sed -n 's/^ktlintSharedEngine = "\(.*\)"/\1/p' "$versions")
    bin="${KTLINT_SHARED:-ktlint}"
    flags=()
    ;;
  "$root"/HomePurserAndroid/*)
    pin=$(sed -n 's/^ktlintAndroidEngine = "\(.*\)"/\1/p' "$versions")
    bin="${KTLINT_ANDROID:-ktlint}"
    flags=(--editorconfig="$root/.claude/hooks/android.editorconfig")
    ;;
  *)
    exit 0
    ;;
esac

command -v "$bin" >/dev/null 2>&1 || exit 0
installed=$("$bin" --version 2>/dev/null | grep -Eo '[0-9]+\.[0-9]+\.[0-9]+' | head -1)
[[ -n "$pin" && "$installed" == "$pin" ]] || exit 0

# Run from the repo root so .editorconfig applies. Remaining violations are reported to Claude
# as feedback (exit 2) so it can fix them by hand; formatting itself never fails the edit.
cd "$root" || exit 0
output=$("$bin" -F "${flags[@]}" --relative "${file#"$root"/}" 2>&1)
status=$?
if [[ $status -ne 0 && -n "$output" ]]; then
  echo "ktlint $pin found issues it could not auto-fix in ${file#"$root"/}:" >&2
  echo "$output" | grep -v '^$' | head -20 >&2
  exit 2
fi
exit 0
