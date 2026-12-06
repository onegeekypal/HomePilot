#!/usr/bin/env bash
# Fails when iOS screens build raw colours instead of using theme tokens (DESIGN.md).
# Theme/ and the background presets are the only places allowed to.
set -euo pipefail
cd "$(dirname "$0")/../HomePilotiOS/HomePilotiOS"

hues='red|orange|yellow|green|mint|teal|cyan|blue|indigo|purple|pink|brown|gray'
pattern="Color\\((red|hue|white|\"|\\.sRGB|uiColor)"
pattern="$pattern|UIColor\\((red|hue|white)|UIColor\\.system"
pattern="$pattern|Color\\.($hues)\\b"
pattern="$pattern|(foregroundStyle|foregroundColor|tint|fill|background|stroke|strokeBorder)\\(\\.($hues)\\b"
pattern="$pattern|[?:] \\.($hues)\\b"

if grep -rnE "$pattern" --include='*.swift' . | grep -vE '^\./(Theme/|Shared/AppBackground)'; then
  echo "Raw colours found. Use a token from Theme/ or Colors.xcassets." >&2
  exit 1
fi
