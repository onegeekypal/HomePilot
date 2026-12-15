# HomePilot

A Kotlin Multiplatform Mobile (KMM) application for Home Assistant integration, providing native Android and iOS experiences for smart home control.

## Features

- 🏠 Home Assistant integration via WebSocket API
- 📱 Native Android and iOS applications
- ⚡ Real-time device state updates
- ⭐ Favorite devices management
- 🔐 Secure sign-in with Home Assistant OAuth (PKCE)

## Project Structure

- `shared/` - Shared Kotlin Multiplatform code
  - Common business logic
  - Home Assistant API client (REST and WebSocket)
  - ViewModels and data models
- `HomePilotAndroid/` - Android application (Jetpack Compose)
- `HomePilotiOS/` - iOS application (SwiftUI)

## Prerequisites

- JDK 17+ to launch Gradle (the wrapper provisions JDK 25 for its daemon)
- Android Studio (latest stable version)
- Xcode 27+ (for iOS development, macOS only)
- A Home Assistant instance (sign-in uses Home Assistant OAuth in the app)

Android source and target compatibility remain JVM 23.

## Setup

1. Clone the repository:
   ```bash
   git clone https://github.com/onegeekypal/HomePilot.git
   cd HomePilot
   ```

2. Make sure `local.properties` points at your Android SDK (`sdk.dir=...`); Android Studio creates it. No tokens go in this file.

3. Build the Android app:
   ```bash
   ./gradlew :HomePilotAndroid:assembleDebug
   ```

   For OAuth sign-in setup see `docs/ANDROID_OAUTH_SETUP.md` (Android) and `HomePilotiOS/OAUTH_DEPLOYMENT.md` (iOS).

## Running the Applications

### Android
```bash
./gradlew :HomePilotAndroid:installDebug
```
Or open the project in Android Studio and run the `HomePilotAndroid` configuration.

### iOS
Open `HomePilotiOS/HomePilotiOS.xcodeproj` in Xcode and run on simulator or device.

## Configuration

Configure the Home Assistant instance from the app's discovery and sign-in flow. Session credentials are restored automatically on later launches.

## Tech Stack

- **Kotlin Multiplatform**: Shared business logic across platforms
- **Jetpack Compose**: Modern Android UI
- **SwiftUI**: Native iOS UI
- **Ktor**: HTTP and WebSocket client
- **Kotlinx Serialization**: JSON serialization
- **Home Assistant**: Smart home integration

## License

Home Pilot is licensed under the [Apache License 2.0](LICENSE). See [NOTICE](NOTICE) for attribution and trademark notes, and [docs/LICENSING.md](docs/LICENSING.md) for third-party licences.

Versions published before the licence change remain available under the GNU General Public License v3.0.
