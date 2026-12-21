# Licensing

HomePilot is licensed under the [Apache License 2.0](../LICENSE) (SPDX: `Apache-2.0`). Attribution that redistributors must keep is in [NOTICE](../NOTICE).

## Names, logo and app icon

**HomePilot** is the project: the code and this repository. **Home Pilot**, with a space, is the app's display name, such as under its icon on iOS. It also appears in the logo, artwork file names and NOTICE.

The Apache License grants no trademark rights (section 6). The names "HomePilot" and "Home Pilot", the logo (`Home Pilot Horizontal` image set) and the app icon (`Home Pilot.icon`) identify this project. Forks must use their own name and icon.

All layers of the app icon, including the bitmap `Home Pilot.icon/Assets/Window.png`, and the "Home Pilot" wordmark are original work by the project owner. The artwork files are licensed under Apache-2.0 like the rest of the repository; that licence does not include the right to use the name, logo or icon as a trademark.

Home Assistant is a trademark of its owner. HomePilot is an independent client and is not affiliated with or endorsed by the Home Assistant project.

## Project history

HomePilot was developed in a private repository. No version was published or distributed during that time, so there are no earlier versions available under another licence. The project as a whole is licensed under Apache-2.0 from that first public release.

Commits from the private period carry a GPL-3.0 `LICENSE` file. Nobody other than the project owner received that code under GPL-3.0. All project code was written by the maintainer or generated with AI coding tools on the maintainer's behalf; there are no third-party contributions.

## Contributions

Unless stated otherwise, contributions are accepted under Apache-2.0 (section 5 of the licence, "inbound = outbound"). No separate CLA is used.

## Third-party dependencies

[THIRD_PARTY_LICENSES.md](THIRD_PARTY_LICENSES.md) lists every third-party component that ships in the Android and iOS apps, including transitive ones, with its version, licence and notices. All are compatible with Apache-2.0. It also explains how to update the list when a dependency changes.

Build tools (Gradle wrapper, Android Gradle Plugin, KSP, ktlint) and test libraries do not ship and do not affect the app's licence.

### Platform resources

SF Symbols are used through the system API only and are not bundled; Apple's terms allow this in apps for Apple platforms. Fonts are system fonts; no font files are bundled.

## Obligations when shipping

The licences of the bundled components require their copyright lines, licence texts and NOTICE files to reach everyone who receives the app. The Android build drops dependency licence files from `META-INF`, so both apps need an offline Settings → About → Open Source Licences screen before a store release. The texts for it are collected in `third-party/`; the screens are not built yet.
