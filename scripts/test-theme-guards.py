"""Exercise the CI theme guards against temporary copies of their inputs."""

import json
from pathlib import Path
import shutil
import subprocess
import sys
import tempfile
import unittest

ROOT = Path(__file__).resolve().parent.parent
IOS = Path("HomePurseriOS/HomePurseriOS")
ANDROID = Path("HomePurserAndroid/src/main/java/pl/onegeekypal/homepurser/android")
TOKENS = Path("docs/design-tokens.json")


class ThemeGuardTest(unittest.TestCase):
    def setUp(self):
        fixture = tempfile.TemporaryDirectory()
        self.addCleanup(fixture.cleanup)
        self.root = Path(fixture.name)
        for file in (
            "DESIGN.md",
            TOKENS,
            "scripts/check-android-colors.sh",
            "scripts/check-ios-colors.sh",
            "scripts/check-theme-tokens.py",
        ):
            target = self.root / file
            target.parent.mkdir(parents=True, exist_ok=True)
            shutil.copyfile(ROOT / file, target)
        assets = IOS / "Colors.xcassets"
        shutil.copytree(ROOT / assets, self.root / assets)

    def write(self, file, contents):
        path = self.root / file
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text(contents, encoding="utf-8")

    def assert_guard(self, command, status, message=""):
        result = subprocess.run(command, cwd=self.root, capture_output=True, text=True)
        output = result.stdout + result.stderr
        self.assertEqual(status, result.returncode, output)
        self.assertIn(message, output)

    def test_android_allows_theme_and_reported_device_colours(self):
        command = ["bash", "scripts/check-android-colors.sh"]
        widget = ANDROID / "DashboardWidgetContent.kt"
        source = (ROOT / widget).read_text(encoding="utf-8")
        self.write(ANDROID / "ThemeColors.kt", "val token = Color(0xFF123456)\n")
        self.write(ANDROID / "Screen.kt", "val clear = Color.Transparent\n")
        self.write(widget, source)
        self.assert_guard(command, 0)
        self.write(widget, source + "\nval raw = Color.hsv(120f, 1f, 1f)\n")
        self.assert_guard(command, 1, "DashboardWidgetContent.kt:")
        self.write(widget, source.replace("val hue = light.hue", "val hue = 120f"))
        self.assert_guard(command, 1, "DashboardWidgetContent.kt:")

    def test_android_rejects_raw_screen_colours(self):
        command = ["bash", "scripts/check-android-colors.sh"]
        for literal in (
            "Color( 0xFF123456)",
            "Color(4278190080)",
            "Color(0.1f, 0.2f, 0.3f)",
            "Color(\n    red = 0.1f, green = 0.2f, blue = 0.3f,\n)",
            "Color.hsv(120f, 1f, 1f)",
            "Color.hsv(hue, saturation, 1f)",
            "Color(1f, 1f - 0.25f * warmth, 1f - 0.55f * warmth)",
            "Color.Red",
        ):
            with self.subTest(literal=literal):
                self.write(ANDROID / "Screen.kt", f"val swatch = {literal}\n")
                self.assert_guard(command, 1, "Screen.kt:1")

    def test_ios_allows_theme_colours_but_rejects_raw_screen_colours(self):
        command = ["bash", "scripts/check-ios-colors.sh"]
        self.write(IOS / "Theme/Fixture.swift", "let token = Color(red: 0, green: 0, blue: 0)\n")
        self.write(IOS / "Screen.swift", "let swatch = Color.hpCard\n")
        self.assert_guard(command, 0)
        self.write(IOS / "Screen.swift", "let swatch = Color(red: 0, green: 0, blue: 0)\n")
        self.assert_guard(command, 1, "Screen.swift:1")

    def test_ios_increased_contrast_token_drift_fails(self):
        asset = IOS / "Colors.xcassets/hpTextSecondary.colorset/Contents.json"
        data = json.loads((self.root / asset).read_text(encoding="utf-8"))
        dark_high = next(
            entry for entry in data["colors"]
            if {"appearance": "luminosity", "value": "dark"} in entry.get("appearances", [])
            and {"appearance": "contrast", "value": "high"} in entry.get("appearances", [])
        )
        dark_high["color"]["components"]["red"] = "0x00"
        self.write(asset, json.dumps(data))
        self.assert_guard(
            [sys.executable, "scripts/check-theme-tokens.py"],
            1,
            "iOS: hpTextSecondary darkHighContrast",
        )

    def test_stale_android_export_fails(self):
        self.write(TOKENS, "{}\n")
        self.assert_guard(
            [sys.executable, "scripts/check-theme-tokens.py"],
            1,
            "docs/design-tokens.json is out of date",
        )

    def test_low_contrast_fails(self):
        design = self.root / "DESIGN.md"
        self.write("DESIGN.md", design.read_text(encoding="utf-8").replace("#0B1F3A", "#DCEBFF", 1))
        self.assert_guard(
            [sys.executable, "scripts/check-theme-tokens.py"],
            1,
            "contrast light: primaryInk on primaryFill is 1.00:1",
        )


if __name__ == "__main__":
    unittest.main()
