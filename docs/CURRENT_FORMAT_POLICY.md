# Current-only compatibility policy

HomePurser is unreleased. It does not import previous development credentials,
dashboard schemas, or account-unscoped preferences. This policy supersedes the
migration proposals in earlier research and dashboard design notes.

## Authentication and connections

- Native browser authorization with S256 PKCE is the only sign-in path.
- The selected Home Assistant endpoint must advertise authorization-code and
  S256 support through `/.well-known/oauth-authorization-server`. Unsupported
  servers get upgrade guidance; there is no non-PKCE retry. The verified baseline
  is Home Assistant 2026.11.x; capability checks, not a guessed version comparison,
  determine whether sign-in is allowed.
- The connection catalog is the sole runtime authority. Grants retain their
  original client ID for refresh. The one-slot session store/importer, default
  production client identity, and instance-alias migration are removed.
- One connection represents one account/instance grant. Approved local and remote
  addresses share it; they do not require separate logins.
- HTTP consent remains an explicit security exception, not a compatibility mode.
  TLS validation, no automatic redirects/downgrade, refresh CAS, journal recovery,
  owner fencing, and network retry behavior remain unchanged.

## Persistence

- Dashboard page layouts (`home_layout.json`) use schema 1, keyed by connection ID.
  Any other version or an unreadable file is left untouched, blocks writes, and offers
  an explicit reset. The earlier block-dashboard file (`dashboard_definitions.json`) is
  no longer read or written; it is not imported.
- Layout mutations use `ConnectionId` directly. There is no instance-map adapter,
  import, or load-time rewrite.
- Connection schema 1 requires an explicit version marker and rejects removed
  migration fields. Unsupported/corrupt catalogs are not replaced.
- Calendar visibility uses only its current account-scoped store. Old unscoped files and the old iOS background-style key are not read.
- Generated page defaults, live dashboard editing, optional integration data, and
  runtime validation remain supported. These are not old-format
  imports. Android/iOS minimum versions and the Swift/Kotlin bridge are unchanged.

## Existing development installs

Existing supported current data continues to work. Old development data is **not
automatically deleted, migrated, or interpreted as a new empty store**. Unsupported
dashboard or connection files produce reset guidance. Old single-slot credentials
are ignored; sign in again using the native flow.

If old development data is no longer needed, explicitly reset the development
installation using platform app-data controls (or uninstall/reinstall), then sign
in again. Export any layouts you want to inspect first. Revoke obsolete development
refresh tokens in Home Assistant → Profile → Security: ignoring local credentials
does not revoke server sessions. Do not clear unrelated keychain/vault entries.

## Implementation/verification plan

1. Remove authentication/storage imports and aliases and unused bypass APIs.
2. Remove dashboard migration DTOs, old serialized fields, and platform enum branches.
3. Replace migration tests with current-format round trips, unsupported-format
   rejection/preservation, PKCE upgrade guidance, and account-isolation tests.
4. Review the integrated source/diff; run configured formatting, then the final
   lint, metadata/Android/iOS builds, and CI test tasks (`/verify full`).

Callback-domain deployment, signed-device App/Universal Link checks, and live Home
Assistant verification remain release gates; automated checks do not replace them.
