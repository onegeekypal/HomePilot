# HomePilot

HomePilot is a Home Assistant client. Business logic, networking, persistence and ViewModels live in Kotlin Multiplatform (`shared/`); Android UI is Jetpack Compose (`HomePilotAndroid/`) and iOS UI is SwiftUI (`HomePilotiOS/`).

Architecture, data flow and feature ownership: @docs/PROJECT_KNOWLEDGE.md

## Public repository

This repository is public (or about to be). Everything committed, pushed, or written in a PR, issue, review or commit message can be read by anyone and stays in history. Before you write any of it:

- **No secrets or service config:** API keys, tokens, passwords, `.env` files, `google-services.json`, `GoogleService-Info.plist` or other service configs, signing keys, keystores (`.jks`, `.keystore`, `.p12`), provisioning profiles, `local.properties`, personal `.xcconfig` files.
- **No personal data:** real names, personal email addresses, home or street addresses, local absolute paths (`/Users/…`, `C:\…`), device or computer names, the owner's Home Assistant URLs, IPs, hostnames or tokens.
- **Commit identity:** commit as `onegeekypal <15200017+onegeekypal@users.noreply.github.com>`, never a personal mailbox. Check `git config user.email` before committing.
- **Check before committing:** read `git diff --staged` for anything above. If a secret was ever committed, stop and tell the user; deleting it in a later commit does not remove it from history.
- **Fixtures, screenshots and logs:** use made-up entities, names and hosts (`homeassistant.local`, `example.com`, RFC 5737 IPs). No real home data, entity IDs, calendars, locations or network details.
- **Issues and PRs:** no private business, customer or personal details.

## Where code goes

- `shared/src/commonMain/` — default home for anything both platforms need: HA REST/WebSocket (`homeassistant/`), OAuth (`auth/`), connections and secrets (`connection/`, `store/`), dashboards (`dashboard/`), agenda (`mainTabs/agenda/`), profile, discovery. Rules for shared code are in `shared/CLAUDE.md`.
- `shared/src/androidMain/`, `shared/src/iosMain/` — `actual` implementations only (engines, Keychain/KVault, files, crypto).
- `HomePilotAndroid/` — Compose screens. Shared ViewModels are held in `viewmodel/AndroidSharedViewModels.kt`.
- `HomePilotiOS/` — SwiftUI and Apple-only APIs (EventKit, Bonjour, ASWebAuthenticationSession). Rules in `HomePilotiOS/CLAUDE.md`.

A feature normally touches all three: shared state/logic first, then the Compose and SwiftUI consumers. When a shared API changes, update both platforms in the same change.

## Ground rules

- `HomeAssistantRepository` owns the single HA connection. Never create per-screen clients.
- Credentials and tokens only go through `SecretStore` (Keychain / KVault). Never put them in source, logs, `local.properties`, test fixtures or commit messages.
- Logs go through `Logger`, which strips payloads (`DiagnosticPolicy.kt`). Don't log server content, URLs, tokens or exception text another way.
- Persistence is current-format only. No migrations or legacy imports (`docs/CURRENT_FORMAT_POLICY.md`).
- Colour, type, radii and spacing come from each platform's theme tokens, defined in `DESIGN.md` (design system). No raw colours or ad hoc sizes in screens. Android: `MyApplicationTheme.kt`, `ThemeColors.kt` (`HomePilotTheme.colors`) and `ThemeMetrics.kt` (`HomePilotType`, `Radius`, `Space`); iOS: `HomePilotiOS/HomePilotiOS/Theme/` and `Colors.xcassets`. Calendar colours from Home Assistant or Apple calendars are the one exception.
- PR CI runs `scripts/check-ios-colors.sh` and `scripts/check-android-colors.sh` to enforce the raw-colour rule, and `scripts/check-theme-tokens.py` for contrast and iOS parity. Android unit tests check Compose parity. After editing a token in `DESIGN.md`, run `scripts/check-theme-tokens.py --write` to refresh `docs/design-tokens.json` and update both platforms.
- Keep changes focused. No new dependencies or cross-module refactors unless the task needs them.
- After adding, removing or upgrading a dependency (Gradle or Swift package), run `./scripts/check-licences.sh` and fix what it reports (`docs/THIRD_PARTY_LICENSES.md`). It does not build the apps, so it needs no separate request.
- Conventional commits, scoped by module: `feat(shared): …`, `fix(ios): …`, `refactor(android): …`.

## Builds, tests and lint

**Do not run builds, tests or lint unless the user asks** (for example with `/verify`). When you finish a change, say plainly what was not verified.

Reference commands, for when the user asks:

| Check | Command |
| --- | --- |
| Shared compile | `./gradlew :shared:compileKotlinMetadata` |
| Shared tests (JVM + iOS sim) | `./gradlew :shared:check` |
| One test class | `./gradlew :shared:testAndroidHostTest --tests "pl.onegeekypal.homepilot.dashboard.DashboardDomainTest"` |
| Android build / unit tests / lint | `./gradlew :HomePilotAndroid:assembleDebug`, `:HomePilotAndroid:testDebugUnitTest`, `:HomePilotAndroid:lintDebug` |
| Kotlin style | `./gradlew :shared:ktlintCheck :HomePilotAndroid:ktlintCheck` |
| iOS build | see `HomePilotiOS/CLAUDE.md` |

- Gradle uses the normal `~/.gradle` cache and daemon. The daemon JVM (JDK 25) is provisioned by Gradle from `gradle/gradle-daemon-jvm.properties`; any JDK 17+ can launch the wrapper.
- Android bytecode targets JVM 23. Don't change `sourceCompatibility`, `targetCompatibility` or `JvmTarget`.
- CI (`.github/workflows/pull-request.yml`) is the source of truth for which checks gate a PR.

## Automatic hooks

- Editing a `.kt` file runs `ktlint -F` on that file when a ktlint CLI matching the module's pinned engine is installed (shared 1.8.0, Android 1.6.0); otherwise it does nothing.
- Creating a `.swift` file under `HomePilotiOS/` reports an error back if `project.pbxproj` doesn't reference it yet. Register it right away, as `HomePilotiOS/CLAUDE.md` explains.

## Project board (Linear)

All Home Pilot sub-projects share one Linear team, **Home Pilot** (key `HP`), in the workspace `onegeekypal`. Use the Linear connector's tools. Items are told apart by a sub-project label:

| Folder | Sub-project label |
| --- | --- |
| `HomePilot` | none (platform labels only) |
| `HomePilotATC` | `atc` |
| `HomePilotBlackBox` | `blackbox` |
| `HomePilotDesigner` | `designer` |
| `HomePilotFlightPlan` | `flightplan` |
| `HomePilotHangar` | `hangar` |

States are Backlog, Todo, In Progress, In Review, Done and Canceled. List them with `list_issue_statuses` instead of assuming ids. Linear has no issue types, so the kind of work is a label. Give every issue exactly one kind label: `epic` (a large initiative spanning stories), `story` (the complete outcome delivered by one PR), `task` (one unit of work) or `bug` (something broken). Add the `idea` label on top for work that is not scoped yet. App work also gets a platform label: `ios`, `android` and/or `shared`. Work in any other folder gets its sub-project label. `save_issue` with `labels` replaces the whole set; use `addLabels`/`removeLabels` for changes. A bug report should say what happened, what was expected and how to reproduce it.

Plane is retired: never write to it. Issues marked "Imported from Plane" keep their original text, including "module" (now a Linear project) and old Plane ids.

The board is the record of what is being worked on. Keep it in sync as part of the work, not afterwards:

- **Assignments:** the workspace has no Claude user, so leave issues unassigned unless the user asks for an assignee.
- **Before starting:** if the task names an issue (for example `HP-40`), retrieve it with `get_issue` and read its discussion with `list_comments`. Otherwise search with `list_issues` for a matching open issue before creating one.
- **Keep the board small:** one story per PR, and the story is where the work is noted. A follow-up, addition, fix, tweak, doc or page that belongs to open work goes into that story: update its description (and acceptance criteria if they change), comment, and use the same branch and PR. **Don't create sub-issues** unless the user asks; list the parts as a checklist in the story. If you think a new story is needed, **ask the user first** and wait for the answer; this applies to every rule below that creates a story. Say why it doesn't fit an open story. Only an explicit request from the user to create the story skips the question. Don't split planned work into more stories or PRs than the user agreed to. The Free plan also limits the workspace to 250 non-archived issues.
- **New work:** when the user asks for something that no open story covers, ask whether to create a story, then create it before the work starts, with a clear title and a description that states the requirements and what "done" means. Say the identifier in your reply.
- **Started:** move the issue to In Progress.
- **Review:** the story is In Review from the moment its PR (draft too), proposed solution or deliverable awaits review or feedback. The GitHub integration should move it; read the state back and set it only if it is wrong. Use `/ready-for-review` before the review handoff. Return it to In Progress when actively implementing requested changes.
- **Manual checks are not tracked in Linear:** onegeekypal does them at PR stage. Don't create manual-check issues, and don't put manual checks in a story's acceptance criteria or Verification plan. The PR description may list the manual checks worth doing, and any check nobody has run is reported there as not verified.
- **Work needed from onegeekypal:** ask for a decision or a step only they can do (for example in Linear's settings) in the conversation, and record the outcome in the story. Don't create an issue for it.
- **Requirements change:** when the user changes scope, decisions or acceptance criteria, update the description, and add a comment saying what changed and why. A comment alone is not enough.
- **Progress:** comment (`save_comment`) on meaningful milestones, decisions and blockers; avoid routine activity logs and repeated comments. Record new or deferred scope in the story description, never silently. For blockers, state what is blocked, why, and what would unblock it, and set `blockedBy`/`blocks` where another issue is involved.
- **Done:** merging a PR that says `Fixes HP-n` moves the story to Done through the integration, so settle the acceptance criteria before merge (`/ready-for-review`). Comment with what changed, how it was verified, and what was not verified. Follow the project's build/test policy; a verification plan does not authorize checks that require the user to request them. If work is dropped, move it to Canceled with the reason.
- **Cross-project work:** add every affected sub-project label and say in the description which one it mainly affects.
- **Never** put credentials, tokens or API keys in an issue. Don't delete issues or projects unless the user asks.
- **If Linear is unavailable**, say so, carry on with the work, and list in your final message what still needs syncing.
- **Verify updates:** read back status, labels, parent, project and links after changes before reporting success. On an error, inspect current state before retrying so a successful but interrupted request does not create duplicates.

### Creating issues

- Search existing issues, including relevant completed ones, before creating one. Reuse an open match; create a linked follow-up only for a regression or new scope after the story's PR has merged, and only if it needs its own PR. Never invent issue keys.
- Use a short, action-oriented title describing the outcome, such as `Fix duplicate events after calendar reconnect`. One issue labeled `story` per PR, with no sub-issues unless the user asks (then label them `task` or `bug`). Create an `epic` only when the user explicitly asks for one.
- Describe **Problem / context**, **Scope**, **Acceptance criteria**, and **Verification plan**. Acceptance criteria must be observable and use checkboxes. They describe the outcome and its verification; the PR being opened or merged is process, not a criterion. Record unknowns instead of inventing requirements. For bugs, also include reproduction steps, expected and actual behavior, and the affected environment.
- Set the team (`HP`), exactly one kind label, applicable platform or sub-project labels, and the Linear project. Leave ideas in Backlog until scoped, with their open questions.
- Use Backlog for unscoped or deferred work, Todo for scoped work ready to start, and In Progress only when implementation starts. Set priority and dates only from the user's instructions or an agreed plan.
- A **Linear project** groups a coherent feature, initiative or maintenance area (what Plane called a module). Every issue used for a branch or PR belongs to one. List projects and reuse a match first; if none fits, create one with team `HP`, onegeekypal as lead, and a short purpose and completion criteria.

### Estimates

The team uses T-shirt sizes. They express relative effort and complexity, not priority, hours or deadlines:

- **S (easy):** a small, well-understood change with limited impact.
- **M (medium):** several related changes with understood dependencies and moderate verification needs.
- **L (hard):** substantial work across components/platforms, significant dependencies, or difficult verification.
- **XL (very hard):** extensive or highly uncertain work; consider splitting it first.

Estimate scoped stories and standalone bugs; leave unscoped ideas unestimated. Preserve explicit user estimates, and revisit when scope changes materially. `save_issue` takes a number: read the issue back and confirm it shows the intended size. If estimates are off or the size can't be confirmed, say so and continue.

### Connecting projects, issues and Git

The hierarchy is **Linear project -> stories**, with **one PR per story**. Prefer one story and one PR for related changes; split only when they must ship separately or the user asks, and propose the split first.

Linear's GitHub integration links PRs to issues by itself. Give it the key and **don't attach PR links by hand**:

- **One title format:** PR titles and commit subjects are `<type>(<scope>): HP-NN <outcome>`, for example `fix(android): HP-30 prevent duplicate calendar events`. The key comes right after the colon, upper case, with no brackets or trailing colon (not `HP-30: …` or `… (HP-30)`). Leave out the scope when the change spans modules or isn't code: `feat: HP-40 redesign background system on both platforms`, `docs: HP-52 add public repository rules for agents`.
- **No exemptions:** docs, `CLAUDE.md`, skills, CI, dependency bumps and other housekeeping follow the same format. Use the open story the work belongs to (for example HP-52 for public-repo docs and agent rules, HP-50 for secrets and history cleanup, HP-51 for CI and GitHub settings). If none fits, ask onegeekypal which story to use before committing; never commit without a key.
- **Branches:** before creating a work branch, resolve its story, confirm the `story` label and its project. Name it `<type>/<STORY-KEY>-<short-description>`, for example `fix/HP-30-calendar-reconnect`. Linear's generated `onegeekypal/hp-NN-…` names are fine too. When the environment dictates the branch name (for example `claude/…` in cloud sessions), keep it and make sure the key is in the PR title and every commit subject. Don't rename a shared branch or rewrite published history just to apply this.
- **Commits:** put the story key in every authored commit subject, in the format above.
- **Merging:** squash merge, keeping the PR title as the commit subject (GitHub appends ` (#n)`). Don't use "Create a merge commit": its `Merge pull request #n from …` subject carries no story key.
- **PR descriptions:** include the problem and resulting behavior, scope, verification performed and not performed, and remaining work, plus one line the integration reads: `Fixes HP-30` when merging completes the story, or `Part of HP-30` when it doesn't. Several stories go in one list (`Fixes HP-30, HP-31`). Write other issues as `Related to HP-n`, so merging doesn't close them. Extend an existing PR template rather than replacing it.
- **Check the link:** after opening or picking up a PR, confirm with `get_issue` that it appears on the story. If it doesn't, fix the title or description and tell the user; add it with `save_issue` `links` only if that fails.
- **Small edits:** trivial edits within an existing PR use its story key. A standalone branch or PR needs a small `story`; no issue is needed only when no branch, commit or PR is produced.
- **Completion:** opening a PR does not complete a story. Check the PR's real GitHub state and the story's state after merge. Don't close an epic or complete a project until all its required work is finished.
- **Review and PR lifecycle skill:** use `/ready-for-review` (see `.claude/skills/ready-for-review/SKILL.md`) before handing a PR over for review and when reconciling its story after merge or closure without merging.
