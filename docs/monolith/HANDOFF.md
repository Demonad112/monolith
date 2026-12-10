# MONOLITH v2: Handoff 7 (2026-12-10)

Read with `docs/monolith/MONOLITH_V2_PLAN.md` (the approved plan) and `UPSTREAM.md`. Replaces Handoff 6.
Handoff 7 adds the close-out plan ("Next" below) and the next two feature batches. Everything after
"Next" is carried from Handoff 6.

## Where things stand

| Phase | State |
|---|---|
| 0 Re-base on NOOP 12.1 | Done (PR Demonad112/monolith#2). Tag `legacy-edge-final` → `80b8a80` still not on GitHub (proxy refuses tag pushes). From a local clone: `git fetch origin main && git tag legacy-edge-final 80b8a80 && git push origin legacy-edge-final` |
| 1 Identity + permission gate | Done |
| 2 Device scope (WHOOP only) | Done |
| 3 Obsidian skin, instruments, widgets | Done |
| 4 Vocabulary | Done for strings + Kotlin labels. **Gap:** long explainer prose (list under "Phase 4 gap"). |
| 5 FormulaTrace, Protocol Log, Hypertrophy, Shift, five-tab shell | Done (PRs #11–#14) |
| 6 Hardware validation | **Complete** (user sign-off 2026-12-10: runs well on the user's phone). `PHASE6_HARDWARE_CHECKLIST.md` kept for future regression runs. |
| 7 Upstream sync process | **Not started.** No `tools/sync-upstream.sh`; still pinned at `ryanbr/noop` `2a1de76`. |
| 8 Kotlin 2 / module split / delete gated code | Deferred by design: only if syncing stops or Play distribution is needed. |
| Plan §7–8 leftovers | Lint off in CI; no signed-release pipeline (update check points at Releases that don't exist yet); `MONOLITH_SPEC.md` v2 not written; light-mode question open. |
| CI gates | assembleFullDebug, testFullDebugUnitTest, Permission allowlist, Design tokens, Vocabulary. Lint off. |

## Next: finish V2 (one PR each, in order)

Each PR is one concern, merge commits, CI green before the next. All are sized for a single Sonnet session.

1. **PR A: Phase 7 sync tooling.** `tools/sync-upstream.sh <newSHA>`: fetch `ryanbr/noop`, diff
   `android/` from the SHA pinned in `UPSTREAM.md` to `<newSHA>`, apply with a 3-way merge
   (`git apply -3` or a subtree-style merge), then run `python3 ci/monolith_vocab.py --write`, print the
   `UPSTREAM.md` touched-file rows as a conflict checklist, and run
   `./gradlew assembleFullDebug testFullDebugUnitTest`. Update the "Sync procedure" section of
   `UPSTREAM.md`. Acceptance: a dry run against the pinned SHA is a no-op.
2. **PR B: first real sync** to current `ryanbr/noop` HEAD using PR A. Read upstream `CHANGELOG.md`
   first; list BLE changes in the PR body. Resolve hot spots (`app/build.gradle.kts`, `PaletteTokens.kt`,
   English `strings.xml`, `AddDeviceWizard.kt`, `UpdateCheck.kt`, `AppRoot.kt`, `SettingsScreen.kt`).
   Bump the pinned SHA. After merge: a short on-phone smoke check (connect, live HR, offload, alarm).
3. **PR C: CI + release.**
   - Lint: `./gradlew lintFullDebug --write-locks`, check the lockfile diff is additions only, add
     `lint-baseline.xml`, re-add the step in `.github/workflows/android.yml`.
   - `release.yml` (tag-triggered + dispatch): signed release APK from `keystore.properties` built from
     GitHub secrets, published to `Demonad112/monolith` Releases so `update/UpdateCheck` finds it. Never
     commit the keystore.
4. **PR D: docs + vocabulary close-out.**
   - Write `MONOLITH_SPEC.md` v2 per plan §8.
   - Phase 4 prose sweep: wrap the screens listed under "Phase 4 gap" with `MonolithVocab.label`
     (one commit per file; `MonolithVocabTest` must stay green).
   - Light mode decision. **Recommendation: dark-only under Obsidian, light kept for other presets**
     (OLED is the identity; other presets remain selectable). Needs the user's yes.
   - Optional: lift the duplicated Effort recompute (upstream `TodayScreen` + `ui/SystemicLoad.kt`) into
     `AppViewModel`; keep `SystemicLoadSingleResolverTest` passing.

V2 is complete when PRs A–D are merged.

## Batch 1: improvements to existing features (ranked)

| # | Improvement | Why / guardrail |
|---|---|---|
| 1 | **Hypertrophy load → session-RPE** (sRPE × minutes, Foster). Add an Android lift-log reader on the unused `liftSession`/`liftSet` tables, RPE entry per session. | Gives load a validated, published method. Stays display-only; never folded into Systemic Load (#194 / plan §7.4). |
| 2 | **Protocol Log effect cards on Today**: `EffectRanker` / dose-response result per question (delta, n, interval). | No new math. Hide a card below the engine's minimum n rather than show a weak effect. |
| 3 | **Per-day stress series**: persist `DaytimeStress` daily so Vitals shows the mock's stress curve from real data. | Additive Room migration + test; parity note if the Swift side lacks it. |
| 4 | **FormulaTrace Sleep tab**: bind `SleepStagerTrace` (stage evidence) + nightly RMSSD cleaning where raw R-R is stored. | Trace must pin to the scorer output (same pattern as `FormulaTraceTest`). |
| 5 | **Shift-work mode, active**: per-shift-block baselines and optional auto-switch of Daily cycle at shift start. | Default off; report-only behaviour stays the default. |
| 6 | **Drift Audit MONOLITH screen**: illness / drift signals as instruments with evidence lines. | A readout may only assert what it can attribute. |

## Batch 2: new features (ranked)

| # | Feature | Notes |
|---|---|---|
| 1 | **Physique prep mode**: bodyweight + macro log, cut / bulk / peak-week phases, Readiness and Restoration flags against phase and energy availability. | Local, display-only flags. Pairs with Protocol Log "Macro adherence". |
| 2 | **Shift roster import (ICS)**: a rotating-shift calendar drives shift mode, smart-alarm window and wind-down timing. | File import only (SAF), no calendar account. |
| 3 | **Encrypted Vault**: passphrase AES-GCM `.noopbak`, scheduled to a user-owned target (SAF folder / WebDAV / Syncthing dir). | Plain `.noopbak` import stays compatible with NOOP. |
| 4 | **Self-hosted telemetry export**: Influx line protocol / Prometheus remote-write on the existing one-way push path, plus a Grafana dashboard JSON in `docs/`. | Push-only, user-configured endpoint, default off (#1314 boundary). |
| 5 | **Automation intents**: opt-in local broadcasts of Readiness / Load / live HR for Tasker or Home Assistant. | Permission-protected broadcast; allowlist gate must stay green. |
| 6 | **Weekly MONOLITH brief**: PDF + widget with trends, Protocol Log effects, ACWR, and only sourced figures. | Builds on upstream `TrendsReport` / weekly digest. |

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
