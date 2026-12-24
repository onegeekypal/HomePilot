# Unofficial Home Assistant Client

**Early work in progress.**

Unofficial Home Assistant Client is a native Android and iOS app for controlling a [Home Assistant](https://www.home-assistant.io/) home. It builds a dashboard from the areas and devices you already have, and puts your calendars and to-do lists next to it.

It is for people who run Home Assistant and want a phone and tablet app that works well before they customise anything.

> **This is an unofficial client.** It is an independent project, not affiliated with or endorsed by the Home Assistant project.

**This is a personal project.** [onegeekypal](https://github.com/onegeekypal) builds it in their spare time, first of all for their own use. You are welcome to use it, fork it and suggest changes, but there is no promise of support, replies or merged contributions. See [Contributing](CONTRIBUTING.md#what-to-expect).

There is no App Store, Google Play or other packaged release yet, so for now you have to [build it yourself](#build-from-source).

## What it does

| Feature | Android | iOS |
| --- | --- | --- |
| Dashboard generated from Home Assistant areas and devices, with a page per room and per category | Yes | Yes |
| Reorder, resize, add, remove and pin widgets in place; build custom dashboards | Yes | Yes |
| Agenda with Home Assistant calendars and to-do lists, readable offline from the last sync | Yes | Yes |
| The device's own calendars shown in the Agenda (read-only) | Yes | Yes |
| Server discovery on the local network, or manual address entry | Yes | Yes |
| Sign-in through Home Assistant's own login page (OAuth with PKCE) | Yes | Yes |
| Browse areas, devices and entities (Registries) | Planned | Yes |
| Messages | Planned | Planned |

## Screenshots

Not available yet: the interface is being restyled, and screenshots will be added when that settles. Until then, a debug build can show the dashboard on a built-in sample home, without a Home Assistant server. See [Try it without a server](#try-it-without-a-server).

## Supported platforms

| Platform | Minimum version | Devices |
| --- | --- | --- |
| Android | Android 11 (API 30) | Phones and tablets |
| iOS and iPadOS | 27.0 | iPhone and iPad |

## Use it with your home

You need a running Home Assistant server that your device can reach, and a build with sign-in configured.

Sign-in is **disabled in a default build**. Home Assistant sends the login result back to a web address that belongs to the app, and this repository does not supply one. To sign in to a real server, follow [Configure sign-in](#configure-sign-in) first.

Then open the app, pick your server from the discovered list or enter its address, and log in on the Home Assistant page that opens. The app keeps the session in the platform's secure storage and never sees your password.

## Build from source

### Requirements

| Tool | Version | Needed for |
| --- | --- | --- |
| JDK | 17 or later, found by `java -version` | Everything. Gradle downloads the JDK 25 it runs on by itself. |
| Android SDK | Platform 37 | Both apps, because the shared module also targets Android. The latest stable Android Studio installs it. |
| Xcode | 27 or later, on an Apple silicon Mac | iOS only |

No Home Assistant token, API key or Firebase file is needed to build.

### Get the code

```bash
git clone https://github.com/onegeekypal/unofficial-ha-client.git
cd unofficial-ha-client
```

Tell Gradle where the Android SDK is. Android Studio does this when you open the project. Without it, set `ANDROID_HOME`, or create `local.properties` in the repository root with one line:

```properties
sdk.dir=/path/to/Android/sdk
```

`local.properties` is ignored by Git. Don't put tokens in it.

### Android

Build the debug app, or install it on a connected device or running emulator:

```bash
./gradlew :HomePilotAndroid:assembleDebug
```

```bash
./gradlew :HomePilotAndroid:installDebug
```

In Android Studio, run the `HomePilotAndroid` configuration.

The debug build installs as `com.example.homepilot.debug`, beside a release build. The application ID in the repository is a placeholder; [Android OAuth setup](docs/ANDROID_OAUTH_SETUP.md) shows how to set your own.

### iOS

Open `HomePilotiOS/HomePilotiOS.xcodeproj` in Xcode, choose the **HomePilot Debug** scheme and an iPhone or iPad simulator, and run. Xcode builds the shared Kotlin framework through Gradle first, so the first build takes longer.

To check that it compiles from the command line:

```bash
xcodebuild -quiet -project HomePilotiOS/HomePilotiOS.xcodeproj -scheme "HomePilot Debug" \
  -configuration Debug -sdk iphonesimulator -destination 'generic/platform=iOS Simulator' \
  ARCHS=arm64 -derivedDataPath build/ios-derived build CODE_SIGNING_ALLOWED=NO
```

The scheme menu next to the Run button has three entries:

| Scheme | What it does | What it needs |
| --- | --- | --- |
| **HomePilot Debug** | Everyday development. Leaves out Associated Domains. | Any Apple account, including a free one |
| **HomePilot Release** | The full setup for TestFlight and the App Store, with Associated Domains. | A paid Apple Developer membership and a domain you own, to run on a device or archive. The simulator needs neither. |
| **HomePilot Tests** | Runs the UI tests on a Debug build. | A simulator |

#### Running on your own iPhone or iPad

Copy [Local.xcconfig.example](HomePilotiOS/Local.xcconfig.example) to `HomePilotiOS/Local.xcconfig` if you don't already have a local file:

```bash
cp -n HomePilotiOS/Local.xcconfig.example HomePilotiOS/Local.xcconfig
```

Uncomment `DEVELOPMENT_TEAM`, replace `YOURTEAMID` with your team ID, and run **HomePilot Debug**. A free Apple account (Personal Team) works because this scheme does not use Associated Domains. The simulator does not need a team. Git ignores `Local.xcconfig`.

### Try it without a server

Debug builds include a sample home with made-up devices. It never connects to Home Assistant.

- **Android:** install the debug build, then run:

  ```bash
  adb shell am start -n com.example.homepilot.debug/pl.onegeekypal.homepilot.android.DashboardPagesPreviewActivity
  ```

- **iOS:** in Xcode, edit the scheme and add `-pages-ui-test` under Run > Arguments Passed On Launch.

### Configure sign-in

You supply these values yourself. Keep them out of commits.

| Platform | What to supply | Where | Guide |
| --- | --- | --- | --- |
| Android | An HTTPS host you own, as `homepilotOAuthCallbackHost` and `homepilotOAuthClientId` | `local.properties`, ignored by Git, or `-P` options | [Android OAuth setup](docs/ANDROID_OAUTH_SETUP.md) |
| iOS, HomePilot Debug | `HOMEPILOT_OAUTH_CLIENT_ID`, the public HTTPS address of the client page. Set `HOMEPILOT_DEBUG_URL_SCHEME` if the page declares a different scheme from the default. | `HomePilotiOS/Local.xcconfig`, ignored by Git | [Sign-in in Debug](HomePilotiOS/OAUTH_DEPLOYMENT.md#sign-in-in-debug) |
| iOS, HomePilot Release | `HOMEPILOT_OAUTH_DOMAIN`, `HOMEPILOT_OAUTH_CALLBACK_BASE` and `HOMEPILOT_OAUTH_CLIENT_ID` | `HomePilotiOS/Local.xcconfig`, ignored by Git | [Release](HomePilotiOS/OAUTH_DEPLOYMENT.md#release) |

Until you do, the apps build and open, but sign-in says it isn't set up.

## How it is built

Kotlin Multiplatform holds everything both apps share. Each app has its own native interface.

- `shared/`: Home Assistant REST and WebSocket clients (Ktor), sign-in, storage and ViewModels
- `HomePilotAndroid/`: Android interface in Jetpack Compose
- `HomePilotiOS/`: iOS interface in SwiftUI

Where to read more:

- [Project knowledge](docs/PROJECT_KNOWLEDGE.md): architecture, data flow and feature ownership. Start here.
- [Dashboard architecture](docs/DASHBOARD_ARCHITECTURE.md)
- [Sign-in and security architecture](docs/SIGN_IN_SECURITY_ARCHITECTURE.md)
- [Design system](DESIGN.md#design-system)
- [Tests and checks](docs/TESTING.md)

## Contributing and support

- [CONTRIBUTING.md](CONTRIBUTING.md): what to expect, and how to propose a change
- [Issues](https://github.com/onegeekypal/unofficial-ha-client/issues): bugs and ideas, with no guaranteed reply
- [SECURITY.md](SECURITY.md): report a vulnerability privately, not in an issue
- [CODE_OF_CONDUCT.md](CODE_OF_CONDUCT.md)

## Licence

The code is licensed under the [Apache License 2.0](LICENSE), with attribution in [NOTICE](NOTICE).

- **Name, logo and app icon:** the licence grants no trademark rights to these. Forks must use their own name and icon. See [Licensing](docs/LICENSING.md#names-logo-and-app-icon).
- **Third-party components:** these keep their own licences, listed in [Third-party licences](docs/THIRD_PARTY_LICENSES.md).

Home Assistant is a trademark of its owner.
