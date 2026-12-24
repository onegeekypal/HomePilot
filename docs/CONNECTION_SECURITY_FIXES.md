# Connection security repairs

## Implemented scope

- iOS credentials use native Keychain operations scoped to
  `pl.onegeekypal.homepurser.connections`, generic-password class and exact account.
  They are non-synchronizing and `WhenUnlockedThisDeviceOnly`. Reinstall cleanup
  clears only that service; missing items are successful no-ops. Unavailable
  storage is a distinct result, never an empty credential. Initialization is lazy
  and retryable, not a throwing DI constructor.
- The new service does not import or delete old default-service credentials.
  This unreleased app's previous development namespace requires explicit
  reauthorization/reset; obsolete server sessions can be revoked in HA Security.
- Connection file/secret operations run on an IO dispatcher. Failed deletion or
  verification retains the journal on both commit and rollback. Pending cleanup
  survives restart, blocks conflicting mutations, and is displayed with Retry in
  both connection-management UIs, including an empty list.
- Authorization distinguishes its deadlines from outer cancellation. Issued but
  uncommitted credentials get bounded cleanup even when the parent job is cancelled.
  Ownership transfer is protected across local commit; uncertain catalog writes
  are reconciled or fail closed without revoking a potentially active grant.
- Successful reauthorization captures the superseded refresh token before
  replacement, then revokes only that token using an approved address (preferring
  HTTPS). Identical refresh tokens are not revoked. Failed revocation gives a
  warning, not a retryable failure of the saved new sign-in. No remote-revocation
  retry credentials are persisted.
- Sign-out/removal commits local deletion, closes the active runtime and attempts
  profile/agenda cache cleanup before remote revocation. A remote deadline cannot
  bypass local cleanup. Messages distinguish logical removal, pending protected
  deletion, cache deletion failure, and acknowledged/unconfirmed remote revocation.
- Profile/agenda content caches have a separate durable cleanup-intent document,
  verified before grant/catalog removal. A shared coordinator serializes deletion
  with owner-guarded cache IO, blocks pending/unavailable cache hydration and writes,
  and retains failed deletion/acknowledgement for startup or explicit retry even
  after catalog removal. Missing files are no-ops; deletion failure or missing
  storage roots cannot report successful cleanup. Both UIs expose a distinct
  cached-data cleanup warning/retry. Layouts and existing preferences are retained.
- Sign-out/removal closes refresh registration for the old grant epoch and captures
  the latest credential atomically with local deletion. Registered refreshes are
  not cancelled: application-owned cleanup observes their returned refresh tokens,
  including failed persistence and responses arriving after the foreground deadline.
  The foreground waits at most three seconds for remote cleanup; late cleanup has
  bounded individual revocation attempts and cannot overwrite a newer sign-in's
  notice. A lost/failed refresh response keeps remote revocation unconfirmed even
  when the old token's revocation was acknowledged. Closed epochs cannot reactivate
  or accept late refresh writes; fresh authorization epochs remain independent.
  A failed durable local deletion pauses the runtime and keeps the epoch closed
  in memory for retry, but can leave the saved grant on disk across process restart.
  Unreturned tokens and app termination remain limits of best-effort remote cleanup.
- Android API 37+ declares and requests `ACCESS_LOCAL_NETWORK`. A single Activity
  permission gate precedes the network-owning UI/restore/discovery. Denial retains
  saved sign-ins and offers explicit retry/settings; resume rechecks permission.
  Revocation pauses the runtime without sign-out. Older Android never requests it.
  This deliberately conservative gate covers all saved addresses, since even an
  HTTPS hostname can resolve locally; it is not inferred from HTTP versus HTTPS.
- Scheme-less manual setup prefers HTTPS on both platforms. Explicit HTTP remains
  supported with exact-address consent, one grant across approved addresses and no
  silent TLS downgrade. Arbitrary user hosts require Android cleartext support;
  application credential-destination policy remains the enforcement boundary.
- Android excludes app data from cloud backup and device transfer in both backup
  rule formats, including encrypted preferences, catalog/journal/temp files and
  private caches. This also means local layouts/settings are not automatically
  transferred; there is no secret-blob restoration without its Keystore key.
- Shared diagnostic output contains allowlisted module/event codes only, never
  arbitrary messages, identifiers, payloads or exception text, even in debug.
  Debug output is gated by the application/native debug build flag. Swift logging
  of names, discovery addresses and errors has been removed or made payload-free.

## Validation and release gates

Regression coverage includes Keychain status/initialization with an injected native
driver, deletion journals, ambiguous writes, superseded grants, remote timeout with
local cleanup, authorization timeout/cancellation/commit ownership, diagnostic
sentinels, sign-out/rotating-refresh interleavings and Android permission policy. The final lint/build/test commands are listed in
`CLAUDE.md` and `docs/TESTING.md`.

Signed physical-device checks remain necessary for real Keychain access/lock state,
fresh install and reinstall, permission deny/retry/settings/resume on Android 17,
backup/restore and device transfer, App/Universal Links, and real local/remote HA
servers. Fake-driver and policy tests do not establish these platform behaviors.
