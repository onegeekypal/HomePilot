# HomePilot

A Kotlin Multiplatform Mobile (KMM) application for Home Assistant integration, providing native Android and iOS experiences for smart home control.

## Features

- 🏠 Home Assistant integration via WebSocket API
- 📱 Native Android and iOS applications
- ⚡ Real-time device state updates
- ⭐ Favorite devices management
- 🔐 Secure authentication with Supabase

## Project Structure

- `shared/` - Shared Kotlin Multiplatform code
  - Common business logic
  - Home Assistant API client (REST and WebSocket)
  - ViewModels and data models
- `HomePilotAndroid/` - Android application (Jetpack Compose)
- `HomePilotiOS/` - iOS application (SwiftUI)

## Prerequisites

- JDK 27 for the Gradle runtime (Gradle wrapper 9.8.1)
- Android Studio (latest stable version)
- Xcode 15+ (for iOS development, macOS only)
- Home Assistant instance with access token
- Supabase account and API credentials

Android source and target compatibility remain JVM 23; JDK 27 is the Gradle runtime only.

## Setup

1. Clone the repository:
   ```bash
   git clone https://github.com/onegeekypal/HomePilot.git
   cd HomePilot
   ```

2. Create a `local.properties` file in the root directory with the following properties:
   ```properties
   supabaseKey=your_supabase_api_key
   supabaseUrl=your_supabase_url
   homeAssistantToken=your_home_assistant_token
   ```

3. Build the project:
   ```bash
   ./gradlew build
   ```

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
- **Supabase**: Authentication
- **Home Assistant**: Smart home integration

## License

This project is licensed under the GNU General Public License v3.0 - see the [LICENSE](LICENSE) file for details.
