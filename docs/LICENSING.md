# Licensing

Home Pilot is licensed under the [Apache License 2.0](../LICENSE) (SPDX: `Apache-2.0`). Attribution that redistributors must keep is in [NOTICE](../NOTICE).

## Names, logo and app icon

The Apache License grants no trademark rights (section 6). The name "Home Pilot", the logo (`Home Pilot Horizontal` image set) and the app icon (`Home Pilot.icon`) identify this project. Forks must use their own name and icon.

All layers of the app icon, including the bitmap `Home Pilot.icon/Assets/Window.png`, and the "Home Pilot" wordmark are original work by the project owner. The artwork files are licensed under Apache-2.0 like the rest of the repository; that licence does not include the right to use the name, logo or icon as a trademark.

Home Assistant is a trademark of its owner. Home Pilot is an independent client and is not affiliated with or endorsed by the Home Assistant project.

## Project history

Home Pilot was developed in a private repository. No version was published or distributed during that time, so there are no earlier versions available under another licence. The project as a whole is licensed under Apache-2.0 from that first public release.

Commits from the private period carry a GPL-3.0 `LICENSE` file. Nobody other than the project owner received that code under GPL-3.0. All project code was written by the maintainer or generated with AI coding tools on the maintainer's behalf; there are no third-party contributions.

## Contributions

Unless stated otherwise, contributions are accepted under Apache-2.0 (section 5 of the licence, "inbound = outbound"). No separate CLA is used.

## Third-party dependencies

Direct dependencies and their declared licences. Versions come from `gradle/libs.versions.toml` and the Xcode project's Swift package references. All are compatible with Apache-2.0.

### Kotlin Multiplatform and Android

| Library | Version | Licence |
| --- | --- | --- |
| Kotlin standard library, kotlinx-coroutines, kotlinx-serialization, kotlinx-datetime (JetBrains) | see catalog | Apache-2.0 |
| Ktor client (core, websockets, content negotiation, OkHttp, Darwin) | 3.5.1 | Apache-2.0 |
| OkHttp, Okio (transitive via Ktor and Coil) | transitive | Apache-2.0 |
| Koin | 4.2.2 | Apache-2.0 |
| KStore (`io.github.xxfast`) | 1.1.0 | Apache-2.0 |
| dns-sd-kt (`com.appstractive`) | 1.1.0 | Apache-2.0 |
| KVault (`com.liftric`) | 1.12.0 | MIT |
| KMP-ObservableViewModel | 1.1.0 | MIT |
| KMP-NativeCoroutines | 1.0.6 | MIT |
| Coil | 2.7.0 | Apache-2.0 |
| AndroidX (Compose UI, Material 3, Material Icons Extended, Activity, Navigation, Browser, Core KTX) | see catalog | Apache-2.0 |
| AndroidX Test, Espresso, Compose UI Test (tests only, not shipped) | see catalog | Apache-2.0 |

### iOS (Swift Package Manager)

| Package | Licence |
| --- | --- |
| KMP-ObservableViewModel (Swift) | MIT |
| KMP-NativeCoroutines (Swift) | MIT |
| Nuke | MIT |

### Build tooling (not shipped)

Gradle wrapper, Android Gradle Plugin, KSP, ktlint Gradle plugin: Apache-2.0 or MIT. They do not affect the app's licence.

### Platform resources

SF Symbols are used through the system API only and are not bundled; Apple's terms allow this in apps for Apple platforms. Fonts are system fonts; no font files are bundled.

## Obligations when shipping

MIT and Apache-2.0 both require the copyright and licence text of each dependency to ship with the binary. The Android build drops dependency licence files from `META-INF`, so the app needs an offline "Open source licences" screen on both platforms before release (tracked in HP-49).

## Open items

- Transitive dependency inventory: the table above was built from declared dependencies and their published POM licence fields. Generate a full transitive report (for example with a Gradle licence plugin and a Swift package licence tool) before the first store release.
