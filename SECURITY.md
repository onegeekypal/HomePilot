# Security policy

## Report a vulnerability

Please report security problems privately. Don't open an issue, pull request or discussion about them.

1. Open the [private vulnerability report form](https://github.com/onegeekypal/unofficial-ha-client/security/advisories/new). You need a GitHub account.
2. Describe the problem, its impact and the steps to reproduce it. Include the platform, the OS version and the commit you built.
3. Remove access tokens, passwords, server addresses and personal data from logs and screenshots. If a real token was exposed, revoke it in Home Assistant first.

Only you and the maintainer can see the report. Any discussion of the problem and the fix happens there. If an advisory is published, you can be credited in it.

HomePurser is a personal project that [onegeekypal](https://github.com/onegeekypal) maintains in their spare time. Security reports are appreciated, but there is no guaranteed response or fix time.

## Supported versions

There is no packaged release yet. Fixes go to the latest commit on `main`.

## Scope

In scope: the code in this repository, such as sign-in, token storage, connection handling, and leaks between saved servers or accounts. [Sign-in and security architecture](docs/SIGN_IN_SECURITY_ARCHITECTURE.md) describes the design and its known limits.

Report problems in other projects to them:

- Home Assistant itself: its [security page](https://www.home-assistant.io/security/)
- A third-party library: its own maintainers. Report it here too if HomePurser needs to update or work around it.

Only test against servers and accounts you own or have permission to use.
