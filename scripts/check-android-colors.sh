#!/usr/bin/env bash
# Fails when Android screens build raw colours instead of using theme tokens (DESIGN.md).
set -euo pipefail
cd "$(dirname "$0")/.."

python3 - <<'PY'
from pathlib import Path
import re
import sys

source_root = Path("HomePurserAndroid/src/main/java")
app_package = source_root / "pl/onegeekypal/homepurser/android"
theme_files = {app_package / "ThemeColors.kt", app_package / "MyApplicationTheme.kt"}
number = r"[+-]?(?:[0-9]+(?:\.[0-9]*)?|\.[0-9]+)(?:[eE][+-]?[0-9]+)?[fF]?"
named = r"White|Black|Red|Green|Blue|Gray|DarkGray|LightGray|Yellow|Cyan|Magenta"
raw = re.compile(
    rf"\bColor\s*\(\s*(?:0[xX][\da-fA-F]|[0-9_]+[uUlL]*\s*\)|"
    rf"(?:red|green|blue|alpha)\s*=|{number}\s*,)"
    rf"|\bColor\s*\.\s*(?:(?:{named})\b|(?:hsv|hsl)\s*\()"
    r"|\bandroid\.graphics\.Color\b|\bparseColor\s*\("
)

# The light swatch displays reported hue/saturation or kelvin. Verify the input
# assignments alongside the two conversion calls and keep scanning the file.
device_swatch = re.compile(
    r'val hue = light\.hue\s+val saturation = light\.saturation\s+'
    r'if \(light\.colorMode in setOf\("hs", "xy", "rgb"\) && hue != null && saturation != null\) \{\s+'
    r'return (?P<hs>Color\.hsv\(hue\.toFloat\(\)\.coerceIn\(0f, 360f\), '
    r'\(saturation / 100\)\.toFloat\(\)\.coerceIn\(0f, 1f\), 1f\))\s+\}\s+'
    r'// [^\n]*\n\s*val kelvin = light\.kelvin \?: return null\s+'
    r'val warmth = \(\(6500 - kelvin\) / 4500\)\.toFloat\(\)\.coerceIn\(0f, 1f\)\s+'
    r'return (?P<temperature>Color\(1f, 1f - 0\.25f \* warmth, 1f - 0\.55f \* warmth\))'
)

if not source_root.is_dir():
    sys.exit(f"Android source directory is missing: {source_root}")

violations = False
for path in sorted(source_root.rglob("*.kt")):
    if path in theme_files or "theme" in path.relative_to(source_root).parts[:-1]:
        continue
    text = path.read_text(encoding="utf-8")
    swatch = device_swatch.search(text) if path == app_package / "DashboardWidgetContent.kt" else None
    allowed = {swatch.start("hs"), swatch.start("temperature")} if swatch else set()
    for match in raw.finditer(text):
        if match.start() not in allowed:
            line = text.count("\n", 0, match.start()) + 1
            snippet = text[match.start():].splitlines()[0]
            print(f"{path}:{line}: {snippet}", file=sys.stderr)
            violations = True

if violations:
    sys.exit("Raw colours found. Use a theme token (DESIGN.md) instead.")
PY
