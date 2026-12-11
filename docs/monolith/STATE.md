# MONOLITH state (2026-12-11)

The only state file. Repo `Demonad112/monolith`: Android-only fork of `ryanbr/noop`, pinned at upstream
`2a1de76` (`tools/sync-upstream.sh` to check). Hardware: WHOOP 4.0 + Galaxy S23 Ultra only (5/MG paths are
unit-tested only). Spec: `docs/monolith/MONOLITH_NEXT_STEPS_PLAN.md`. History (Handoffs 1-8, Phase 4-5
design notes): `docs/monolith/archive/HANDOFF.md`.

## Done

| Item | PR |
|---|---|
| Phases 0-5 + five-tab shell | through #14 |
| A1 hygiene / A2 DataWithheldDetector / A3 skipped (4.0 only) / A4 Phase 6 hardware PASS | #16 / #17 / - / #18 |
| B0 MetricEnvelope / README fix | #19 / #20 (#15 closed, superseded) |
| B1 personal quiet load / B2 Lipponen RR + jitter gate | #21 / #22 |
| B4 stage evidence bounds / B3 causal smart-alarm detector | #23 / #24 |
| C1 alertness forecast (Shift-Work Mode) / C2 illness CUSUM (Drift Audit) | #25 / #26 |
| C3 PRSA DC (Vitals) / C4 SRI + IS/IV/L5/M10 (Sleep) / C5 CVHR screen (Lab, off) | #28 / #29 / #30 |
| D1 percentile-of-you (Vitals) | #31 |
| Local Android SDK verified; §7 runs in cloud sessions | #32 |
| Monolith-only CLAUDE.md, single state file, `.claude/settings.json` | #33 |
| D2 overreaching conjunction (Vitals); `tools/verify.sh`; Robolectric jars offline | #34 |
| E1 Tasker bridge: inbound buzz (token, 1.5 s, curated buzz only) + outbound DOUBLE_TAP | #34 |
| E2 weather card (Open-Meteo, 0.1° grid, Vitals, off) + COARSE location fix | #37 |
| Cold-cache builds past Maven Central 429s: Google's Maven Central mirror first, Gradle retries/timeouts | #38 |

## Open, in order

1. Always-row: lint re-enable, Kotlin 2.0 / AGP bump, only when upstream sync stops.

Follow-ups: `android.yml` test step can be served FROM-CACHE on doc-only PRs (consider `--no-build-cache`;
needs the workflows deny rule lifted). Phase 4 gap: long explainer prose still uses upstream wording; wrap per
file with `MonolithVocab.label` when a screen is restyled.

## Addy to-dos (WHOOP 4.0 + S23 Ultra)

- B3: 7 mornings with `monolith.lab.causalAlarm` ON. Compare log lines "Smart alarm (causal): detector
  fired at" vs "legacy watcher fired at" vs actual wake.
- E2: Settings > MONOLITH > Weather context ON, grant approximate location. Vitals shows a Weather card
  (temp, feels-like, sky, humidity, wind). Also start a GPS workout once: the dialog should now offer
  Precise / Approximate; Approximate should give a route-less workout, Precise a route.
- E1: Settings > MONOLITH > Inbound strap buzz ON, copy token. Tasker: Send Intent, action
  `io.demonad.monolith.action.BUZZ`, package `io.demonad.monolith`, target Broadcast Receiver, extras
  `token:<token>`, `loops:2`. Expect one buzz and strap-log line "Automation buzz: accept loops=2"; a second
  send inside 1.5 s logs `rate_limited`. Outbound: Tasker event Intent Received `io.demonad.monolith.event.DOUBLE_TAP`.
- B2: tune `JITTER_ACF1_FLOOR` (-0.40) from wear.
- Tag `legacy-edge-final` -> **`80b8a80`** (not `869ea20`), from a local clone (the sandbox proxy blocks tag
  pushes): `git fetch origin main && git tag legacy-edge-final 80b8a80 && git push origin legacy-edge-final`
- Optional: pre-warm Gradle in the "Monolith Android" environment's setup script (after the SDK lines), so a
  session starts with the jars cached: `cd <checkout>/android && ./gradlew --no-daemon -q :app:syncRobolectricJars
  :app:dependencies || true`. The mirror alone already fixes the 429s.
- Open question: light mode under Obsidian, keep it or go dark-only?

## Rules

- New code in `io.demonad.monolith.*`, returns `MetricEnvelope`. Clean-room from papers, no AGPL (OpenStrap) code.
- `com.noop.*` edits additive only, each with an `UPSTREAM.md` row. Upstream defaults byte-identical, pinned
  by tests. Lab toggles default off, swapping the method at the existing seam. Parity: `PARITY_POLICY.md`.
- One PR per item, draft first, merge commits (never squash), §7 verification locally, CI `android.yml` confirms.
- Standing decisions (don't relitigate): network allowed; full haptics; widgets, Health Connect, HR rebroadcast,
  GPS in. Devices: WHOOP 4/5/MG only, everything else gated, not deleted. Kotlin package stays `com.noop`.
  Obsidian default, tokens only, upstream data colours. License PolyForm NC, personal use only.
- After any upstream sync: `python3 ci/monolith_vocab.py --write` (the vocabulary gate fails until you do).

## Gotchas

- Run §7 as `tools/verify.sh` (cold) or `tools/verify.sh --warm` / `--tests '<pattern>'`. It runs Gradle with
  `--continue`, labels Robolectric fetch failures and root-container `StrapLogArchiveTest` cases as noise and
  exits non-zero only on real failures or a failed gate. Don't edit sources while a Gradle run is in flight
  (aapt2 read a half-written `monolith_strings.xml`: "Premature end of file").

- Cloud SDK: env setup script installs it at `/opt/android-sdk` (`platforms;android-35`, `build-tools;35.0.0`),
  sets `ANDROID_HOME`. JDK 21 locally, 17 in CI. Cold §7 Gradle run: 7m11s, 6886 tests.
- Maven Central's CDN returns HTTP 429 to ~1 in 4 requests from the cloud egress IP, and Gradle 8.7 does not
  retry a 429. `settings.gradle.kts` therefore resolves Maven Central modules from Google's mirror
  (`maven-central.storage-download.googleapis.com`) first, with `mavenCentral()` as fallback; checksums still
  go through `verification-metadata.xml`. On a fresh `GRADLE_USER_HOME` a probe of every Maven Central module
  in the lockfile plus the KSP/Kotlin plugins and Robolectric jars went from 32 failures (all 429) to 0, all
  served by the mirror. Don't remove the mirror. The Default cloud environment blocks `dl.google.com`
  (`google()` and the SDK), so §7 only runs in the "Monolith Android" environment.
- Expected local-only failures: 3 in `StrapLogArchiveTest` (container runs as root). Don't "fix". Any other
  failure is real. Robolectric's `android-all-instrumented` jars now come from Gradle (`syncRobolectricJars`,
  offline mode), so the old HTTP 429 failures are gone; a Robolectric bump must update both pinned jar versions
  in `app/build.gradle.kts` and `--write-verification-metadata sha256`.
- Run `assembleFullDebug testFullDebugUnitTest` together on a cold tree (Room schema oracle).
- Lint is off. To restore: `./gradlew lintFullDebug --write-locks`, check the lockfile diff is additions only,
  add a baseline, then re-add the CI step.
- Android string files: `'` must be `\'`. A heredoc that eats backslashes breaks aapt2 ("Can not extract
  resource"). Check with `$ANDROID_HOME/build-tools/35.0.0/aapt2 compile <file> -o /tmp/x/`.
- `gh pr` / GraphQL is unavailable in cloud sessions; use `gh api`. PRs open as drafts; mark ready with
  `gh api -X POST repos/Demonad112/monolith/pulls/N/ccr/ready_for_review`. Review requests to Demonad112
  fail (PR author).
- `.claude/settings.json` denies edits to `.github/workflows/**`; a CI-change session must lift that rule.

## Resume prompt

```
Repo Demonad112/monolith. Read CLAUDE.md, docs/monolith/STATE.md, then §5/§7 of
docs/monolith/MONOLITH_NEXT_STEPS_PLAN.md. Continue from the first open item: engine in
io.demonad.monolith.analytics returning MetricEnvelope, its card, one PR per item, §7 checks locally, merge on
green CI. Keep tokens low and replies terse.
```
