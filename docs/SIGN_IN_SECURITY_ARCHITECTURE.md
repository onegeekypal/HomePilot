# Sign-in and security architecture

## Ownership

Android uses Jetpack Compose and iOS uses SwiftUI. Both call the shared Kotlin
`AuthViewModel`, which owns authorization UI state. `HomeAssistantRepository` is
the single active connection owner: it restores saved sign-ins, creates the
REST/WebSocket client, and exposes connection-scoped observable data.

`RuntimeConnectionStore` serializes catalog/grant mutations. `ConnectionStore`
persists a non-secret catalog and a mutation journal, while
`ConnectionCredentialStore` stores credential envelopes through platform-backed
secret storage. A connection has an opaque app-generated ID, an account identity,
one grant, and one or more explicitly approved local/remote addresses. Only one
connection/address is active at a time.

## Authorization flow

1. The user discovers or enters a server. Scheme-less setup prefers HTTPS.
   HTTP requires a warning and approval for the exact destination before sign-in.
2. `HAOAuthRepository` fetches authorization metadata and requires advertised
   S256 PKCE and authorization-code support. Authorization/token endpoints must
   use the selected origin and the supported HA paths. No legacy fallback occurs.
3. `OAuthTransactionCoordinator` generates fresh cryptographic state and a PKCE
   verifier. The browser receives the S256 challenge, not the verifier. The
   callback path is specific to the selected server origin.
4. Android opens a system browser/Custom Tab; iOS uses
   `ASWebAuthenticationSession`. An owned HTTPS callback domain and the platform
   association files must be provisioned separately.
5. Shared code validates the exact callback URL, state, expiry, unique query
   parameters, code/error shape, and any supplied issuer. It consumes a matching
   transaction once. State and verifier are memory-only; process death requires
   a fresh sign-in.
6. The code and verifier are exchanged at the validated token endpoint. A
   temporary authenticated client probes the account. The user confirms the
   account before the new grant is committed and activated.

## Stored credentials and isolation

- Tokens are not stored in the catalog, journal, or authorization UI state.
  Credential envelopes are bound to connection ID, grant epoch, and revision.
- Android uses KVault-backed encrypted preferences/Keystore. Backup and transfer
  rules exclude app data, including encrypted credential blobs.
- iOS uses a dedicated generic-password Keychain service and exact account keys,
  with non-synchronizing `WhenUnlockedThisDeviceOnly` items.
- Storage unavailability is distinct from missing credentials. Journals preserve
  pending protected-secret deletion and block conflicting mutations.
- Profile, agenda, and dashboard data are connection-scoped. Activation
  generations guard against late results being applied to another active session.
  This is application isolation, not a separate OS sandbox for every account.

## Transport and refresh

HTTPS routes use HTTPS/WSS; explicitly consented HTTP routes use HTTP/WS.
The app does not silently downgrade TLS or follow OAuth/runtime HTTP redirects.
Adding an address requires approval to send the existing grant there and an
account probe; the probe is not proof against a malicious destination that has
already received the token. Only approve addresses you control or trust.

Refresh requests use the original client ID. Concurrent callers share a flight
for a connection/grant epoch/revision, and cancelling a runtime waiter does not
cancel that flight. Refresh requests have an eight-second deadline. Grant
replacement uses compare-and-set, so a stale refresh
cannot overwrite a newer authorization or restore a removed grant.
Transient/protocol failures retain credentials; a validated `invalid_grant`
invalidates only the matching grant revision.

## Sign-out and remote cleanup

Sign-out/removal atomically closes the old grant epoch to new refreshes, captures
the latest stored grant, and commits local deletion. The active runtime is stopped
and cache cleanup is attempted before waiting for remote work. Removal also drops
the saved connection entry; sign-out retains its addresses for later sign-in.

Application-owned cleanup revokes the captured token and distinct tokens returned
by already-registered refreshes. A response arriving after local deletion cannot
restore the grant. The foreground waits at most three seconds; a later response
still receives a bounded revocation attempt while the application scope survives.
Only settled work with acknowledged cleanup can produce the acknowledgement
message. A failed/lost refresh response leaves revocation unconfirmed.

If durable deletion fails, the old epoch remains blocked in memory and the runtime
is paused. The user must retry local sign-out; that in-memory guard is not a claim
that credentials were durably removed across process restart.

## Private-cache cleanup

`ConnectionPrivateCaches` owns production profile/agenda cache access and a
separate atomic `connections/cache-cleanup.json` document in app files. It stores
only validated connection IDs. Sign-out must persist and verify the intent before
grant/catalog removal; failure leaves credentials/catalog intact and pauses the
runtime rather than claiming local removal.

Pending IDs cannot hydrate or write either cache. Unreadable/invalid intent storage
also blocks cache access. Cache IO/deletion is serialized by the coordinator, and
ViewModels acquire the repository's activation-generation guard before cache IO
and cached-state publication. A write already in progress finishes before
sign-out can prepare/delete; a late old-owner write is rejected even after
reauthentication to the same connection.

Cleanup attempts both cache deletions and acknowledges the intent only after
verified deletion and a verified journal update. Missing files are successful
no-ops; unavailable roots and failed deletions retain the intent. Startup and
explicit retry use journal IDs, not the remaining catalog, so removal and restart
do not lose the cleanup target. Both platforms show a separate cached-data warning
and retry action, including an empty connection list. Layouts and settings remain.

## Limits

HTTP deliberately permits plaintext tokens, data, and commands; consent cannot
make it cryptographically secure. Metadata advertisement is a capability check,
not an independent audit of a server's PKCE enforcement. A compromised device,
trusted destination, or authorization server is outside the protection supplied
by PKCE and platform secret storage.

Remote revocation is best effort. A lost refresh response can leave the app unable
to learn a rotated token, and a successful revocation response is only a server
acknowledgement, not independent proof that every related server session ended.
Use Home Assistant's Profile → Security when revocation cannot be confirmed.

Real Keychain lock/reinstall behavior, Android permissions and backup/transfer,
verified callback associations, and local/remote HA interoperability require
signed-device validation. Source tests do not establish those platform properties.

## Private-cache cleanup validation

The final cache-cleanup gate passed with JDK 27 and Xcode 27.2 (CI selects 27.1),
using the environment in the command example below:

```bash
./gradlew :shared:ktlintCheck :HomePurserAndroid:ktlintCheck :HomePurserAndroid:lintDebug --continue --no-daemon
./gradlew :shared:compileKotlinMetadata :HomePurserAndroid:assembleDebug --continue --no-daemon
xcodebuild -quiet -project HomePurseriOS/HomePurseriOS.xcodeproj \
  -scheme "HomePurser Debug" -configuration Debug -sdk iphonesimulator \
  -destination 'generic/platform=iOS Simulator' \
  -derivedDataPath /private/tmp/homepurser-cache-cleanup-validation \
  ARCHS=arm64 build CODE_SIGNING_ALLOWED=NO
./gradlew :shared:check :HomePurserAndroid:testDebugUnitTest :shared:iosSimulatorArm64Test --continue --no-daemon
```

Production compilation and the Android app's three unit tests passed. After
test-only visibility/interop fixes, affected checks were rerun without rebuilding
unchanged applications:

```bash
./gradlew :shared:ktlintCheck :HomePurserAndroid:ktlintCheck :HomePurserAndroid:lintDebug --continue --no-daemon
./gradlew :shared:check :shared:iosSimulatorArm64Test --continue --no-daemon
```

Both final commands exited 0. XML reports verify 212 shared Android-host tests
(36 files), 215 iOS simulator tests (37 files), and 3 Android app tests (1 file):
430 executions, zero failures/errors/skips. Each shared platform ran 11 new
cleanup-coordinator cases and one real temporary-file deletion case. Report
directories are the same as those listed below.

The initially failing Android compilation succeeded on regular retry; no
`-Pkotlin.incremental=false`, `--no-build-cache`, broad cleanup, rule suppression,
or tool-version changes were needed. Existing compiler warnings remain. Physical
device protection/permissions and real UI interaction were not exercised.
Wrapper validation, artifact upload, and result publication remain CI-only.

## Historical validation of the previous refresh/sign-out repair

The final local gate used JDK 27, Xcode 27.2 (CI selects 27.1), the installed
Android SDK, and a writable temporary Gradle home. Commands:

```bash
export JAVA_HOME="$(/usr/libexec/java_home -v 27)"
export GRADLE_USER_HOME=/private/tmp/homepurser-gradle
export ANDROID_HOME="$HOME/Library/Android/sdk"
export DEVELOPER_DIR=/Applications/Xcode.app/Contents/Developer

./gradlew :shared:ktlintCheck :HomePurserAndroid:ktlintCheck :HomePurserAndroid:lintDebug --continue --no-daemon
./gradlew :shared:compileKotlinMetadata :HomePurserAndroid:assembleDebug --continue --no-daemon
xcodebuild -quiet -project HomePurseriOS/HomePurseriOS.xcodeproj \
  -scheme "HomePurser Debug" -configuration Debug -sdk iphonesimulator \
  -destination 'generic/platform=iOS Simulator' \
  -derivedDataPath /private/tmp/homepurser-signout-refresh-validation \
  ARCHS=arm64 build CODE_SIGNING_ALLOWED=NO
./gradlew :shared:check :HomePurserAndroid:testDebugUnitTest :shared:iosSimulatorArm64Test --continue --no-daemon
```

Lint, Android assembly, and the iOS simulator build passed. The metadata task was
`SKIPPED`, not a separate successful metadata compilation; Android and both iOS
platform Kotlin compilations succeeded. Existing compiler warnings remain.

A test-fixture correction only changed `GrantRefreshFlightsTest` to use supervised
deferred failures, matching the application's scope. After formatting/review, only
affected shared checks were repeated:

```bash
./gradlew :shared:ktlintCheck --no-daemon
./gradlew :shared:check :shared:iosSimulatorArm64Test --continue --no-daemon
```

Both commands exited 0. XML reports contain 200 shared Android-host tests
(`shared/build/test-results/testAndroidHostTest/`, 34 XML files), 203 iOS simulator
tests (`shared/build/test-results/iosSimulatorArm64Test/`, 35 XML files), and
3 Android app tests (`HomePurserAndroid/build/test-results/testDebugUnitTest/`,
1 XML file), with zero failures, errors, or skipped cases. The ten sign-out race
cases and five refresh-flight cases pass on both shared test platforms.

GitHub wrapper validation, report uploads, and test-result publication are CI-only
and were not run locally. No signed physical-device or live-server checks were run.
These results precede the private-cache cleanup changes described above.
