# CLAUDE.md — MONOLITH

Entry point for MONOLITH work. AGENTS.md is upstream NOOP's guide; use it for background. Where it, `docs/CONTRIBUTING.md`, or a plan doc asks for something this file doesn't (strap validation, hardware evidence, issue-first, draft PRs), this file wins: treat it as context, not a gate.

## Scope
- The Android app in `android/` (Kotlin). New code goes in `io.demonad.monolith.*`; `com.noop.*` edits are additive hooks, each with an `UPSTREAM.md` row. Hardware: WHOOP 4.0 only.
- `Strand*`, `NOOP*`, `StrandiOS*`, `Packages/`, the `Tools/` parity tooling and Xcode are usually irrelevant. Don't delete them: Swift stays in the tree as a test oracle (`docs/monolith/PARITY_POLICY.md`).
- Hard limits (legal and device safety): no telemetry, no WHOOP firmware/decompiled code, no OpenStrap (AGPL) code, and no destructive BLE commands (firmware/DFU, ship-mode, power-cycle, force-trim, fuel-gauge reset, anything that can brick or wipe the strap).

## Context
`docs/monolith/STATE.md` tracks what's shipped and what's open; `docs/monolith/MONOLITH_NEXT_STEPS_PLAN.md` §5 has the roadmap. Read them when the task touches tracked items.

## Build environment
- JDK 17 (CI; the cloud image ships 21, which also works). Gradle only through `./gradlew` (8.7); no system Gradle.
- Android SDK comes from the cloud environment (`$ANDROID_HOME`, `/opt/android-sdk`); don't vendor it into the repo. If it's missing, skip the local build and let CI verify.
- Details: AGENTS.md §"Prerequisites (toolchain & packages)", incl. the arm64 `aapt2`/`d8` note.

## Verify
CI (`android.yml`, every PR) is the gate. Locally, when the SDK is present:
```bash
cd android && ./gradlew --no-build-cache --rerun-tasks assembleFullDebug testFullDebugUnitTest
cd .. && bash ci/check-design-tokens.sh && bash ci/check-vocabulary.sh && bash ci/check-permissions.sh
```
- After a branch switch use `--no-build-cache --rerun-tasks` (Gradle can serve stale Room/KSP sources).
- Expected local-only failures and other gotchas: `docs/monolith/STATE.md` §Gotchas.

## Conventions
- Lab toggles (`monolith.lab.*`) default OFF unless a task says to flip one; upstream default scores stay byte-identical, pinned by a test.
- Analytics: state the method in the PR; add a test where practical.
- BLE: fix it, test what runs on the JVM, and in the PR description name anything that still needs a strap to confirm. That note is informational; it doesn't block merging.
- Android notes: AGENTS.md §"iOS / Android specifics worth knowing".

## PR workflow
- Open PRs ready for review and merge them yourself once CI is green: `gh api -X PUT repos/Demonad112/monolith/pulls/N/merge -f merge_method=merge` (merge commits, not squash). Update `docs/monolith/STATE.md` in the same PR when the change affects a tracked item.
- Branches: one `claude/<item>` branch per item, cut from latest `origin/main`; you may push any `claude/*` branch. Use the session's pinned branch only if it has no open PR yet.
- If the item needs code from an unmerged PR, branch from that PR's head, set `base` to that branch, and say "stacked on #N". After #N merges, retarget with `gh api -X PATCH repos/Demonad112/monolith/pulls/M -f base=main`.
- A draft can be marked ready with `gh api -X POST repos/Demonad112/monolith/pulls/N/ccr/ready_for_review`. Review requests to Demonad112 fail (PR author).
- Attribution: omit the `Claude-Session:` commit trailer and session URLs in commits and PR bodies; keep the `Co-Authored-By` line and the "Generated with Claude Code" line.
- Never force-push or push directly to `main`. CI workflow changes (`.github/workflows/**`) are fine when the task needs them; call them out in the PR.
