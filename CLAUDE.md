# HomePilot

HomePilot is a Home Assistant client. Business logic, networking, persistence and ViewModels live in Kotlin Multiplatform (`shared/`); Android UI is Jetpack Compose (`HomePilotAndroid/`) and iOS UI is SwiftUI (`HomePilotiOS/`).

Architecture, data flow and feature ownership: @docs/PROJECT_KNOWLEDGE.md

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
- Colour, type, radii and spacing come from each platform's theme tokens, defined in `DESIGN.md` (design system). No raw colours or ad hoc sizes in screens. Android theme: `MyApplicationTheme.kt`; iOS: `HomePilotiOS/HomePilotiOS/Theme/` and `Colors.xcassets` (Android once HP-33 lands). Calendar colours from Home Assistant or Apple calendars are the one exception.
- Keep changes focused. No new dependencies or cross-module refactors unless the task needs them.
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
- CI (`.github/workflows/lint.yml`, `test.yml`) is the source of truth for which checks gate a PR.

## Automatic hooks

- Editing a `.kt` file runs `ktlint -F` on that file when a ktlint CLI matching the module's pinned engine is installed (shared 1.8.0, Android 1.6.0); otherwise it does nothing.
- Creating a `.swift` file under `HomePilotiOS/` reports an error back if `project.pbxproj` doesn't reference it yet. Register it right away, as `HomePilotiOS/CLAUDE.md` explains.

## Project board (Plane)

This folder's board is the Plane project **Home Pilot** (identifier `HP`, project id `701d22aa-14ea-48c2-9f96-a1a0b3a5832c`) in the workspace `smart-home`. The `plane` MCP server (see `.mcp.json`) gives you the board tools. Boards:

| Folder | Identifier | Project id |
| --- | --- | --- |
| `HomePilot` | `HP` | `701d22aa-14ea-48c2-9f96-a1a0b3a5832c` |
| `HomePilotATC` | `HPATC` | `6355f1c1-7bb6-44f0-ac6a-15cfd6d1f0f6` |
| `HomePilotBlackBox` | `HPBLACKBOX` | `99cd2a96-da94-4e51-9885-fb3f6712ca93` |
| `HomePilotDesigner` | `HPDESIGNER` | `0c4cd0c4-1c27-44c6-b235-e62867e4e413` |
| `HomePilotFlightPlan` | `HPFLIGHTPLAN` | `7722f38a-1ff5-431d-85b7-6925c92ab244` |
| `HomePilotHangar` | `HPHANGAR` | `f23aef8b-0451-437b-afdd-0dcb8d6604ec` |

Default states are Backlog, Todo, In Progress, In Review, Done and Cancelled. List them with the `state` tool instead of assuming ids. This Plane edition has no work item types through its API, so the kind of work is a label. Give every item exactly one kind label: `epic` (a large initiative spanning stories), `story` (the complete outcome delivered by one PR), `task` (one unit of work), `bug` (something broken), or `manual` (the one task per PR that needs onegeekypal: manual checks and steps only they can do). Use the parent field to nest stories under an existing or user-requested epic within the same module, and tasks or bugs under their PR story. Create new epics only when the user explicitly asks for one; default to stories directly in the module. These are labels, not API work item types; list existing labels and create `story` if it is missing before assigning it. The `idea` label is added on top for work that is not scoped yet. On the `HP` board also add a platform label: `ios`, `android` and/or `shared`. A bug report should say what happened, what was expected and how to reproduce it.

The board is the record of what is being worked on. Keep it in sync as part of the work, not afterwards:

- **Assignments:** assign every new work item to **Claude** (`c00806bc-c762-4a44-bb1c-3487e5744131`). When picking up an existing item, set its assignees to Claude as well, unless the user explicitly requests a different assignment. This includes epics, stories, tasks, bugs and ideas.
- **New modules:** set **onegeekypal** (`f5ef4e8e-1182-4d9e-8d0e-860136c02384`) as the module lead and include **Claude** (`c00806bc-c762-4a44-bb1c-3487e5744131`) in its members. List existing modules and reuse a matching one before creating a new module. Set both ownership fields when creating the module, then read it back to verify. These account IDs belong to the `smart-home` workspace; if either account cannot be found, resolve it with the member tools rather than substituting the currently authenticated user.
- **Before starting:** if the task names an item (for example `HP-3`), retrieve it. Otherwise search the board for a matching open item before creating one.
- **Keep the board small:** not every request needs its own story or PR. A follow-up, addition, tweak or doc or page that belongs to open work goes into that story's scope: update its description (and acceptance criteria if they change), comment, and use the same branch and PR. Add a child task only when it needs tracking on its own. If you think a new story is needed, **ask the user first** and wait for the answer; this applies to every rule below that creates a story. Say why it doesn't fit an open story. Only an explicit request from the user to create the story skips the question. Don't split planned work into more stories or PRs than the user agreed to.
- **New work:** when the user asks for something that no open story covers, ask whether to create a story, then create it before the work starts, with a clear title and a description that states the requirements and what "done" means. Say the identifier in your reply. Use the work item creation rules below; the limited exemption for trivial edits is defined under Git traceability.
- **Started:** move the item to In Progress.
- **Review:** move the story or item to In Review when its PR, proposed solution or deliverable is awaiting review or feedback. Opening the PR, as a draft too, moves its story to In Review straight away. Use `/ready-for-review` before the review handoff. Return it to In Progress when actively implementing requested changes.
- **Manual checks (required at PR stage):** every story that changes user-visible behaviour lists its manual checks in its Verification plan, such as real or emulated devices and layouts, permission prompts, and flows that automated tests don't reach. Before the PR is marked ready for review, each check is performed by the user, or by Claude where it can drive the app, and its result is recorded in the PR's single task for onegeekypal (below) and in the PR description. A check nobody ran is reported as not verified. Passing automated tests don't waive it, and the user waives one only explicitly, for that PR, with the waiver recorded.
- **Work needed from onegeekypal:** everything in a PR that needs them (manual checks, a decision, a step only possible in Plane's UI) goes into **one `manual` task per PR** (labeled `manual`, not `task`), a child of the PR's story. Don't create one per check or per platform. Give it a description they can work from without asking: why it is needed, the branch, how to work through it and report results, the checks grouped by platform as checkboxes, and acceptance criteria (every check ticked, devices and OS versions recorded). Assign it to them and set it to Todo, not In Progress. If an item was In Progress, move it to Todo when the work passes to them, and back when Claude resumes it. Claude ticks the story's manual-checks criterion and copies their results into the PR description once the task is Done. Everything Claude is working on stays assigned to Claude.
- **Requirements change:** when the user changes scope, decisions or acceptance criteria, update the item's description, and add a comment saying what changed and why. A comment alone is not enough.
- **Progress:** comment on meaningful milestones, decisions and blockers; avoid routine activity logs and repeated comments. Record new or deferred scope in the story description, never silently; make a separate item only as **Keep the board small** allows. For blockers, state what is blocked, why, and what decision or action would unblock it; link dependency items using the relation tools when available.
- **Done:** apply the completion rules below before moving the item to Done. Comment with what changed, the PR/deliverable link, how it was verified, and what was not verified. Follow the project's build/test policy; a verification plan does not authorize checks that require the user to request them. If work is dropped, move it to Cancelled with the reason.
- **Other sub-projects:** if the work belongs to another project, create or update the item on that project's board (table above) rather than here.
- **Never** put credentials, tokens or the Plane API key in an item. Don't delete items or projects unless the user asks.
- **If Plane is unavailable** (tools not loaded, server not approved, or the Plane host unreachable), say so, carry on with the work, and list in your final message what still needs syncing.
- **Verify updates:** read back assignments, module membership, status changes and Git links after mutations before reporting success. Report failed or partial updates accurately; on an error, inspect current state before retrying so a successful but interrupted request does not create duplicates.

### Creating work items

- Search the project's existing items, including relevant completed items, before creating one. Reuse an open match and note additional scope in it; create a linked follow-up only for a regression or new scope after the story's PR has merged, and only if it needs its own PR. Never invent item keys or duplicate items just to obtain a key for Git.
- Use a short, action-oriented title describing the outcome, such as `Fix duplicate events after calendar reconnect`. Create one parent item labeled `story` for each PR, describing its complete deliverable outcome. Break its work into child items labeled `task` or `bug` when separately trackable; small stories do not need artificial sub-items. An `epic` can be a parent issue grouping several stories within a module, but create one only when the user explicitly requests it; do not introduce epics automatically. Do not label PR parent items `epic`.
- Describe **Problem / context**, **Scope**, **Acceptance criteria**, and **Verification plan**. Acceptance criteria must be observable and use checkboxes. They describe the outcome and its verification; the PR being opened, attached or merged is process, not a criterion. Include relevant platforms, constraints, dependencies and links; state exclusions when needed to bound the work. Record unknowns explicitly instead of inventing requirements. For bugs, also include reproduction steps, expected and actual behavior, and the affected environment.
- Set Claude as assignee, exactly one kind label (`epic`, `story`, `task`, `bug` or `manual`; a `manual` task is assigned to onegeekypal), applicable platform labels, the parent when relevant, and the module. Add `idea` for unscoped work; record its open questions and the decision needed before implementation. Leave ideas in Backlog until scoped.
- Use Backlog for unscoped or deferred work, Todo for scoped work ready to start, and In Progress only when implementation starts. Set priority and dates from the user's instructions or an agreed plan; otherwise leave priority as none and dates unset. Do not invent deadlines or urgency; assess estimates using the configured category rules below.
- Every item used for a branch or PR must belong to a primary module. List modules and reuse a matching one first. A module groups a coherent feature, initiative or maintenance area; it is not a copy of each task or a Git branch. If none fits, create a suitably scoped module with a short purpose and completion criteria, using the ownership rule above. Explicitly add items to the module with the module tools; setting an epic parent alone does not establish module membership. A module can contain multiple stories and multiple PRs; each story represents one PR. Add the story and its child tasks/bugs to the same module explicitly. An existing or explicitly user-requested epic may parent several stories within the same module; it does not replace the per-PR story. Do not create epics automatically.
- Read back a newly created item and its module membership. Confirm its key, project, assignment, labels, parent and module before using it in Git or reporting success. Handle pagination when searching items or modules.

### Estimates

Home Pilot (`HP`) uses the **Categories** estimate system: **Easy**, **Medium**, **Hard**, **Very Hard**. These express relative effort and complexity, not priority, hours, deadlines or confidence that a task is finished. Use these guides when assessing scoped work:

- **Easy:** a small, well-understood change with limited impact.
- **Medium:** several related changes with understood dependencies and moderate verification needs.
- **Hard:** substantial work across components/platforms, significant dependencies, or difficult verification.
- **Very Hard:** extensive or highly uncertain work; consider splitting it into smaller stories/tasks before implementation.

For scoped HP stories, tasks and bugs, assess the estimate from the agreed scope and known dependencies. Leave unscoped ideas or work with insufficient information unestimated instead of guessing. Preserve explicit user estimates; when scope changes materially, explain the impact and revisit the estimate. A story estimate describes its complete outcome; category labels cannot be numerically summed from child estimates. Do not retroactively bulk-estimate existing items without a request. Other projects may have different or no estimate systems: inspect their configuration rather than applying HP's categories automatically.

To write an estimate through MCP, retrieve the project's active estimate and list its points with `project_estimate`; match the category's display value and send its point UUID as `workitem.estimate_point`. Do not send the label, its sort key, or an invented numeric `point`. These estimate MCP endpoints currently return 404 on this self-hosted installation: if they still fail, read/select the existing category through Plane's UI when an estimate update is needed. Do not create another estimate system as a workaround. Read back the saved category before claiming success; if access is unavailable, report the unsynced estimate and continue unaffected work.

### Connecting modules, work items and Git

The hierarchy is **module -> stories -> child tasks/bugs**, with **one PR per story**. A module can have multiple stories, branches and PRs. Each PR has exactly one parent work item labeled `story`; that story key is the required human-readable reference in its branch and PR title. When the user requests an epic, use **module -> epic -> stories -> child tasks/bugs**. An epic is a parent issue labeled `epic` and belongs to the same module as its stories. Otherwise use stories directly in the module; do not introduce epics automatically. Prefer one story and one PR for related changes; split into several stories only when they must ship separately or the user asks, and propose the split before creating them. Module names and links provide broader context; the module UUID is optional PR metadata, not the primary tracking key. If included, use the full UUID returned by the module tools and never invent a short module key.

- **Branches:** before creating a work branch, resolve its parent story, confirm the `story` label, and resolve its module. Name it `<type>/<STORY-KEY>-<short-description>`, for example `fix/HP-30-calendar-reconnect`. Record the branch name and module name/UUID in the story. Existing branches can be connected through the item and PR metadata; do not rename a shared branch or rewrite published history solely to apply this convention. Keep unrelated module work on separate branches/PRs.
- **Commits:** put the related item key in every authored commit subject while preserving Conventional Commits and the code scope, for example `fix(android): HP-32 prevent duplicate calendar events`, where HP-32 is a child task or bug of the PR story. Use the relevant child key, or the story key when there is no separate child item. A commit addressing several items must list all related keys in its body with `Plane-Items: HP-22, HP-23`. Each key must identify work actually covered by that commit. Keep commits focused; do not include unrelated changes just because they share a module. Use the parent story key in the squash commit subject.
- **PR titles:** include the parent story key and a clear outcome, for example `fix(android): HP-30 fix calendar reconnect`.
- **PR descriptions:** include the problem and resulting behavior, scope, acceptance criteria addressed, verification performed and not performed, and any remaining work. Include the tracking fields below, with links to the real Plane records. Extend an existing repository PR template rather than replacing it. The parent story link is required. List the child items covered by the PR, and include the module name and link. The full module UUID may be added as optional metadata.

```text
Plane-Story: HP-30 [story link]
Plane-Items: HP-31 [child link], HP-32 [child link], ...
Plane-Module: <module name and link>
Plane-Module-ID: <full module UUID; optional>
```

- **PR link attachments (no Pro integration):** as soon as a PR is created or an existing PR is picked up, attach its canonical GitHub URL to its parent story as an external work item link using `workitem_link`. Use the story's project ID and work item UUID (not its human-readable key) with `action="list"` first; reuse a matching URL, or call `action="create"` with `url` and a descriptive `title`, for example `PR #42: Fix calendar reconnect`. Read the links back and confirm the exact PR URL is attached before reporting completion. A comment or a URL in the story description alone does not satisfy this rule. Use a URL link attachment, not a file upload. This workflow must work without Plane Pro, the paid GitHub integration or the Development panel.
- **PR attachment updates and backlinks:** preserve existing links and avoid duplicates. Update an attachment's title or URL with `workitem_link update` if the PR is renamed or moved. Attach the same PR to covered child tasks/bugs when useful; the parent story attachment is required. Keep the parent story link in the PR description and record the PR URL in the module description without overwriting existing scope or links. When checking or finishing the PR, verify its current GitHub state and update Plane manually according to the completion rules; do not assume automatic PR/state synchronization. If link tools are unavailable or fail, record the PR URL in a story comment as a temporary fallback, report that the required attachment remains unsynced, and retry when access is restored. Never claim the attachment succeeded without reading it back. Never fabricate a PR URL.
- **Small edits:** trivial edits within an existing PR use its story or relevant child key. Even a standalone typo/formatting branch or PR needs a small parent item labeled `story` and an appropriate existing module; the exemption from creating an item applies only when no branch, commit or PR is being produced.
- **Completion:** opening a PR does not complete an implementation item. Keep it In Progress during active implementation and In Review while review or feedback is pending, until acceptance criteria are met and the PR is merged, unless the user explicitly defines another completion point. Non-code work can be completed when its stated deliverable is accepted. Record the merge/result and verification evidence. Close the story only after its required child items are finished, its acceptance criteria are met and its PR is merged. Merging one story's PR does not complete the module. Do not close an epic or complete a module until all its required stories, child items and PRs are finished; note deferred scope in the story or module description, and create an item for it only once it is going to be worked on or the user asks.
- **Review and PR lifecycle skill:** use `/ready-for-review` (see `.claude/skills/ready-for-review/SKILL.md`) before handing a PR over for review and when reconciling its story after merge or closure without merging. It defines the readiness checklist, evidence-based completion, and Todo/Cancelled handling for abandoned PRs.

