---
name: ready-for-review
description: Check a Home Pilot PR against its Plane story before marking it ready for review, or reconcile the story after the PR is merged or closed without merging. Use when preparing review handoff, completing a story, or handling an abandoned PR.
---

# Ready for review

Keep a GitHub PR and its Plane story consistent without Plane Pro. Follow the project's CLAUDE.md conventions: one PR per parent item labeled `story`, child tasks/bugs for component work, and multiple stories/PRs allowed per module. An epic may parent multiple stories inside the same module when the user requests it. Default to stories directly in the module; do not create epics automatically.

Use the supplied story key or PR URL to resolve both records. If no target is given, inspect the current branch and its PR. Retrieve the current PR state, story description and acceptance checkboxes, child items, module membership, and story link attachments. Follow pagination. If the target remains ambiguous, ask for the story key or PR URL before changing records.

Choose the relevant workflow below from the request and actual PR state. Do not merge, close, reopen or publish a PR merely to satisfy this checklist. A review-only request produces findings; mutate GitHub or Plane only within the user's authorized task. Respect the project's build/test policy and existing permissions.

## Ready for review

Assess each entry as passed, blocked, or not verified, with concise evidence:

- [ ] The actual diff matches the story's scope. Deferred or added work is noted in the story description (a separate item only as CLAUDE.md's "Keep the board small" allows), and changed requirements are reflected there.
- [ ] Each acceptance criterion is addressed by the implementation. Check a box only when its required evidence exists; implementation alone does not prove a runtime criterion.
- [ ] The story's estimate still matches the agreed scope, or uncertainty is explicitly reported. For Home Pilot (`HP`), use its configured categories: Easy, Medium, Hard, Very Hard. Follow CLAUDE.md for category guidance and tool limitations; preserve explicit user estimates and do not invent hours or deadlines. Review readiness does not authorize bulk-estimating child items.
- [ ] Child tasks/bugs reflect their actual progress. Do not mark children Done just to make the checklist pass.
- [ ] Verification is accurately reported: checks performed and results, failed checks, and checks not run. Distinguish observed behavior from assumptions. Passing CI does not prove every acceptance criterion. Do not run builds/tests/lint when project policy requires a user request that has not been given.
- [ ] Manual checks are required at PR stage: the PR's single task for onegeekypal (a child of the story) lists them, and each has a recorded result (performed by the user, or by Claude where it can drive the app). An unrun check is blocked, not waived by passing automated tests. Mark the PR ready only when none is outstanding, unless the user explicitly waives one for this PR and the waiver is recorded.
- [ ] The PR title and branch identify the parent story according to project conventions, the PR description links the story and covered children, and the story belongs to the intended module. For existing shared branches, preserve the project's exception against renaming or rewriting history solely for naming compliance.

Keep the story open while the PR awaits review or merge. Use In Review from the moment the PR is opened (a draft too) while review or feedback is pending; return to In Progress when actively implementing requested changes. Resolve state IDs with the state tools. If In Review is unexpectedly unavailable, report it and keep In Progress; do not create a new state automatically. Mark a draft PR ready only when requested or authorized by the current task and no readiness blockers remain. Report missing verification explicitly; do not call the PR fully verified when checks were skipped. If the user accepts proceeding with a verification gap, record that decision and the gap in the handoff.

## Complete a story after merge

1. Verify GitHub reports the PR as merged, and obtain its URL and merge commit when available. A closed PR is not necessarily merged.
2. Reconcile every acceptance checkbox with actual evidence, every required child item's status, verification results and omissions, and the story's PR attachment. Update inaccurate records only from evidence. Explain unresolved gaps rather than checking boxes or closing children automatically.
3. If any required criterion or child remains incomplete, keep the story open and report what remains. Defer scope only when the user has agreed to that change, and note it in the story description; do not redefine completion to force closure.
4. When the agreed completion conditions are met, add a concise result comment with the PR link, merge evidence, acceptance outcome, child summary, and verification performed/not performed. Move the story to the project's Done state and read it back. A merge alone does not establish acceptance.

Completing one story does not complete its module or an optional epic. Leave those open until all their agreed required work is finished.

## Handle a PR closed without merging

- Verify the PR is closed and unmerged. Record its URL and the reason on the story. Derive the reason from explicit user direction or PR discussion; if unknown, say it is unknown rather than inventing one.
- Return the story to Todo when work will resume. Move it to Cancelled when the work is explicitly dropped. If intent is unknown, ask whether to resume or drop it and leave the story open pending the answer.
- Preserve the PR attachment and useful history. Reconcile acceptance boxes and children with actual evidence; closing a PR does not automatically complete or cancel every child. Leave shared module/epic statuses alone.
- Read back any state changes. Reuse an existing lifecycle comment when appropriate rather than posting repeated identical updates.

## Handoff and failures

Report the story key, PR link and current state, checklist blockers or verification gaps, and changes actually made. If a tool fails, inspect current state before retrying; stop after a failed retry and report the remaining sync work. Keep unaffected checks moving, but do not claim readiness, attachment creation or story completion when required evidence is unavailable.
