# Third-party licences

Everything from other projects that ships inside the HomePurser apps, with its licence. The project's own licence is in [LICENSE](../LICENSE) and is explained in [LICENSING.md](LICENSING.md).

**Result (2026-12-15): no incompatible and no unknown licence is left unresolved.** Every component is under Apache-2.0, MIT, BSD, Boost or Unicode terms, except one data file under MPL-2.0, which is compatible (see [Findings](#findings)). Nothing shipped is under the GPL, LGPL or AGPL.

This is an engineering review of published licence files, not legal advice.

## What is covered

| Part of the app | Source of the inventory |
| --- | --- |
| Android app | Gradle `releaseRuntimeClasspath` of `:HomePurserAndroid`, direct and transitive |
| Shared Kotlin framework in the iOS app | Gradle `iosArm64CompileKlibraries` of `:shared`, the same libraries that `linkReleaseFrameworkIosArm64` links, plus the Kotlin/Native runtime |
| Swift packages in the iOS app | `Package.resolved` |
| Code copied into those libraries | Their licence files, notices and published sources, searched for other projects' licences |

Not covered because it does not ship: test dependencies, debug-only dependencies, Gradle and Xcode build tools, and Apple's and Android's own system frameworks. The Android list is the state before R8 removes unused code, so it can name a little more than the release APK contains.

## Findings

| Finding | Resolution |
| --- | --- |
| OkHttp ships the Public Suffix List, which is under **MPL-2.0**. | Compatible. MPL-2.0 applies to that file only and allows combining it with Apache-2.0 code. The notice has to say where the source form is, so its entry carries the links. |
| libbacktrace, in the Kotlin/Native runtime, is copyright the **Free Software Foundation**. | Compatible. The licence is BSD-3-Clause, not the GPL. |
| dns-sd-kt compiles in Apple's SwiftAsyncDNSResolver but does not pass on its **NOTICE** file. | Resolved by listing it separately and including the upstream NOTICE, as Apache-2.0 section 4(d) requires. |
| Tink contains repackaged Protocol Buffers and a port of curve25519-donna, neither named in its published metadata. | Both are BSD-3-Clause. Listed separately with their texts. |
| The published metadata of `slf4j-api` and `listenablefuture` names **no licence**. | It is declared in their parent projects: MIT for SLF4J, Apache-2.0 for Guava. Confirmed against the upstream licence files. |
| KStore, dns-sd-kt and the Public Suffix List publish no copyright line. | Nothing to reproduce. The licence text and project link are included. |
| The Kotlin toolchain folder also carries licences such as JSON.org, Netscape, LGPL and Breakpad. | Not shipped. They cover the compiler, its tests or other targets. The iOS runtime files and the Android standard library were checked for that code. |
| RxSwift is linked into the iOS app, although no app code uses it. | MIT, so compatible. Removing the `KMPNativeCoroutinesRxSwift` product from the app target would drop it. |

## Components

<!-- components:start -->
| Component | Version | Android | iOS | Licence | Texts |
| --- | --- | --- | --- | --- | --- |
| [Accompanist Drawable Painter](https://github.com/google/accompanist) | 0.32.0 | yes |  | Apache-2.0 | [Apache-2.0](../third-party/texts/Apache-2.0.txt) |
| [AndroidX activity](https://github.com/androidx/androidx) | 1.13.0 | yes |  | Apache-2.0 | [Apache-2.0](../third-party/texts/Apache-2.0.txt) |
| [AndroidX annotation](https://github.com/androidx/androidx) | 1.10.0 | yes |  | Apache-2.0 | [Apache-2.0](../third-party/texts/Apache-2.0.txt) |
| [AndroidX annotation](https://github.com/androidx/androidx) | 1.4.1 | yes |  | Apache-2.0 | [Apache-2.0](../third-party/texts/Apache-2.0.txt) |
| [AndroidX annotation](https://github.com/androidx/androidx) | 1.9.1 |  | yes | Apache-2.0 | [Apache-2.0](../third-party/texts/Apache-2.0.txt) |
| [AndroidX appcompat](https://github.com/androidx/androidx) | 1.7.1 | yes |  | Apache-2.0 | [Apache-2.0](../third-party/texts/Apache-2.0.txt) |
| [AndroidX arch.core](https://github.com/androidx/androidx) | 2.2.0 | yes |  | Apache-2.0 | [Apache-2.0](../third-party/texts/Apache-2.0.txt) |
| [AndroidX autofill](https://github.com/androidx/androidx) | 1.0.0 | yes |  | Apache-2.0 | [Apache-2.0](../third-party/texts/Apache-2.0.txt) |
| [AndroidX browser](https://github.com/androidx/androidx) | 1.9.0 | yes |  | Apache-2.0 | [Apache-2.0](../third-party/texts/Apache-2.0.txt) |
| [AndroidX collection](https://github.com/androidx/androidx) | 1.5.0 | yes |  | Apache-2.0 | [Apache-2.0](../third-party/texts/Apache-2.0.txt) |
| [AndroidX compose.animation](https://github.com/androidx/androidx) | 1.8.1 | yes |  | Apache-2.0 | [Apache-2.0](../third-party/texts/Apache-2.0.txt) |
| [AndroidX compose.foundation](https://github.com/androidx/androidx) | 1.8.1 | yes |  | Apache-2.0 | [Apache-2.0](../third-party/texts/Apache-2.0.txt) |
| [AndroidX compose.material](https://github.com/androidx/androidx) | 1.7.8 | yes |  | Apache-2.0 | [Apache-2.0](../third-party/texts/Apache-2.0.txt) |
| [AndroidX compose.material](https://github.com/androidx/androidx) | 1.8.1 | yes |  | Apache-2.0 | [Apache-2.0](../third-party/texts/Apache-2.0.txt) |
| [AndroidX compose.material3](https://github.com/androidx/androidx) | 1.4.0 | yes |  | Apache-2.0 | [Apache-2.0](../third-party/texts/Apache-2.0.txt) |
| [AndroidX compose.runtime](https://github.com/androidx/androidx) | 1.11.4 | yes |  | Apache-2.0 | [Apache-2.0](../third-party/texts/Apache-2.0.txt) |
| [AndroidX compose.ui](https://github.com/androidx/androidx) | 1.11.4 | yes |  | Apache-2.0 | [Apache-2.0](../third-party/texts/Apache-2.0.txt) |
| [AndroidX concurrent](https://github.com/androidx/androidx) | 1.1.0 | yes |  | Apache-2.0 | [Apache-2.0](../third-party/texts/Apache-2.0.txt) |
| [AndroidX core](https://github.com/androidx/androidx) | 1.0.0 | yes |  | Apache-2.0 | [Apache-2.0](../third-party/texts/Apache-2.0.txt) |
| [AndroidX core](https://github.com/androidx/androidx) | 1.19.0 | yes |  | Apache-2.0 | [Apache-2.0](../third-party/texts/Apache-2.0.txt) |
| [AndroidX cursoradapter](https://github.com/androidx/androidx) | 1.0.0 | yes |  | Apache-2.0 | [Apache-2.0](../third-party/texts/Apache-2.0.txt) |
| [AndroidX customview](https://github.com/androidx/androidx) | 1.0.0 | yes |  | Apache-2.0 | [Apache-2.0](../third-party/texts/Apache-2.0.txt) |
| [AndroidX documentfile](https://github.com/androidx/androidx) | 1.0.0 | yes |  | Apache-2.0 | [Apache-2.0](../third-party/texts/Apache-2.0.txt) |
| [AndroidX drawerlayout](https://github.com/androidx/androidx) | 1.0.0 | yes |  | Apache-2.0 | [Apache-2.0](../third-party/texts/Apache-2.0.txt) |
| [AndroidX dynamicanimation](https://github.com/androidx/androidx) | 1.0.0 | yes |  | Apache-2.0 | [Apache-2.0](../third-party/texts/Apache-2.0.txt) |
| [AndroidX emoji2](https://github.com/androidx/androidx) | 1.4.0 | yes |  | Apache-2.0 | [Apache-2.0](../third-party/texts/Apache-2.0.txt) |
| [AndroidX exifinterface](https://github.com/androidx/androidx) | 1.3.7 | yes |  | Apache-2.0 | [Apache-2.0](../third-party/texts/Apache-2.0.txt) |
| [AndroidX fragment](https://github.com/androidx/androidx) | 1.8.9 | yes |  | Apache-2.0 | [Apache-2.0](../third-party/texts/Apache-2.0.txt) |
| [AndroidX graphics](https://github.com/androidx/androidx) | 1.0.1 | yes |  | Apache-2.0 | [Apache-2.0](../third-party/texts/Apache-2.0.txt) |
| [AndroidX interpolator](https://github.com/androidx/androidx) | 1.0.0 | yes |  | Apache-2.0 | [Apache-2.0](../third-party/texts/Apache-2.0.txt) |
| [AndroidX legacy](https://github.com/androidx/androidx) | 1.0.0 | yes |  | Apache-2.0 | [Apache-2.0](../third-party/texts/Apache-2.0.txt) |
| [AndroidX lifecycle](https://github.com/androidx/androidx) | 2.10.0 | yes |  | Apache-2.0 | [Apache-2.0](../third-party/texts/Apache-2.0.txt) |
| [AndroidX lifecycle](https://github.com/androidx/androidx) | 2.9.2 |  | yes | Apache-2.0 | [Apache-2.0](../third-party/texts/Apache-2.0.txt) |
| [AndroidX loader](https://github.com/androidx/androidx) | 1.0.0 | yes |  | Apache-2.0 | [Apache-2.0](../third-party/texts/Apache-2.0.txt) |
| [AndroidX localbroadcastmanager](https://github.com/androidx/androidx) | 1.0.0 | yes |  | Apache-2.0 | [Apache-2.0](../third-party/texts/Apache-2.0.txt) |
| [AndroidX navigation](https://github.com/androidx/androidx) | 2.9.8 | yes |  | Apache-2.0 | [Apache-2.0](../third-party/texts/Apache-2.0.txt) |
| [AndroidX navigationevent](https://github.com/androidx/androidx) | 1.0.0 | yes |  | Apache-2.0 | [Apache-2.0](../third-party/texts/Apache-2.0.txt) |
| [AndroidX print](https://github.com/androidx/androidx) | 1.0.0 | yes |  | Apache-2.0 | [Apache-2.0](../third-party/texts/Apache-2.0.txt) |
| [AndroidX profileinstaller](https://github.com/androidx/androidx) | 1.4.0 | yes |  | Apache-2.0 | [Apache-2.0](../third-party/texts/Apache-2.0.txt) |
| [AndroidX resourceinspection](https://github.com/androidx/androidx) | 1.0.1 | yes |  | Apache-2.0 | [Apache-2.0](../third-party/texts/Apache-2.0.txt) |
| [AndroidX savedstate](https://github.com/androidx/androidx) | 1.4.0 | yes |  | Apache-2.0 | [Apache-2.0](../third-party/texts/Apache-2.0.txt) |
| [AndroidX security](https://github.com/androidx/androidx) | 1.1.0-alpha06 | yes |  | Apache-2.0 | [Apache-2.0](../third-party/texts/Apache-2.0.txt) |
| [AndroidX startup](https://github.com/androidx/androidx) | 1.2.0 | yes |  | Apache-2.0 | [Apache-2.0](../third-party/texts/Apache-2.0.txt) |
| [AndroidX tracing](https://github.com/androidx/androidx) | 1.2.0 | yes |  | Apache-2.0 | [Apache-2.0](../third-party/texts/Apache-2.0.txt) |
| [AndroidX transition](https://github.com/androidx/androidx) | 1.6.0 | yes |  | Apache-2.0 | [Apache-2.0](../third-party/texts/Apache-2.0.txt) |
| [AndroidX vectordrawable](https://github.com/androidx/androidx) | 1.1.0 | yes |  | Apache-2.0 | [Apache-2.0](../third-party/texts/Apache-2.0.txt) |
| [AndroidX versionedparcelable](https://github.com/androidx/androidx) | 1.1.1 | yes |  | Apache-2.0 | [Apache-2.0](../third-party/texts/Apache-2.0.txt) |
| [AndroidX viewpager](https://github.com/androidx/androidx) | 1.0.0 | yes |  | Apache-2.0 | [Apache-2.0](../third-party/texts/Apache-2.0.txt) |
| [AndroidX window](https://github.com/androidx/androidx) | 1.5.0 | yes |  | Apache-2.0 | [Apache-2.0](../third-party/texts/Apache-2.0.txt) |
| [Coil](https://github.com/coil-kt/coil) | 2.7.0 | yes |  | Apache-2.0 | [Apache-2.0](../third-party/texts/Apache-2.0.txt) |
| [dns-sd-kt](https://github.com/Appstractive/dns-sd-kt) | 1.1.0 | yes | yes | Apache-2.0 | [Apache-2.0](../third-party/texts/Apache-2.0.txt) |
| [Gson](https://github.com/google/gson) | 2.8.9 | yes |  | Apache-2.0 | [Apache-2.0](../third-party/texts/Apache-2.0.txt) |
| [Guava ListenableFuture](https://github.com/google/guava) | 1.0 | yes |  | Apache-2.0 | [Apache-2.0](../third-party/texts/Apache-2.0.txt) |
| [JetBrains Java Annotations](https://github.com/JetBrains/java-annotations) | 23.0.0 | yes |  | Apache-2.0 | [Apache-2.0](../third-party/texts/Apache-2.0.txt) |
| [JSpecify annotations](https://github.com/jspecify/jspecify) | 1.0.0 | yes |  | Apache-2.0 | [Apache-2.0](../third-party/texts/Apache-2.0.txt) |
| [KMP-NativeCoroutines](https://github.com/rickclephas/KMP-NativeCoroutines) | 1.0.6 | yes | yes | MIT | [kmp-nativecoroutines](../third-party/texts/kmp-nativecoroutines.txt) |
| [KMP-ObservableViewModel](https://github.com/rickclephas/KMP-ObservableViewModel) | 1.1.0 | yes | yes | MIT | [kmp-observableviewmodel](../third-party/texts/kmp-observableviewmodel.txt) |
| [Koin](https://github.com/InsertKoinIO/koin) | 4.2.2 | yes | yes | Apache-2.0 | [Apache-2.0](../third-party/texts/Apache-2.0.txt) |
| [Kotlin standard library and Native runtime](https://github.com/JetBrains/kotlin) | 2.4.20 | yes | yes | Apache-2.0 | [Apache-2.0](../third-party/texts/Apache-2.0.txt), [NOTICE-kotlin](../third-party/texts/NOTICE-kotlin.txt) |
| [kotlinx-datetime](https://github.com/Kotlin/kotlinx-datetime) | 0.8.0 | yes | yes | Apache-2.0 | [Apache-2.0](../third-party/texts/Apache-2.0.txt) |
| [kotlinx-io](https://github.com/Kotlin/kotlinx-io) | 0.9.1 | yes | yes | Apache-2.0 | [Apache-2.0](../third-party/texts/Apache-2.0.txt), [NOTICE-kotlinx-io](../third-party/texts/NOTICE-kotlinx-io.txt) |
| [kotlinx.atomicfu](https://github.com/Kotlin/kotlinx-atomicfu) | 0.32.1 |  | yes | Apache-2.0 | [Apache-2.0](../third-party/texts/Apache-2.0.txt), [NOTICE-kotlinx-atomicfu](../third-party/texts/NOTICE-kotlinx-atomicfu.txt) |
| [kotlinx.coroutines](https://github.com/Kotlin/kotlinx.coroutines) | 1.11.0 | yes | yes | Apache-2.0 | [Apache-2.0](../third-party/texts/Apache-2.0.txt), [NOTICE-kotlinx-coroutines](../third-party/texts/NOTICE-kotlinx-coroutines.txt) |
| [kotlinx.serialization](https://github.com/Kotlin/kotlinx.serialization) | 1.11.0 | yes | yes | Apache-2.0 | [Apache-2.0](../third-party/texts/Apache-2.0.txt), [NOTICE-kotlinx-serialization](../third-party/texts/NOTICE-kotlinx-serialization.txt) |
| [KStore](https://github.com/xxfast/KStore) | 1.1.0 | yes | yes | Apache-2.0 | [Apache-2.0](../third-party/texts/Apache-2.0.txt) |
| [Ktor client](https://github.com/ktorio/ktor) | 3.5.1 | yes | yes | Apache-2.0 | [Apache-2.0](../third-party/texts/Apache-2.0.txt) |
| [KVault](https://github.com/Liftric/kvault) | 1.12.0 | yes | yes | MIT | [kvault](../third-party/texts/kvault.txt) |
| [Nuke and NukeUI](https://github.com/kean/Nuke) | 13.2.3 |  | yes | MIT | [nuke](../third-party/texts/nuke.txt) |
| [OkHttp](https://github.com/square/okhttp) | 5.3.2 | yes |  | Apache-2.0 | [Apache-2.0](../third-party/texts/Apache-2.0.txt) |
| [Okio](https://github.com/square/okio) | 3.17.0 | yes |  | Apache-2.0 | [Apache-2.0](../third-party/texts/Apache-2.0.txt) |
| [RxSwift](https://github.com/ReactiveX/RxSwift) | 6.10.2 |  | yes | MIT | [rxswift](../third-party/texts/rxswift.txt) |
| [SLF4J API](https://github.com/qos-ch/slf4j) | 2.0.18 | yes |  | MIT | [slf4j](../third-party/texts/slf4j.txt) |
| [Stately](https://github.com/touchlab/Stately) | 2.1.0 | yes | yes | Apache-2.0 | [Apache-2.0](../third-party/texts/Apache-2.0.txt) |
| [Tink Cryptography API for Android](https://github.com/tink-crypto/tink-java) | 1.8.0 | yes |  | Apache-2.0 | [Apache-2.0](../third-party/texts/Apache-2.0.txt) |
<!-- components:end -->

## Code copied into those components

<!-- embedded:start -->
| Component | Version | Android | iOS | Licence | Texts |
| --- | --- | --- | --- | --- | --- |
| [Apache Harmony](https://github.com/JetBrains/kotlin/tree/v2.4.20/kotlin-native/runtime/src/main/cpp/dtoa) | kotlin 2.4.20 |  | yes | Apache-2.0 | [Apache-2.0](../third-party/texts/Apache-2.0.txt), [NOTICE-apache-harmony](../third-party/texts/NOTICE-apache-harmony.txt) |
| [Boost](https://www.boost.org/) | kotlin 2.4.20 | yes | yes | BSL-1.0 | [BSL-1.0](../third-party/texts/BSL-1.0.txt) |
| [Bounded MPMC queue](https://github.com/JetBrains/kotlin/tree/v2.4.20/kotlin-native/runtime/src/main/cpp/BoundedQueue.hpp) | kotlin 2.4.20 |  | yes | BSD-2-Clause-Views | [vyukov-bounded-queue](../third-party/texts/vyukov-bounded-queue.txt) |
| [curve25519-donna](https://github.com/agl/curve25519-donna) | tink 1.8.0 | yes |  | BSD-3-Clause | [curve25519-donna](../third-party/texts/curve25519-donna.txt) |
| [libbacktrace](https://github.com/ianlancetaylor/libbacktrace) | kotlin 2.4.20 |  | yes | BSD-3-Clause | [libbacktrace](../third-party/texts/libbacktrace.txt) |
| [Protocol Buffers Java Lite](https://github.com/protocolbuffers/protobuf) | 3.19.6, in tink | yes |  | BSD-3-Clause | [protobuf](../third-party/texts/protobuf.txt) |
| [Public Suffix List](https://publicsuffix.org/list/) | okhttp 5.3.2 | yes |  | MPL-2.0 | [MPL-2.0](../third-party/texts/MPL-2.0.txt) |
| [SwiftAsyncDNSResolver](https://github.com/apple/swift-async-dns-resolver) | dns-sd-kt 1.1.0 |  | yes | Apache-2.0 | [Apache-2.0](../third-party/texts/Apache-2.0.txt), [NOTICE-swift-async-dns-resolver](../third-party/texts/NOTICE-swift-async-dns-resolver.txt) |
| [ThreeTen backport](https://github.com/ThreeTen/threetenbp) | kotlin 2.4.20, kotlinx-datetime 0.8.0 | yes | yes | BSD-3-Clause | [threetenbp](../third-party/texts/threetenbp.txt) |
| [Unicode character data](https://www.unicode.org/) | kotlin 2.4.20 |  | yes | LicenseRef-Unicode-UCD | [unicode-kotlin-native](../third-party/texts/unicode-kotlin-native.txt) |
| [Unicode IDNA mapping table](https://www.unicode.org/reports/tr46/) | 15.1.0, in okhttp | yes |  | Unicode-3.0 | [Unicode-3.0](../third-party/texts/Unicode-3.0.txt) |
| [UTF8-CPP](https://github.com/nemtrif/utfcpp) | 2.3.4, in kotlin |  | yes | BSL-1.0 | [BSL-1.0](../third-party/texts/BSL-1.0.txt) |
<!-- embedded:end -->

## Notices for the apps

[`third-party/notices.json`](../third-party/notices.json) is the source of truth for the tables above and for **Profile → About → Open source licences** in both apps. Each build bundles the whole [`third-party/`](../third-party/) folder as it is, so the screen works offline and there is no second copy to update: Android adds it to the assets in `HomePurserAndroid/build.gradle.kts`, and iOS has it as a folder reference in the Xcode project. Shared `licences/ThirdPartyNotices.kt` reads the file.

Each entry in `components`, sorted by name, has:

| Field | Meaning |
| --- | --- |
| `id`, `name`, `version` | Key, display name, and version. For copied code whose own version is unknown, the version is that of the library containing it. |
| `platforms` | `android`, `ios` or both. Each app shows only its own entries. |
| `licence` | SPDX identifier, or `LicenseRef-…` where SPDX has none |
| `copyright` | Line to show above the texts, or `null` if upstream publishes none |
| `url` | Project page |
| `texts` | Files in `third-party/texts/` to show in full, in order. `NOTICE-…` files are upstream notices. |
| `remark` | Optional. Show it when present: the MPL-2.0 entry relies on it. |
| `embeddedIn` | Optional. The `id` of the component that contains this code. |
| `modules`, `swiftPackage` | Exact coordinates, used only for checking |

Texts are unmodified upstream copies, so don't reformat or translate them. The exception is `curve25519-donna.txt`, which leaves out the project description that follows the licence.

## Updating after a dependency change

```bash
./scripts/check-licences.sh
```

The report is checked automatically but updated by hand, because someone has to read the licence of anything new. The command resolves the shipped dependencies without building the apps, then fails if one is missing from `notices.json`, no longer ships, changed version or has a licence nobody has reviewed. It also rewrites the tables here from `notices.json`. CI runs it on every pull request and on `main`.

When it fails:

1. Update the reported entries in `notices.json`, and add any new licence text or NOTICE from the upstream repository at the released version.
2. For a library with code copied into it, check its licence folder, NOTICE file and bundled binaries again. The script asks for this when such a library changes version, but it cannot find newly copied code by itself.
3. Run the command again and commit the result.
