---
name: ios-run
description: Build HomePurser for the iOS Simulator and launch it so a screen can be checked visually. Only when the user asks.
disable-model-invocation: true
argument-hint: "[simulator name] [screen or flow to check]"
---

Build and launch the iOS app in the Simulator. `$ARGUMENTS` may name a simulator (default: **iPhone 18 Pro**) and what to look at.

1. If the iOS Simulator tool (`mcp__Claude_Code_iOS_Simulator__control`) is available, call `attach` first so the user can watch while it builds.
2. Build for that simulator from the repo root:

   ```bash
   xcodebuild -quiet -project HomePurseriOS/HomePurseriOS.xcodeproj -scheme "HomePurser Debug" \
     -configuration Debug -destination 'platform=iOS Simulator,name=<simulator>' \
     -derivedDataPath build/ios-derived build CODE_SIGNING_ALLOWED=NO
   ```

3. Launch `build/ios-derived/Build/Products/Debug-iphonesimulator/HomePurser.app` with the Simulator tool's `launch` (or `xcrun simctl install` + `xcrun simctl launch` when the tool isn't available).
4. If the user named a screen or flow, navigate there and take a screenshot. A real Home Assistant server and sign-in are needed past the discovery screen. Never type credentials; ask the user to sign in in the Simulator.
5. Report what you saw. If the build fails, show the first Swift/Kotlin errors and stop.
