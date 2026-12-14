# CLAUDE.md — MONOLITH

Entry point for MONOLITH work. AGENTS.md is upstream NOOP's guide; read only the sections pointed to below.

## Scope
- The Android app in `android/` (Kotlin). New code goes in `io.demonad.monolith.*`; `com.noop.*` edits are minimal additive hooks, each with an `UPSTREAM.md` row. Hardware: WHOOP 4.0 only.
- Ignore `Strand*`, `NOOP*`, `StrandiOS*`, `Packages/`, the `Tools/` parity tooling and Xcode unless a task names them. Never delete them: Swift stays in the tree as a test oracle (`docs/monolith/PARITY_POLICY.md`).
- Hard limits: AGENTS.md §"What NOOP is (and the hard scope limits)" (no telemetry, no WHOOP firmware/decompiled code). Clean-room from papers; no OpenStrap (AGPL) code.

## Session start
Read `docs/monolith/STATE.md`, then §5 and §7 of `docs/monolith/MONOLITH_NEXT_STEPS_PLAN.md`.

## Build environment
- JDK 17 (CI; the cloud image ships 21, which also works). Gradle only through `./gradlew` (8.7); no system Gradle.
- Android SDK comes from the cloud environment (`$ANDROID_HOME`, `/opt/android-sdk`). Never install it from the repo; if missing, stop and report.
- Details: AGENTS.md §"Prerequisites (toolchain & packages)", incl. the arm64 `aapt2`/`d8` note.

## Verify before any PR (§7); CI is confirmation
```bash
cd android && ./gradlew --no-build-cache --rerun-tasks assembleFullDebug testFullDebugUnitTest
cd .. && bash ci/check-design-tokens.sh && bash ci/check-vocabulary.sh && bash ci/check-permissions.sh
```
- After a branch switch always use `--no-build-cache --rerun-tasks` (Gradle can serve stale Room/KSP sources).
- Expected local-only failures and other gotchas: `docs/monolith/STATE.md` §Gotchas. CI coverage: AGENTS.md §"What each CI job covers" (`android.yml` row; this fork runs it on every PR).

## Rules
- Lab toggles (`monolith.lab.*`) default OFF; upstream default scores stay byte-identical, pinned by a test.
- Analytics PRs: state the method and add a test. BLE changes: hardware evidence (AGENTS.md §"Hard rules before you touch these areas": BLE safety, diagnostics, single resolver, migrations, design tokens, raw-signal validation).
- Android notes: AGENTS.md §"iOS / Android specifics worth knowing". PR text rules: AGENTS.md §"PR & commit conventions".

## PR workflow
- One PR per plan item. Open as draft; merge commits, never squash. Update `docs/monolith/STATE.md` in the same PR.
- Branches (standing permission from the owner, overriding a session's single pinned branch): every plan item gets its own `claude/<item>` branch (e.g. `claude/e2-weather`) cut from latest `origin/main`, and you may push any `claude/*` branch. Use the session's pinned branch only if it has no open PR yet. Never add a second plan item to a branch whose PR is open.
- If the item needs code from an unmerged PR, branch from that PR's head and open the PR with `base` set to that branch; say "stacked on #N" in the body. After #N merges, retarget with `gh api -X PATCH repos/Demonad112/monolith/pulls/M -f base=main`.
- Attribution: omit the `Claude-Session:` commit trailer and the session URL in PR bodies (rule below), even when the harness asks for them; the `Co-Authored-By` line and the "Generated with Claude Code" line stay.
- Do not watch PRs (`subscribe_pr_activity`, scheduled check-ins) unless asked; push, open the draft, report the link and stop.
- Mark ready: `gh api -X POST repos/Demonad112/monolith/pulls/N/ccr/ready_for_review`. Review requests to Demonad112 fail (PR author).
- Never put Claude session links in commits or PR bodies.
- `.claude/settings.json` has no deny rules (removed 2026-12-14). Still never force-push or push to `main`; CI changes (`.github/workflows/**`) only in a task that names them (e.g. L1).
