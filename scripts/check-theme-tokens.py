#!/usr/bin/env python3
"""Theme token guard (HP-36).

DESIGN.md is the canonical token table. This script:

1. reads the colour tables in DESIGN.md (roles, room colours, surfaces, increased contrast);
2. checks WCAG 2.x contrast for every text/surface and role pair, light and dark, with and
   without increased contrast, against the minimums DESIGN.md states;
3. checks that every iOS colour set in Colors.xcassets matches DESIGN.md in all four
   appearances, and that DESIGN.md has no token iOS is missing;
4. checks that docs/design-tokens.json, the machine-readable copy that Android's parity test
   reads, is up to date. `--write` regenerates it.

Standard library only. Exit code 1 on any failure.
"""

import argparse
import json
import os
import re
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
DESIGN = os.path.join(ROOT, "DESIGN.md")
TOKENS_JSON = os.path.join(ROOT, "docs", "design-tokens.json")
IOS_COLORS = os.path.join(ROOT, "HomePurseriOS", "HomePurseriOS", "Colors.xcassets")

MODES = ("light", "dark", "lightHighContrast", "darkHighContrast")

# DESIGN.md row label -> token prefix.
ROLES = {
    "Primary": "primary",
    "Lights": "lights",
    "Heating": "heating",
    "Secure": "secure",
    "Attention": "attention",
}
ROOMS = {
    "Sage": "roomSage",
    "Terracotta": "roomTerracotta",
    "Teal": "roomTeal",
    "Plum": "roomPlum",
    "Graphite": "roomGraphite",
}
# DESIGN.md surface row label -> token names, in column order.
SURFACES = {
    "Canvas / card": ("canvas", "card"),
    "Text / secondary text": ("text", "textSecondary"),
    "Secondary text": ("textSecondary",),
    "Accent / on accent": ("accent", "onAccent"),
    "Attention text": ("attentionText",),
}

# Minimum contrast ratios, from DESIGN.md "Increased contrast" and "Red".
INK_ON_FILL = 11.0
WHITE_ON_GLYPH = {"light": 4.2, "dark": 3.3}
SECONDARY_ON_CARD = 5.9
TEXT_AA = 4.5

WHITE = (255, 255, 255, 1.0)


class Failures:
    def __init__(self):
        self.items = []

    def add(self, message):
        self.items.append(message)


def hex_colour(text):
    match = re.fullmatch(r"#([0-9A-Fa-f]{6})", text.strip().strip("`"))
    if not match:
        raise ValueError("not a #RRGGBB colour: %r" % text)
    value = match.group(1)
    return (int(value[0:2], 16), int(value[2:4], 16), int(value[4:6], 16), 1.0)


def cells(line):
    return [c.strip() for c in line.strip().strip("|").split("|")]


def tables(markdown):
    """Yields (section heading, header cells, rows of cells) for each pipe table."""
    heading = ""
    lines = markdown.splitlines()
    i = 0
    while i < len(lines):
        line = lines[i]
        if line.startswith("#"):
            heading = line.lstrip("#").strip()
        if line.startswith("|") and i + 1 < len(lines) and re.match(r"^\|[\s:|-]+\|$", lines[i + 1].strip()):
            header = cells(line)
            rows = []
            i += 2
            while i < len(lines) and lines[i].startswith("|"):
                rows.append(cells(lines[i]))
                i += 1
            yield heading, header, rows
            continue
        i += 1


def colours_in(cell):
    return [hex_colour(c) for c in re.findall(r"`#[0-9A-Fa-f]{6}`", cell)]


def row_key(label, names):
    for name in names:
        if label == name or label.startswith(name + " ") or label.startswith(name + "("):
            return name
    return None


def parse_design(markdown):
    """Returns {token: {mode: (r, g, b, a)}} from DESIGN.md."""
    base = {}
    high = {}
    seen = set()
    for heading, header, rows in tables(markdown):
        increased = heading == "Increased contrast"
        first = header[0]
        if first in ("Role", "Room colour") and len(header) == 3:
            seen.add((heading, first))
            for row in rows:
                name = row_key(row[0], list(ROLES) + list(ROOMS))
                if name is None:
                    continue
                prefix = ROLES.get(name) or ROOMS[name]
                light, dark = colours_in(row[1]), colours_in(row[2])
                if not increased:
                    for part, l_value, d_value in zip(("Fill", "Glyph", "Ink"), light, dark):
                        base[prefix + part] = {"light": l_value, "dark": d_value}
                else:
                    # Light: glyph / ink. Dark: fill / glyph.
                    high.setdefault(prefix + "Glyph", {})["light"] = light[0]
                    high.setdefault(prefix + "Ink", {})["light"] = light[1]
                    high.setdefault(prefix + "Fill", {})["dark"] = dark[0]
                    high.setdefault(prefix + "Glyph", {})["dark"] = dark[1]
        elif first == "Surface" and header[1:] == ["Light", "Dark"]:
            seen.add((heading, first))
            for row in rows:
                name = row_key(row[0], SURFACES)
                if name is None:
                    continue
                tokens = SURFACES[name]
                light, dark = colours_in(row[1]), colours_in(row[2])
                for token, l_value, d_value in zip(tokens, light, dark):
                    target = high if increased else base
                    target.setdefault(token, {}).update({"light": l_value, "dark": d_value})

    expected = {("Colour", "Role"), ("Room colours", "Room colour"), ("Colour", "Surface"),
                ("Increased contrast", "Role"), ("Increased contrast", "Surface")}
    missing = expected - seen
    if missing:
        raise ValueError("DESIGN.md is missing token tables: %s" % sorted(missing))

    # A level bar's fill on a filled surface is white at N% in light mode and M% in dark.
    level = re.search(r"level bar's fill on a filled surface is white at (\d+)% in light mode and (\d+)% in dark",
                      markdown)
    if not level:
        raise ValueError("DESIGN.md no longer states the level bar fill")
    base["levelFill"] = {"light": (255, 255, 255, int(level.group(1)) / 100),
                         "dark": (255, 255, 255, int(level.group(2)) / 100)}

    # "Anything not listed is unchanged: light fills stay as above and ink is white in dark mode."
    tokens = {}
    for token, values in base.items():
        tokens[token] = {
            "light": values["light"],
            "dark": values["dark"],
            "lightHighContrast": high.get(token, {}).get("light", values["light"]),
            "darkHighContrast": high.get(token, {}).get("dark", values["dark"]),
        }
    unknown = set(high) - set(base)
    if unknown:
        raise ValueError("increased-contrast rows with no base token: %s" % sorted(unknown))
    return tokens


# ── Contrast ────────────────────────────────────────────────────────────────


def luminance(colour):
    def channel(c):
        c = c / 255
        return c / 12.92 if c <= 0.04045 else ((c + 0.055) / 1.055) ** 2.4

    r, g, b = colour[:3]
    return 0.2126 * channel(r) + 0.7152 * channel(g) + 0.0722 * channel(b)


def contrast(a, b):
    la, lb = luminance(a), luminance(b)
    return (max(la, lb) + 0.05) / (min(la, lb) + 0.05)


def contrast_pairs(tokens):
    """Yields (label, foreground, background, minimum) for every pair DESIGN.md sets a minimum for."""
    roles = list(ROLES.values()) + list(ROOMS.values())
    for mode in MODES:
        dark = mode.startswith("dark")
        for role in roles:
            fill = tokens[role + "Fill"][mode]
            glyph = tokens[role + "Glyph"][mode]
            ink = tokens[role + "Ink"][mode]
            yield mode, "%sInk on %sFill" % (role, role), ink, fill, INK_ON_FILL
            yield mode, "white on %sGlyph" % role, WHITE, glyph, WHITE_ON_GLYPH["dark" if dark else "light"]
        for surface in ("canvas", "card"):
            bg = tokens[surface][mode]
            yield mode, "text on " + surface, tokens["text"][mode], bg, TEXT_AA
            yield mode, "textSecondary on " + surface, tokens["textSecondary"][mode], bg, TEXT_AA
            yield mode, "accent on " + surface, tokens["accent"][mode], bg, TEXT_AA
            yield mode, "attentionText on " + surface, tokens["attentionText"][mode], bg, TEXT_AA
        yield mode, "textSecondary on card", tokens["textSecondary"][mode], tokens["card"][mode], SECONDARY_ON_CARD
        yield mode, "onAccent on accent", tokens["onAccent"][mode], tokens["accent"][mode], TEXT_AA


def check_contrast(tokens, failures):
    count = 0
    for mode, label, fg, bg, minimum in contrast_pairs(tokens):
        count += 1
        ratio = contrast(fg, bg)
        if ratio + 1e-9 < minimum:
            failures.add("contrast %s: %s is %.2f:1, below %.1f:1" % (mode, label, ratio, minimum))
    return count


# ── iOS parity ──────────────────────────────────────────────────────────────


def ios_name(token):
    if token == "accent":
        return "AccentColor"
    return "hp" + token[0].upper() + token[1:]


def parse_component(value):
    value = value.strip()
    if value.lower().startswith("0x"):
        return int(value, 16)
    number = float(value)
    return int(round(number * 255)) if number <= 1 and "." in value else int(number)


def read_colorset(path):
    """Returns {mode: (r, g, b, a)} as iOS resolves it: missing appearances fall back."""
    with open(path) as handle:
        data = json.load(handle)
    found = {}
    for entry in data.get("colors", []):
        if entry.get("idiom", "universal") != "universal":
            continue
        appearances = {(a["appearance"], a["value"]) for a in entry.get("appearances", [])}
        if ("luminosity", "light") in appearances:
            appearances.discard(("luminosity", "light"))
        dark = ("luminosity", "dark") in appearances
        high = ("contrast", "high") in appearances
        components = entry["color"]["components"]
        if entry["color"].get("color-space", "srgb") not in ("srgb", "extended-srgb"):
            raise ValueError("%s: colour space must be sRGB" % path)
        colour = (parse_component(components["red"]), parse_component(components["green"]),
                  parse_component(components["blue"]), round(float(components.get("alpha", "1")), 3))
        found[(dark, high)] = colour
    if (False, False) not in found:
        raise ValueError("%s: no default appearance" % path)
    any_ = found[(False, False)]
    dark = found.get((True, False), any_)
    return {
        "light": any_,
        "dark": dark,
        "lightHighContrast": found.get((False, True), any_),
        "darkHighContrast": found.get((True, True), dark),
    }


def describe(colour):
    text = "#%02X%02X%02X" % colour[:3]
    return text if colour[3] == 1 else "%s@%.2f" % (text, colour[3])


def same(a, b):
    return a[:3] == b[:3] and abs(a[3] - b[3]) < 0.006


def check_ios(tokens, failures):
    on_disk = {name[: -len(".colorset")] for name in os.listdir(IOS_COLORS) if name.endswith(".colorset")}
    expected = {ios_name(token): token for token in tokens}
    for name in sorted(set(expected) - on_disk):
        failures.add("iOS: Colors.xcassets has no %s.colorset for DESIGN.md token %s" % (name, expected[name]))
    for name in sorted(on_disk - set(expected)):
        failures.add("iOS: %s.colorset is not a DESIGN.md token; add it to DESIGN.md or remove it" % name)
    for name in sorted(on_disk & set(expected)):
        actual = read_colorset(os.path.join(IOS_COLORS, name + ".colorset", "Contents.json"))
        want = tokens[expected[name]]
        for mode in MODES:
            if not same(actual[mode], want[mode]):
                failures.add("iOS: %s %s is %s, DESIGN.md says %s"
                             % (name, mode, describe(actual[mode]), describe(want[mode])))
    return len(on_disk & set(expected))


# ── Exported tokens ─────────────────────────────────────────────────────────


def argb(colour):
    alpha = int(round(colour[3] * 255))
    return "#%02X%02X%02X%02X" % ((alpha,) + tuple(colour[:3]))


def export(tokens):
    body = {
        "_comment": "Generated from DESIGN.md by scripts/check-theme-tokens.py --write. Do not edit by hand.",
        "format": "#AARRGGBB",
        "modes": list(MODES),
        "tokens": {token: {mode: argb(tokens[token][mode]) for mode in MODES} for token in sorted(tokens)},
        "contrast": [
            {"mode": mode, "pair": label, "minimum": minimum}
            for mode, label, _, _, minimum in contrast_pairs(tokens)
        ],
    }
    return json.dumps(body, indent=2) + "\n"


def main():
    parser = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    parser.add_argument("--write", action="store_true", help="regenerate docs/design-tokens.json")
    args = parser.parse_args()

    with open(DESIGN, encoding="utf-8") as handle:
        tokens = parse_design(handle.read())

    failures = Failures()
    pairs = check_contrast(tokens, failures)
    colorsets = check_ios(tokens, failures)

    exported = export(tokens)
    if args.write:
        with open(TOKENS_JSON, "w", encoding="utf-8") as handle:
            handle.write(exported)
    else:
        current = open(TOKENS_JSON, encoding="utf-8").read() if os.path.exists(TOKENS_JSON) else ""
        if current != exported:
            failures.add("docs/design-tokens.json is out of date with DESIGN.md; "
                         "run scripts/check-theme-tokens.py --write")

    if failures.items:
        for item in failures.items:
            print("✗ " + item, file=sys.stderr)
        print("Theme tokens: %d problem(s). DESIGN.md is canonical." % len(failures.items), file=sys.stderr)
        return 1
    print("Theme tokens: %d tokens, %d contrast pairs, %d iOS colour sets match DESIGN.md."
          % (len(tokens), pairs, colorsets))
    return 0


if __name__ == "__main__":
    sys.exit(main())
