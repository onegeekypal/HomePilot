#!/usr/bin/env bash
# Fails when the shipped dependencies no longer match third-party/notices.json and
# docs/THIRD_PARTY_LICENSES.md. Resolves dependencies only; does not build the apps.
set -euo pipefail
cd "$(dirname "$0")/.."

./gradlew -q -I scripts/licence-inventory.init.gradle --no-configuration-cache licenceInventory
python3 scripts/third_party_notices.py
