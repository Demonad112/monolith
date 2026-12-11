> Archived 2026-12-11; STATE.md is the only state file.

# MONOLITH v2: Handoff 8 (2026-12-10)

Project paused by Addy mid-Phase C. Start with `docs/monolith/STATE.md` (one-page status and resume
prompt), then `docs/monolith/MONOLITH_NEXT_STEPS_PLAN.md` (the working spec; §5 lists phases C to E, §7 the
per-PR verification). Handoff 7 below is still current for Phase A/B details.

## Where things stand

| Item | State |
|---|---|
| Phase A | A1 hygiene #16, A2 DataWithheldDetector #17, A3 skipped (4.0 only), A4 Phase 6 hardware run PASS #18. |
| Phase B | B0 MetricEnvelope #19, README fix #20 (#15 closed as superseded). B1 personal quiet load #21, B2 Lipponen RR + RMSSD jitter gate #22, B4 stage evidence bounds #23, B3 causal smart-alarm detector #24. All Lab toggles default off. |
| C1 alertness forecast | **Merged #25.** `analytics/AlertnessForecast.kt` (Åkerstedt–Folkard S+C+W), `ui/AnalyticsCards.kt` (`EnvelopeCard`, `AlertnessCard` on the Sleep tab, only while Shift-Work Mode is on). Abstains `missing_nights` unless each of the last 3 days has a main sleep. |
| C2 illness CUSUM | **Merged #26.** `analytics/IllnessCusum.kt`, Page CUSUM K=0.5 H=4 on RHR up / ln HRV down, card on Vitals beside the vitals monitor. |
| C3 PRSA DC, C4 SRI + IS/IV/L5/M10, C5 CVHR screen | **Not started in the app.** Engines and tests are drafted (not compiled, not in the build) in `docs/monolith/phase-c-drafts/`. Move each into `android/app/src/{main,test}/java/io/demonad/monolith/analytics/`, add its card/wiring, one PR each. Arithmetic in the tests was checked by a Python twin, not by Gradle. |

## Next

1. Finish C: C3 (PRSA row on Vitals, from the latest night's RR cleaned by B2), C4 (Sleep-tab card from stored sessions), C5 (default-off Lab toggle `monolith.lab.cvhrScreen`, copy says "screen, not diagnosis").
2. Phase D: percentile-of-you badges, overreaching conjunction (load ratio x multi-night RHR), non-causal wording.
3. Phase E: Tasker inbound buzz + outbound DOUBLE_TAP, weather context.
4. Always-row: lint re-enable, Kotlin 2.0 / AGP bump, only when upstream sync stops.

## Addy's hardware to-dos (WHOOP 4.0 + Galaxy S23 Ultra only)

- B3: 7 mornings with `monolith.lab.causalAlarm` ON. Compare log lines "Smart alarm (causal): detector fired at" vs "legacy watcher fired at" vs actual wake.
- B2: tune `JITTER_ACF1_FLOOR` (-0.40) from wear.
- Tag: from a local clone, `git fetch origin main && git tag legacy-edge-final 80b8a80 && git push origin legacy-edge-final` (the sandbox proxy blocks tag pushes).

## Gotchas found in Phase C

- Superseded (2026-12-11): cloud sessions now have the Android SDK. The environment setup script installs it at `/opt/android-sdk` (`platforms;android-35`, `build-tools;35.0.0`) and sets `ANDROID_HOME`; JDK is 21 locally, 17 in CI. All §7 checks run locally: run them before opening a PR, and treat `android.yml` as confirmation. A cold `--no-build-cache --rerun-tasks assembleFullDebug testFullDebugUnitTest` took 7m11s (6886 tests). Expect 21 local-only failures, both already under "Known issues": 18 Robolectric tests hit HTTP 429 from repo1.maven.org downloading `android-all-instrumented`, and 3 in `StrapLogArchiveTest` fail because the container runs as root. Any other failure is real.
- PRs are created as drafts; mark ready via `gh api -X POST repos/Demonad112/monolith/pulls/N/ccr/ready_for_review` before merging. Review requests to Demonad112 fail (PR author).

---

# MONOLITH v2: Handoff 7 (2026-12-10)

Read with `docs/monolith/MONOLITH_V2_PLAN.md`, `UPSTREAM.md` and `docs/monolith/PARITY_POLICY.md`. Replaces
Handoff 6's header and status table; the Handoff 6 body below is still current for Phases 4 to 5 and the shell.

## Where things stand

| Item | State |
|---|---|
| Phases 0 to 5 + five-tab shell | Merged (through PR #14). |
| Next-steps plan | "MONOLITH: Verified Next-Steps Plan & Spec (v1, 2026-12-10)" supersedes the earlier SPEC_PhaseA/PhaseB and audit documents. A1 (hygiene) merged as #16. A2 (DataWithheldDetector) merged as #17. A3 (v22 evidence) skipped on the 4.0. A4 (Phase 6 hardware run) merged as #18. B0 (MetricEnvelope) is the PR after it. Next: the Phase B modules from `SPEC_PhaseB_Core_Signal_Processing` (lipponen-rr-jitter-gate, personal-banister-load, sleep-stage-bounds, then causal-alarm-stager), each returning a `MetricEnvelope`. That spec is still "Proposed" with three open questions (D_net calibration, alarm wake rule, toggle defaults); settle them before each module. |
| A2: DataWithheldDetector | `io/demonad/monolith/ble/`. States `CLEAR`, `WITHHELD_UNKNOWN_CAUSE`, `PROBABLY_WITHHELD`. Inputs: upstream's `consecutiveEmptyOffloads` (streak, >= 3), `!trimAdvanced` (cursor stuck), `bankedNothingRaw`, `staleNewestSeen` (4.0 only), `LiveState.historySyncExperimental` (#580), `strapFirmware`, live HR. `PROBABLY_WITHHELD` needs a 5/MG with live HR plus the #580 flag or a stuck cursor. On the 4.0 only `WITHHELD_UNKNOWN_CAUSE` is reachable and it draws nothing: upstream's EmptySyncTracker / clock-lost banner already covers it. The monitor runs in `WhoopBleClient` and logs every state transition (always-on). One reader (`rememberDataWithheldState`) and one copy resolver (`dataWithheldCopy`) for DevicesSheet, Live and ConnectionHelp, pinned by `DataWithheldSingleResolverTest`. 5/MG states are unit-tested only. |
| B0: MetricEnvelope | `io/demonad/monolith/trace/MetricEnvelope.kt`. The one result shape for Phase B engines: `Value(value, method, status = TRUSTED/CALIBRATING, confidence 0..1?, evidence)` or `Abstain(reason, method, evidence)`. `AbstainReason` has a stable wire form (`code` or `code:k=v,...`, e.g. `need_baseline:have=2,need=3`) with `parse`, plus the spec's reasons (`jitter_rejected`, `off_wrist`, `stale_stream`, `missing_hr_or_accel`, `thin_coverage`, `warmup`). `gateOnBaseline` abstains below `need` without calling the computation (the "never fabricate a baseline" rule) and marks CALIBRATING until `trustedAt`. `traceLines()` gives one stable text form for FormulaTrace and strap logs. Pure, no wiring, no behaviour change; `MetricEnvelopeTest`. The name and shape are inferred from Phase B spec §5 ("structured result/abstention envelopes"), since the Verified Next-Steps Plan is not in the repo. |
| Upstream | `ryanbr/noop` `main` is still at the pinned `2a1de76` (checked 2026-12-10, including branches and tags). `tools/sync-upstream.sh` now exists. |
| Phase 6 (hardware) | **A4 recorded as PASS (user-reported), 2026-12-10.** WHOOP 4.0 + Samsung S23 Ultra; build `bf81c50` (= main `abd58e9`). Results: `docs/monolith/PHASE6_RESULTS_4.0.md`. Every row reported PASS with no per-row notes, bundles, drain numbers, screenshots or run-header values, so no issues were filed. 5/MG: every column N/A (no hardware); 5/MG data-withheld states are unit-tested only. Checklist section 6 covers the A2 detector. |
| Tag `legacy-edge-final` | Not on GitHub. Target is **`80b8a80`** (the legacy tip merged in `a086c1f`), not `869ea20`. From a local clone: `git fetch origin main && git tag legacy-edge-final 80b8a80 && git push origin legacy-edge-final` |
| Lint | Still off. |

## Standing rules for Phase A/B work

- New code under `io.demonad.monolith.*`, Android-only (parity policy).
- Scoring upgrades are `monolith.lab.*` toggles, default off, swapping the method at the existing seam.
- Hooks in `com.noop.*` are additive and get an `UPSTREAM.md` row in the same PR.
- Copy no OpenStrap (AGPL) code; implement from the cited papers.

---

# Handoff 6 (2026-12-07), carried

Read with `docs/monolith/MONOLITH_V2_PLAN.md` (the approved plan) and `UPSTREAM.md`. Replaces Handoff 5.

## Where things stand

| Item | State |
|---|---|
| Phases 0–3 | Merged (PRs Demonad112/monolith#2, #3, #4). |
| Phases 4–5 + Phase 6 run sheet | This PR (branch `claude/serene-johnson-q2mtj8`). |
| Phase 6 (hardware) | **Not run.** Needs a phone and strap. Run sheet: `docs/monolith/PHASE6_HARDWARE_CHECKLIST.md`. |
| CI gates | assembleFullDebug, testFullDebugUnitTest, Permission allowlist, Design tokens, **Vocabulary** (new). Lint still off. |
| Tag `legacy-edge-final` → `80b8a80` | Still not on GitHub (proxy refuses tag pushes). From a local clone: `git fetch origin main && git tag legacy-edge-final 80b8a80 && git push origin legacy-edge-final` |

## Phase 4: vocabulary (shipped)

- **What the strings actually said.** Upstream had already renamed WHOOP's Recovery / Strain / Sleep to
  **Charge / Effort / Rest**, so the live mapping is Charge→Readiness, Effort→Systemic Load,
  Rest→Restoration, plus Health Monitor/Illness→Drift Audit, Journal→Protocol Log, Backup→The Vault and
  NOOP→MONOLITH.
- **Generated overlay.** `ci/monolith_vocab.py` reads upstream `res/values/strings.xml` and writes
  `app/src/full/res/values/monolith_vocab.xml` (274 overrides by name; upstream file untouched).
  Rules, protected phrases and skip keys are at the top of the script.
  - Protected: WHOOP comparisons ("WHOOP's Recovery %", "Day Strain"), heart-rate recovery, interval
    rest, "Rest HR", battery "Charge it/your/before", "best-effort", "the NOOP project" (liability).
  - Skipped: `l10n_app_changelog_*` (upstream release notes and credits).
  - Credits appended to the How-it-works and Scoring-guide intros.
- **After any upstream sync:** `python3 ci/monolith_vocab.py --write`. The CI gate
  (`ci/check-vocabulary.sh`) fails while the overlay is stale, when a banned term survives in the merged
  English resources, or when the overlay isn't well-formed XML.
- **English only.** `resourceConfigurations += "en"`. Upstream's in-app language picker is hidden
  (`MonolithLocale.LANGUAGE_PICKER = false`) so it can't offer languages that render in English.
  `GermanLocalizationTest` reads source files, so it is unaffected.

### Phase 4 gap: hardcoded Kotlin labels (labels done, prose left)

`io.demonad.monolith.MonolithVocab.label(…)` is a Kotlin port of `ci/monolith_vocab.py`'s rules.
`MonolithVocabTest` applies it to every upstream string the overlay overrides and requires the overlay's
exact text, so the two can't drift. Wrapped (display call sites only, see `UPSTREAM.md` row 4b): section
headers, overlines, tile and stat labels, Compare / Lab Book / InsightsHub titles at draw time, Coupled and
Live-session status lines, widget "Open … to connect", the onboarding / settings / Today / gauge / PDF
wordmarks. Key uses are untouched.

**Still upstream wording (deliberately left):**
- Long explainer prose: `SettingsScreen` blurbs, `HowNoopWorksScreen`, `NotificationsSettingsScreen`,
  `DataSourcesScreen`, `AutomationsScreen`, `SmartAlarmScreen`, `ConnectionHelp`, `LabBookScreen`
  disclaimers, `TrendsReport` methods paragraph, `WhoopModelComparisonScreen`. Wrapping is mechanical
  (same mapper) but each is a multi-line concatenation; do it per file when a screen is restyled.
- Non-WHOOP device copy (`AddDeviceWizard`, `DevicesScreen` capability rows): gated off by `DeviceScope`.
- Diagnostics and shares: `LogExport`, `TestCentreScreen`, `TestCentreLiveReadouts`, email subjects and
  file names (`NOOP-trends-….pdf`). Upstream bug reports should keep upstream's names.
- `AppChangelog.kt`: upstream history, like `l10n_app_changelog_*`.
- Physiology / other meanings: interval "Rest", HR zone 1 "Recovery", "Day Strain" (WHOOP comparison).

## Phase 5: features (shipped)

| Feature | Where | Notes |
|---|---|---|
| FormulaTrace drawer | `io/demonad/monolith/trace/` | Today hero = Instruments, tap the matrix. **Readiness:** `RecoveryScorerTrace.recoveryTrace`, fed what `IntelligenceEngine.recomputeRecovery` feeds the scorer, with baselines from upstream's shared `AppViewModel.chargeBaselines` funnel. **Restoration:** `RestScorer.subScoreLine` on the `RestScorer.restFromDaily` path (the one that writes `sleep_performance`). If the trace disagrees with the ring (an imported day), the drawer says so. "Open contributors" goes to upstream's Charge breakdown. |
| Protocol Log | `io/demonad/monolith/protocol/` | Four Bool journal questions (Non-zero execution, Macro adherence, Stimulant cutoff, Shift variance), installed once at start-up (`monolith.protocolLog.v1`). Ordinary custom questions, so `EffectRanker` / dose-response rank them with no new math. Settings → MONOLITH → Restore. |
| Hypertrophy load | `io/demonad/monolith/load/` | **Experimental, default off, display-only.** 7-day volume load from imported Strength sessions vs the prior 28-day weekly mean. Shown on the instruments in the Hypertrophy phase. **Deviation from plan:** it does *not* augment TRIMP or feed Systemic Load (see below). |
| Shift-work mode | `io/demonad/monolith/shift/` | Settings → MONOLITH. Surfaces upstream's unused `CircadianEngine.planShift`. Reports, but doesn't change, the Daily cycle setting (warns on Midnight). |
| MONOLITH settings card | `io/demonad/monolith/settings/` | One call in `SettingsScreen` after Daily cycle. |
| Start-up hook | `io/demonad/monolith/MonolithBoot.kt` | Replaces the Phase 3 `TodayHeroPrefs.load` line in `MainActivity`. |

**Why Hypertrophy load doesn't change Systemic Load.** Upstream's `LiftMetrics` header and `AGENTS.md`
forbid converting typed sets into a cardiovascular-strain equivalent ("no validated public path", the
#194 lesson). Folding it into Systemic Load would also break plan §7.4, which expects values identical to
NOOP. It sits beside the score instead. Android has no lift-log reader (the `liftSession`/`liftSet`
tables are unused), so volume comes from the note `LiftingImporter` writes. `HypertrophyLoadTest`
round-trips the importer's own formatter to catch drift. Revisit with session-RPE once a lift log exists.

**Phase 5 follow-ups:**
1. **Done: FormulaTrace for Systemic Load and HRV.** Load shows upstream's own `effort score` funnel
   (`StrainScorer.scoreFunnelLine`): for today, the exact line from the live recompute that fed the ring;
   otherwise a recompute over the calendar day with the daily pass's parameters, flagged when it disagrees
   with the shown number. Plus the ACWR evidence from `ReadinessEngine` as of the day. HRV traces the
   Readiness HRV signal (ln value, Winsorized-EWMA baseline, sigma, z, flag), pinned to the engine's flag and
   evidence. The nightly RMSSD's own cleaning trace still needs raw R-R; the drawer points to Test Centre.
2. **Done: FormulaTrace on the Rings hero** via a "Formula trace" link under it (rings keep their taps).
3. **Done: Instruments on Live.** `MonolithLiveScreen` shows the Autonomic phase-space matrix and the
   dual-rail tension bars for the newest day, tapping through to Today. Both MONOLITH screens read today's
   Effort from one resolver, `ui/SystemicLoad.kt` (`rememberSystemicLoad`, the #402/#1001 live recompute
   moved unchanged out of `MonolithTodayScreen`), pinned by `SystemicLoadSingleResolverTest`. Upstream
   `TodayScreen` still runs its own copy of that recompute; lifting both into `AppViewModel` is optional
   cleanup, not a parity gap, since they share inputs and `StrainScorer.effectiveEffort`.

## UI redesign: MONOLITH five-tab shell (2026-12-07)

Source: the user's `monolith_biometric_telemetry_ui_prototype.html` (Android phone mock). Implemented in
`io/demonad/monolith/ui/`, hosted by a gated edit to `ui/AppRoot.kt` (see `UPSTREAM.md` row 7).

| Prototype | Implementation | Data source |
|---|---|---|
| Header: emblem, wordmark, strap pill, journal | `MonolithHeader` (+ grid button → upstream More) | `LiveState.connected/batteryPct` |
| Today: day strip, Charge/Strain/Sleep triad, brief, QRS strip, quick actions, 4 tiles, load card | `MonolithTodayScreen`: Readiness / Load / Restoration pillars | `DailyMetric`, live Effort via `StrainScorer.effectiveEffort` (same rule as upstream Today), `RestScorer.restFromDaily`, 30-night baselines in `MonolithReadouts` |
| Sleep: architecture, hypnogram, stage bars, smart alarm | `MonolithSleepScreen` | session `stagesJSON`, strap alarm via `nextSmartAlarmEpochSec` (one resolver, #2353) |
| Vitals: stress chart, clinical vitals, caffeine/hydration | `MonolithVitalsScreen`: **HRV 14-night trend** replaces the stress curve (no per-day stress series on `DailyMetric`; Stress screen linked) | `DailyMetric`, caffeine log, `HydrationStore` |
| Live: BLE console, zones, recent sessions | `MonolithLiveScreen` | `LiveState`, `activeWorkout`, `HrZones.timeInZone`, `workouts` |
| Coach: chat + prompt chips | `MonolithCoachScreen` | upstream `CoachViewModel` (same key, consent, streaming) |
| Sheets: journal, breathe, devices; splash | Protocol Log → upstream journal page; `BreatheSheet` (visual 4-4-4-4); `DevicesSheet`; `MonolithSplash` | registry + live state |
| Palette calibration | Settings › MONOLITH: Hybrid Tactical / Strict Obsidian | `MonolithSkin.mode` |

Deliberate departures from the mock:
- **Vocabulary:** MONOLITH terms (Readiness / Load / Restoration / Protocol Log), not the mock's
  Charge / Strain / Sleep / Journal, so the Phase 4 gate and the standing vocabulary hold.
- **"QRS stream" → "HR stream":** the strap sends HR and R-R, not an ECG waveform. The trace is paced to
  live HR and goes flat with no link (AGENTS.md: a readout may only assert what it can attribute).
- **No invented numbers:** sleep need/debt, circadian phase, "stress 0.6" and journal impact
  percentages in the mock have no on-device source in this form and are not shown.
- **Devices:** WHOOP straps only (standing device scope); no Polar/Oura row.

Not verified on a device: rendering, BLE behaviour on the Live console. Phase 6 run sheet applies.
Toggle Settings › MONOLITH › "MONOLITH layout" off to get upstream's bar back.

## Tests added

`FormulaTraceTest` (7: Readiness pinned to `IntelligenceEngine.recomputeRecoveryDaily` across 12 input
combinations; Restoration pinned to `RestScorer.restFromDaily`), `ProtocolLogTest` (3), `HypertrophyLoadTest` (3),
`ShiftWorkTest` (3).

## Open questions for the user

1. Light mode under Obsidian: keep it or go dark-only? (from Handoff 5)
2. ~~The Kotlin-literal sweep~~: labels done as their own PR; prose left (see Phase 4 gap).

## Known issues / gotchas (carried)

- Robolectric artifact downloads can 429 locally (`WhoopDatabaseUpgradeTest` fails locally only).
- `StrapLogArchiveTest`: 3 local-only failures (container runs as root). Don't "fix".
- Run `assembleFullDebug testFullDebugUnitTest` together on a cold tree (Room schema oracle).
- Lint is off. To restore it: `./gradlew lintFullDebug --write-locks`, check the lockfile diff is
  additions only, add a baseline, then re-add the step.
- Android string files: `'` must be `\'`. A heredoc that eats backslashes breaks aapt2 with "Can not
  extract resource". Check with `build-tools/34.0.0/aapt2 compile <file> -o /tmp/x/`.

## Local build environment

Unchanged from Handoff 5: SDK in the scratchpad (`platforms;android-35`, `build-tools;34.0.0`), Maven
Central mirror init script passed with `-I` (never committed), JDK 21 locally / 17 in CI. Use `gh api`;
`gh pr` is unavailable.

## Standing decisions (don't relitigate)

- Scope: network allowed; full haptics; widgets, Health Connect, HR rebroadcast, GPS in. **Devices: WHOOP
  4/5/MG only for now**; everything else gated, not deleted.
- License: PolyForm NC, personal use only.
- Code: Kotlin package stays `com.noop`; MONOLITH code in `io/demonad/monolith/`; prefer overlays; every
  upstream-path edit gets an `UPSTREAM.md` row.
- Design: Obsidian default, tokens only, upstream data colours.
- Process: one PR per phase or concern; merge commits, never squash.
