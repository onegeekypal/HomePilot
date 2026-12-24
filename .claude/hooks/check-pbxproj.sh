#!/bin/bash
# PostToolUse (Write): a new Swift file under HomePurseriOS/ is only compiled once project.pbxproj
# references it (the project uses explicit groups). Tell Claude when the reference is missing.

file=$(jq -r '.tool_input.file_path // empty')
[[ "$file" == *.swift ]] || exit 0

root="${CLAUDE_PROJECT_DIR:-$(pwd)}"
[[ "$file" == "$root"/HomePurseriOS/* ]] || exit 0

pbxproj="$root/HomePurseriOS/HomePurseriOS.xcodeproj/project.pbxproj"
[[ -f "$pbxproj" ]] || exit 0

name=$(basename "$file")
if grep -Fq "/* $name in Sources */" "$pbxproj"; then
  exit 0
fi

cat >&2 <<EOF
$name is not in the Sources build phase of HomePurseriOS.xcodeproj/project.pbxproj, so Xcode will not compile it.
Add a PBXFileReference, a PBXBuildFile, a PBXGroup child entry and a PBXSourcesBuildPhase entry for it
(see HomePurseriOS/CLAUDE.md). The check passes once "/* $name in Sources */" appears in project.pbxproj.
EOF
exit 2
