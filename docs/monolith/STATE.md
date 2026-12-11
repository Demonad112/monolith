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

## Open, in order

1. Phase E2: weather context (Open-Meteo, no key; coarse location; display-only).
2. Always-row: lint re-enable, Kotlin 2.0 / AGP bump, only when upstream sync stops.

E2 status: not started (no code). Ship with the location fix below in its own `claude/e2-weather` PR.

Location fix (likely bug, blocks E2 and GPS workouts): the manifest declares only `ACCESS_FINE_LOCATION`
with targetSdk 34. On Android 12+ a FINE-only runtime request is ignored by the system (from the platform
docs, not yet reproduced on the S23 Ultra), so `rememberRequestLocation` (`com/noop/ui/BlePermissions.kt`)
may never prompt. Fix: declare `ACCESS_COARSE_LOCATION`, request both, add it to `ci/permissions.allow`,
`UPSTREAM.md` row.

Accuracy audit vs `johnmiddleton12/my-whoop` (server/ingest/app/analysis + whoop_protocol.json), read
side by side, 2026-12-11. Matches: type-47 V24/V12/V5 offsets; RMSSD (300-2000 ms, >=20 beats, gap-aware,
Task Force); RHR 5-min bin floor (NOOP adds a sparse/implausible-bin gate); baseline EWMA (half-lives 14/21,
winsor 3, hard outlier 5, seed 4, trust 14, stale 14, floors 5 ms / 2 bpm / 0.5 brpm; NOOP adds an
early-adapt window); recovery logistic (k 1.6, Z0 -0.20, bands 34/67, sleep 0.85/0.12, RHR/resp/sleep
weights); strain constants (7201, Banister 0.64/1.92/1.67). Divergences, left as-is (upstream defaults stay
byte-identical): (1) W_HRV 0.55 vs 0.60 to fund skin temp; the "no-skin-temp path identical to the
pre-skin-temp model" comment in `RecoveryScorer` is wrong (effective HRV weight 0.579, under 1 point).
(2) Nightly HRV = mean of 5-min window RMSSDs over the whole night; the reference prefers last-SWS, then
pooled whole-night. Candidate Lab toggle. Not executed numerically (the sandbox blocked running reference code).

Follow-ups: `android.yml` test step can be served FROM-CACHE on doc-only PRs (consider `--no-build-cache`;
needs the workflows deny rule lifted). Phase 4 gap: long explainer prose still uses upstream wording; wrap per
file with `MonolithVocab.label` when a screen is restyled.

## Addy to-dos (WHOOP 4.0 + S23 Ultra)

- B3: 7 mornings with `monolith.lab.causalAlarm` ON. Compare log lines "Smart alarm (causal): detector
  fired at" vs "legacy watcher fired at" vs actual wake.
- E1: Settings > MONOLITH > Inbound strap buzz ON, copy token. Tasker: Send Intent, action
  `io.demonad.monolith.action.BUZZ`, package `io.demonad.monolith`, target Broadcast Receiver, extras
  `token:<token>`, `loops:2`. Expect one buzz and strap-log line "Automation buzz: accept loops=2"; a second
  send inside 1.5 s logs `rate_limited`. Outbound: Tasker event Intent Received `io.demonad.monolith.event.DOUBLE_TAP`.
- B2: tune `JITTER_ACF1_FLOOR` (-0.40) from wear.
- Tag `legacy-edge-final` -> **`80b8a80`** (not `869ea20`), from a local clone (the sandbox proxy blocks tag
  pushes): `git fetch origin main && git tag legacy-edge-final 80b8a80 && git push origin legacy-edge-final`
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

- The Default environment has no SDK; use the "Monolith Android" environment. If stuck on Default, install
  cmdline-tools into `/opt/android-sdk` in the container (never the repo). Maven Central can answer 429 on
  a cold Gradle cache; retry later.
- Cloud SDK: env setup script installs it at `/opt/android-sdk` (`platforms;android-35`, `build-tools;35.0.0`),
  sets `ANDROID_HOME`. JDK 21 locally, 17 in CI. Cold §7 Gradle run: 7m11s, 6886 tests.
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
