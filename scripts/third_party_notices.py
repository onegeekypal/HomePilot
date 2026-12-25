#!/usr/bin/env python3
"""Check third-party/notices.json and refresh the tables in docs/THIRD_PARTY_LICENSES.md.

Run through scripts/check-licences.sh. Exits 1 if a shipped module is missing or stale, a
licence needs review, a licence text is missing or unused, or the tables were out of date.
"""
import json
import pathlib
import re
import sys

ROOT = pathlib.Path(__file__).resolve().parent.parent
NOTICES = ROOT / "third-party/notices.json"
TEXTS = ROOT / "third-party/texts"
REPORT = ROOT / "docs/THIRD_PARTY_LICENSES.md"
INVENTORY = ROOT / "build/licence-inventory.json"
XCODE = ROOT / "HomePurseriOS/HomePurseriOS.xcodeproj"
SWIFT_PINS = XCODE / "project.xcworkspace/xcshareddata/swiftpm/Package.resolved"

# Licences reviewed as compatible with distributing the app under Apache-2.0.
REVIEWED = {
    "Apache-2.0", "MIT", "BSD-2-Clause-Views", "BSD-3-Clause", "BSL-1.0", "Unicode-3.0",
    "LicenseRef-Unicode-UCD",
    "MPL-2.0",  # File-level copyleft: needs a pointer to the source form in "remark".
}


def check(components):
    problems = []
    versions = {c["id"]: c["version"] for c in components}
    for c in components:
        if c["licence"] not in REVIEWED:
            problems.append(f"{c['id']}: licence {c['licence']} is not reviewed")
        if c.get("embeddedIn", c["id"]) not in versions:
            problems.append(f"{c['id']}: unknown embeddedIn {c['embeddedIn']}")
        # "okhttp 5.3.2" means the copied code was reviewed in that version of the library.
        for part in c["version"].split(", ") if "embeddedIn" in c and " " in c["version"] else []:
            library, reviewed = part.rsplit(" ", 1)
            if versions.get(library) != reviewed:
                problems.append(f"{c['id']}: review the code copied into {library} {versions.get(library)}")
        if c["licence"] == "MPL-2.0" and "https://" not in c.get("remark", ""):
            problems.append(f"{c['id']}: MPL-2.0 needs a source link in remark")

    used = {t for c in components for t in c["texts"]}
    on_disk = {p.name for p in TEXTS.iterdir()}
    problems += [f"missing text {t}" for t in sorted(used - on_disk)]
    problems += [f"unused text {t}" for t in sorted(on_disk - used)]

    if INVENTORY.exists():
        for platform, modules in json.loads(INVENTORY.read_text()).items():
            listed = {m for c in components for m in c.get("modules", {}).get(platform, [])}
            problems += [f"{platform}: not listed {m}" for m in sorted(set(modules) - listed)]
            problems += [f"{platform}: no longer shipped {m}" for m in sorted(listed - set(modules))]
    else:
        problems.append(f"{INVENTORY.relative_to(ROOT)} not found; run scripts/check-licences.sh")

    if SWIFT_PINS.exists():
        pins = {(p["identity"], p["state"].get("version"), p["state"]["revision"])
                for p in json.loads(SWIFT_PINS.read_text())["pins"]}
        listed = {(c["swiftPackage"]["identity"], c["version"], c["swiftPackage"]["revision"])
                  for c in components if "swiftPackage" in c}
        problems += [f"swift: not listed {p}" for p in sorted(pins - listed)]
        problems += [f"swift: no longer pinned {p}" for p in sorted(listed - pins)]
    else:
        problems.append("Package.resolved not found; open the Xcode project once")
    return problems


def table(components):
    rows = ["| Component | Version | Android | iOS | Licence | Texts |", "| --- | --- | --- | --- | --- | --- |"]
    for c in components:
        marks = ["yes" if p in c["platforms"] else "" for p in ("android", "ios")]
        texts = ", ".join(f"[{t[:-4]}](../third-party/texts/{t})" for t in c["texts"])
        rows.append(f"| [{c['name']}]({c['url']}) | {c['version']} | {marks[0]} | {marks[1]} "
                    f"| {c['licence']} | {texts} |")
    return "\n".join(rows)


def render(components):
    direct = [c for c in components if "embeddedIn" not in c]
    # A version such as "okhttp 5.3.2" already names the containing library.
    embedded = [c if " " in c["version"] else dict(c, version=f"{c['version']}, in {c['embeddedIn']}")
                for c in components if "embeddedIn" in c]
    old = report = REPORT.read_text()
    for marker, rows in (("components", direct), ("embedded", embedded)):
        block = f"<!-- {marker}:start -->\n{table(rows)}\n<!-- {marker}:end -->"
        report = re.sub(f"<!-- {marker}:start -->.*?<!-- {marker}:end -->", lambda _: block, report, flags=re.S)
    REPORT.write_text(report)
    return report != old


def main():
    components = json.loads(NOTICES.read_text())["components"]
    problems = check(components)
    if render(components):
        problems.append(f"{REPORT.relative_to(ROOT)} was out of date and has been rewritten; commit it")
    print("\n".join(problems) or f"OK: {len(components)} components")
    return 1 if problems else 0


if __name__ == "__main__":
    sys.exit(main())
