# Connection Setup & Management UX Research

> Researched and reviewed 2026-11-08. Research and proposed interactions, not a claim that these features exist in HomePurser. Protocol and implementation details: [Home Assistant connection research](HOME_ASSISTANT_CONNECTION_RESEARCH.md).

## What the research shows

- The official Companion app discovers nearby servers, offers manual address entry and uses HA sign-in. Additional-server setup reuses discovery and sign-in, but is not necessarily identical to first-run onboarding: welcome, permissions, device setup and security choices can differ. The security choice is conditional on an unencrypted URL ([Companion setup](https://companion.home-assistant.io/docs/getting_started/); historical [Android multiserver PR](https://github.com/home-assistant/android/pull/3332)). Device registration, sensors and notification prompts should not be copied into HomePurser unless those features exist and need them.
- Companion manages servers in settings; its iOS app also supports configurable gestures for a server list and switching, so it is incorrect to say that iOS requires returning to Settings ([iOS gestures](https://companion.home-assistant.io/docs/integrations/gestures/)). The Android multiserver PR documents the initial implementation, not necessarily the current interface. A gesture can supplement a visible control but should not be its only path.
- One HA instance can have internal and external routes; Companion documents both in its [networking guide](https://companion.home-assistant.io/docs/troubleshooting/networking/). A [specific community discussion](https://community.home-assistant.io/t/multiple-servers-confusion/991025) illustrates confusion between a second route and a second server. This is an example, not evidence of how common that confusion is.
- Companion's HTTP security options restrict when an unencrypted route may be used or allow broader use. Its guidance recommends HTTPS and describes permission and VPN differences across platforms ([connection security](https://companion.home-assistant.io/docs/getting_started/connection-security-level/)). An SSID neither encrypts HTTP nor proves server identity.
- [HKI 7's guide](https://jimz011.github.io/android-hki7/guide/multiple-homes/) describes per-instance credentials, dashboards and settings, alongside combined geofences. [Wrist Assistant's guide](https://docs.wrist-assistant.com/features/multiple-home-assistants/) describes a visible switcher for multiple homes and a save/discard/cancel prompt for unsaved edits. These are product examples, not usability-study results or evidence that HomePurser should duplicate all their features.

## Design direction

**Audience and job:** a person controlling their own home, a second property, or a family member's HA instance needs to know *which home and account* an action will affect, whether it is currently reachable, and how to recover safely. The everyday dashboard remains the main destination; connection settings should support it, not become another dashboard.

- Use the existing platform-native HomePurser visual language: calm surfaces and system typography, with color reserved for meaningful state. Do not introduce a separate marketing palette or decorative cards for every field.
- Prefer the human label “Home” or “Cabin” with an account name; use “Home Assistant server” and the address as supporting detail. Avoid implying that every server is literally the user's home.
- Show live status with **text and icon**, not color alone. Selection, sign-in and connectivity are distinct facts.
- Use the same core discovery and sign-in journey for the first or an additional connection, with conditional steps only when relevant. Do not silently replace the current connection during an unfinished add flow.
- Make switching visible and accessible; a gesture is optional. Always preserve the user's awareness of the target for device commands.

### State vocabulary

Selection and network state are independent. Proposed labels:

| Fact | User-facing examples | Meaning |
| --- | --- | --- |
| Selection | “Current”, “Switch to Cabin” | Which connection the UI will use; not a connectivity claim. |
| Authentication | “Signed in as Alex”, “Sign-in needed”, “Not set up” | Whether a usable grant is saved, not proof of live reachability. |
| Live status | “Connected”, “Connecting”, “Offline”, “Connection blocked”, “Not checked” | Current transport state. With one active session, an inactive connection is **not checked**, not automatically connected. |

Show a last-checked time only if it is known and label it as historical. If the selected server is offline, retain its identity and offer a meaningful action instead of implying another home was selected.

## Proposed setup flow

1. **Find Home Assistant.** Show discovered results with name and address; retain “Enter address manually” while scanning and after no results. Explain local-network permission when needed; allow manual entry if discovery is denied or unavailable.
2. **Check the address.** Validate format and scheme, show the destination, and prefer HTTPS with valid certificates. If a user selects HTTP, explain before login that credentials and commands can be read by others on the network. Offer a safer route or explicit, policy-governed continuation; never silently downgrade or bypass certificate errors.
3. **Sign in securely.** Open the system authentication experience with S256 PKCE and a validated return-to-app callback; Home Assistant owns credential and MFA entry. Provide Cancel and a recovery path for a missing/invalid callback. Existing embedded WebViews are not the proposed implementation ([HA auth](https://developers.home-assistant.io/docs/auth_api/); [RFC 8252](https://www.rfc-editor.org/rfc/rfc8252)).
4. **Confirm the connection.** Show the server and authenticated account when known, allow a local display name, then clearly state whether the connection was added and whether it is current. If server identity or account cannot be established, do not fabricate a successful identity.
5. **Optional network configuration.** Only if supported and needed, explain that a local and remote address can be two routes to one server. Treat a changed address as untrusted until a defined verification or fresh sign-in succeeds. A Wi-Fi name is a routing signal, not server authentication. If HTTP policy depends on network detection, explain permission denial, VPN/platform constraints and what will be blocked; do not request background location simply because Companion does.

### Recovery copy examples

| Situation | Message and action |
| --- | --- |
| Discovery unavailable | “Couldn't search your local network. Enter your Home Assistant address instead.” **Enter address** |
| Unreachable | “Can't reach Home. Check the address or your network.” **Try again** / **Connection settings** |
| Certificate error | “Can't verify this server's certificate. No credentials were sent.” **Review address** / **Learn more**; make the no-credentials claim only if the implementation guarantees it. |
| Sign-in expired or revoked | “Sign in again to connect to Home.” **Sign in** |
| Transient refresh failure | “Home is offline. We'll keep your sign-in and try again.” **Try again**; only promise a retry if implemented. |
| HTTP blocked by policy | “This address isn't encrypted and can't be used on this network.” **Use a secure address** / **Connection settings** |
| Canceled or duplicate setup | Return to the previous connection unchanged; explain the duplicate and let the user cancel, add a different account or review an existing entry. |

## Proposed management and switching

### Profile entry and connection list

The current profile entry leads to **Connections**. A compact list identifies the current connection and account, with a live status only when known:

```text
Connections                          Add

Home                         Current
Alex · Connected
homeassistant.local:8123       Manage

Cabin
Sam · Not checked
cabin.example                  Switch
```

Selecting **Manage** opens the connection's details; **Switch** selects the other connection. When only one active session is supported, switching tears down or pauses the previous live session, clears/isolates old screen state, and starts the selected session. If the new server cannot be reached, show the selected connection as offline with retry; do not report success solely because it was selected. During the transition, disable actions whose target cannot be verified and discard late results from the old session.

### Visible switcher

Show a compact current-connection selector in the main navigation when more than one saved connection can be selected. Expose the same action from Connections; don't rely on a hidden gesture. Before switching with unsaved edits, offer **Save and switch**, **Discard and switch**, or **Cancel**, and stay on the current connection if save fails. Move accessibility focus to the resulting context and announce the current connection and relevant error.

### Connection details and destructive actions

```text
Home
Signed in as Alex · Connected

Connection name                    Home
Home Assistant address              https://…
Local address                      Not configured
Connection security                Secure connection

Reconnect
Sign out of Home
Remove Home from this device
```

These are proposed actions, not existing functionality:

- **Reconnect** retries transport using retained credentials; it does not imply a new login. If the grant is invalid, offer **Sign in** instead.
- **Pause connection**, if offered, stops transport but retains the entry and credentials; resuming can be silent. Define whether any background work is also paused.
- **Sign out** removes local credentials and requires sign-in to use the connection again. Offer best-effort server revocation and accurately report when it could not be reached. It is not a global HA/browser sign-out.
- **Remove** removes the saved entry and local credentials. Confirmation must say whether dashboards, preferences and cached data remain or are deleted; instance-shared data must not be destroyed while another connection uses it. If server revocation fails offline, explain the remaining grant and link to HA account security. Removing the current or last connection needs a defined safe fallback and must stop or retarget background actions explicitly.

Changing an address is not simply editing text: display old and new destinations, establish endpoint trust and same-instance identity through a defined mechanism, and require fresh authentication if that cannot be established. Never forward a saved token to a newly edited or redirected endpoint by default. Save atomically with a rollback path, and never expose token values in connection-list storage, logs or UI.

## Implementation considerations

HomePurser already has discovery, a single-session repository, secret-backed credentials, a profile entry and instance-keyed dashboards. The existing OAuth WebViews and one-slot credential store are **not** a production-ready multi-connection solution. A proposed connection record needs separate app-generated connection ID, instance identity, user identity, display name, endpoint references and non-secret status; credentials remain in platform-backed secret storage.

For a first multi-connection release, **one active session at a time** can retain the repository as the active connection owner. Simultaneous connections and combined dashboards are separate, larger features. Dashboard storage is instance-keyed and agenda cache entries already have server IDs, but profile, favourites, agenda preferences and account-sensitive caches need individual scoping decisions. Two users of the same instance must not collide merely because their instance ID matches.

HomePurser is unreleased: previous development sessions and dashboard formats are not imported. See [current-format policy](CURRENT_FORMAT_POLICY.md). Scope background actions to the intended connection even if per-connection notification and widget settings are deferred. During switching or removal, cancel or fence in-flight operations and prevent commands against stale targets. Do not promise deletion of server-side devices, entities or data when only local app data is removed.

### Suggested initial scope

- Secure single-connection authentication, transport and recovery first.
- Connection list, visible switcher, add/sign-in, reconnect, sign-out and remove with explicit effects; support both multiple instances and multiple accounts on one instance if advertised.
- Address repair with explicit trust requirements; internal/external automatic routing and HTTP network detection can be separately scoped rather than assumed.
- Accessible errors and account isolation. Defer simultaneous dashboards, sensor or notification controls and widgets unless they are explicitly designed; any existing background behavior must remain safely targeted.

## Acceptance checks for the UX

- Exercise first setup, additional server and second account on the same instance; discovery denied, no results, malformed address, canceled login and callback failure.
- Exercise offline, expired/revoked authorization, transient failure, TLS failure, HTTP blocked by policy, unknown network and permission denial. No silent downgrade or unsafe credential forwarding.
- Verify selected vs signed-in vs live status, switching while offline, stale results and same entity IDs across homes, unsaved edits, removal of current/last connection, offline revocation, and unsupported development formats remaining unchanged.
- Verify screen-reader labels and focus, keyboard/switch access where supported, dynamic text, contrast and non-color state cues; announce asynchronous changes without repeated noise ([WCAG use of color](https://www.w3.org/WAI/WCAG22/Understanding/use-of-color.html)). Validate copy and information architecture with users; the sources above are examples, not a substitute for usability testing.
