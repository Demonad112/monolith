# MONOLITH: Verified Next-Steps Plan & Spec (v1, 2026-12-10)

Plan only. Nothing was edited, committed or pushed. This replaces the four uploaded documents as the working spec. Those documents were cross-checked against `Demonad112/monolith@a902e47`, the `Demonad112/edge` fork (OpenStrap Flutter history up to `75059a1`, then your Kotlin rewrite) and upstream `ryanbr/noop` #2890.

---

## 0. Context

The four uploaded documents (deep-research report, architecture audit, Phase A spec, Phase B spec) proposed a Phase A–E roadmap of OpenStrap-informed upgrades. I checked each claim against the code before deciding what to build. Their direction is right: keep NOOP-based MONOLITH, implement clean-room from papers and protocol facts, and copy no AGPL code. But about a third of their specifics are wrong, already done, or not feasible as written. This plan keeps what holds and re-scopes the rest.

## 1. Verification results: what the docs got wrong or missed

| # | Doc claim | Verified reality (file evidence) | Decision |
|---|---|---|---|
| 1 | Firmware guard keyed on fw ≥ 50.42.1.0, with "critical" at 50.43.x | Evidence (noop#2890, OpenStrap README checked Nov 9) is **community observation**. 50.43.1.0: token-gated, no history, no live data. 50.43.2.0: history stops, live HR/RR still work, cause unproven. A WHOOP 4.0 with an expired membership (#2736) shows the same symptom. OpenStrap itself only raises "firmware **probably** holding back data" when **fw prefix 50.43 AND a data-starvation flag** are both true. MONOLITH's 5/MG firmware offset is pinned to one 50.38.1.0 capture (`protocol/FirmwareGateDiagnostic.kt`). | Rebuild as an **evidence-gated data-withheld detector** plus a static preventive advisory, not a version-only alarm (§3 A2). |
| 2 | Event 32 = 32-byte wear-detect body, state 3 = off-body | Unverifiable here: OpenStrap edge never uses Event 32, and the protocol repo is AGPL and not in the fork. MONOLITH **already** tracks off-wrist via `WRIST_ON(9)/WRIST_OFF(10)` → `LiveState.worn` (`WhoopBleClient.kt:9185`) and `AnalyticsEngine.offWristIntervals` (`:87`). The spec's sample decoder (`body[0]`/`body[1]`) is a guess. | **Dropped** (your call). Existing WRIST_ON/OFF covers it. |
| 3 | Add v22 WHOOP 5 decoding | Not decoded (`HistoricalStreams.kt:359` maps `{16,18,20,21,26}`), but unknown versions are **already archived** via `RawHistoryArchive` before trim, so no data is lost. We have no verified layout. | **Evidence-first**: count v22 records in your archive. Decode only if your strap emits them, using a layout re-derived as an "unvalidated candidate" per CONTRIBUTING. |
| 5 | HRV needs 5-min aggregation + RR coverage (deep research) | **Already present**: 5-min windows (`SleepStager.sessionHrvWindows`), `classifyCoverage` verdicts and over-count refusal (`HrvAnalyzer.kt:349-561`). The real gap is artifact classification (Malik 20% only, `HrvAnalyzer.kt:48`). | Do Lipponen classification + jitter gate only (§4 B2). |
| 6 | Strain has no quiet-waking subtraction | Banister mode (pref `noop.banisterEffort`, default off) **already subtracts a fixed population 0.10 HRR** (`StrainScorer.kt:111-140`). The pinned upstream commit just added sex-specific Banister multipliers. | The module becomes "replace the fixed 0.10 with a personal quiet-waking HRR", reusing StrainScorer's coefficients and its 0–100 mapping. |
| 7 | Systemic Load toggle via single resolver is enough | `SystemicLoad.kt` covers Today and Live only. ACWR, monotony and CTL/ATL (`ReadinessEngine`, `TrainingLoadEngine`) read the **stored** daily Effort. A display-only switch would make the displayed Load and the Load inside Readiness disagree, which breaks the AGENTS.md "two readouts" rule. | Hook at the **computation seam**: Banister's fixed `banisterSedentaryHRR = 0.10` becomes a parameter, so stored, displayed and ACWR Load all agree (§4 B1). |
| 8 | Causal stager replaces `SleepWindowWatcher` using 90-min trailing HR, RR SDNN, ENMO, LDA REM/NREM | The watcher is fed **live HR only, inside the window** (`WhoopConnectionService.kt:~640-685`). There is **no live gravity stream** (not in `LiveState`) and no pre-window history. Even OpenStrap's live smart-wake does **not** use its causal stager (offline only) and cites wearable staging κ 0.21–0.53. | Re-scope to a **causal arousal detector**: a pre-window backfill seeds the night history, then live HR/RR plus stored gravity drive it, with abstention. REM/NREM discrimination is deferred. |
| 9 | SleepStagerV2 exposes per-epoch margins | **False.** Emissions are private and discarded, and the two-pass Viterbi returns only `List<StageSegment>` (`SleepStagerV2.kt:71-157, 620-654`). A Swift twin exists (656 LOC). | Additive upstream hook: a forward-backward posterior API alongside `stageSession`, with byte-identical labels pinned by a test (§4 B4). |
| 10 | Swift parity required? | `UPSTREAM.md:17-20,40`: MONOLITH ships Android only. Swift stays as test oracles. Upstream analytics edits still update the twin (`UPSTREAM.md:46`). | Codify: `io.demonad.monolith.*` is Android-only with no twin. Any edit to `com.noop.analytics/protocol` either updates the Swift twin or records an explicit exemption in UPSTREAM.md. |
| 11 | Hygiene items | All confirmed: README:8 "Status: Phase 0"; UPSTREAM.md:45/47 duplicate row; tag missing locally **and** on origin (proxy refuses tag pushes); `MONOLITH_V2_PLAN.md:5` stale, and `:156` names the wrong tag target `869ea20` (the correct one is **`80b8a80`**, the legacy tip merged in `a086c1f`); lint off; `tools/sync-upstream.sh` never created. | Phase A1. |
| 12 | Phase 6 hardware gate | Not executed. Every 4.0 and 5/MG column is blank. | Phase A4. |
| 13 | Edge fork as a reference | HEAD is your own ~5.4k LOC Kotlin rewrite (from NOOP Swift, under an AGPL LICENSE file). OpenStrap `analytics`/`protocol` are **pinned git deps, never vendored**, so none of that source is in the fork. Useful facts from `75059a1`: lockout detection logic, smart-wake design, Tasker token gate, metric-tier display rules. | Use for facts and UX concepts only. Nothing from the Kotlin rewrite is needed: MONOLITH's equivalents are stronger. |

**Licensing stance (unchanged, sharpened):** copy no AGPL expression. Algorithms and design ideas (net TRIMP above quiet, stage bounds, wear-state semantics) are not copyrightable expression; implement them fresh from papers and credit the idea in `ATTRIBUTION.md`. This is not legal advice. For reading OpenStrap during build, the rule is: read for facts and thresholds, close the tab, write from the paper.

---

## 2. Architecture decisions (my calls)

1. **Toggle-swap, not shadow.** Each scoring upgrade sits behind one `monolith.lab.*` toggle (default OFF). When ON, it replaces the incumbent at the existing seam, and FormulaTrace shows only the active method. There is no side-by-side UI and no dual compute. Validate by wearing it with the toggle ON; flip it back if the numbers look wrong.
2. **One shared result envelope, built first.** `io.demonad.monolith.trace.MetricEnvelope<T>` holds `value?`, `tier` (MEASURED / DERIVED / ESTIMATE / RELATIVE), `confidence 0..1`, `inputs`, `abstain: AbstainReason?` (e.g. `NeedBaseline(have, need)`, `ThinCoverage`, `Stale`, `OffWrist`, `JitterRejected`), and `trace: List<TraceRow>`. Every new engine returns it. Display rules: no value → "—"; NeedBaseline → "Need N more nights"; ESTIMATE → beta badge. Upstream code is not retrofitted.
3. **Toggles** live in `MonolithSettingsCard` under a "MONOLITH Lab" group, as `monolith.lab.*` keys in `noop_prefs` (the existing pattern in `MonolithSkin.kt:29-63`), not in upstream `PuffinExperiment`. Toggles are not added to the `.noopbak` whitelist (avoids a cross-platform contract change).
4. **Upstream touch discipline.** Edits to `com.noop.*` are minimal, additive hooks. Each gets an UPSTREAM.md row in the same PR and either updates the Swift twin or states "Android-only, no twin". Never change default scoring of upstream engines.
5. **Upstream sync before Phase A2.** ryanbr/noop main shows nothing after `2a1de76`, but a user reports build 12.3.9 (458), so upstream may be ahead of what's visible. Run the Phase 7 sync check first so we don't duplicate a lockout or v22 fix.

---

## 3. Phase A: Hygiene, Lockout Detector, Hardware Gate (≈3–5 days + wear time)

One PR per item, merged with merge commits.

**A1 `hygiene`**
- README: update status and remove the false "preserved at tag" wording until the tag exists.
- `UPSTREAM.md`: delete line 47 (keep 45, the fuller row).
- `MONOLITH_V2_PLAN.md`: status header; fix `:156` to `80b8a80`.
- `HANDOFF.md`: write Handoff 7 (now `archive/HANDOFF.md`; `STATE.md` is the state file).
- New `docs/monolith/PARITY_POLICY.md`: decision 10 above.
- Create `tools/sync-upstream.sh` (Phase 7 promised it).
- The tag must be pushed by you locally: `git tag legacy-edge-final 80b8a80 && git push origin legacy-edge-final`.

**A2 `data-withheld-detector`** (replaces "firmware-lockout-guard")
- New `io/demonad/monolith/ble/DataWithheldDetector.kt`, pure. Inputs: device family, firmware string, consecutive "nothing-banked" offload count, live-HR-flowing flag, last-record age, stuck-cursor flag. Output: one resolved state:
  - `NONE`
  - `ADVISORY`: any 5/MG; static "don't reconnect to the official WHOOP app or let it update firmware".
  - `CERT_FIRMWARE_INFO`: 5/MG with fw ≥ 50.42.1.0 and data still flowing.
  - `PROBABLY_WITHHELD`: 5/MG with fw prefix 50.43 **and** ≥ 3 nothing-banked syncs **or** a stuck cursor.
  - `WITHHELD_UNKNOWN_CAUSE`: starvation without a firmware match, including WHOOP 4 (the #2736 pattern). Defers to upstream's existing `EmptySyncTracker` / clock-lost copy, and does not show a second banner.
- Copy is hedged ("probably"), states that saved data is safe, and clears automatically once records are banked.
- **Single resolver**: DevicesSheet, Live and ConnectionHelp all read `rememberDataWithheldState()`. Add a source-guard test modelled on `SystemicLoadSingleResolverTest`.
- Hooks: read-only taps on the offload outcome (`Backfiller`) and `EmptySyncTracker`. Find where `outcome=nothing-banked` is logged and expose that count. Always-on rare-event log line on each state transition (AGENTS.md diagnostic rule).
- Firmware parse: tolerant semver of 4 numeric parts. Malformed → treated as unknown, never a crash.
- Tests: version edges (50.41.x, 50.42.1.0, 50.43.1.0, 50.43.2.0, 51.x, blank, "abc"), the starvation × firmware truth table, and clearing on a banked record.

**A3 `v22-evidence`**
- Add a Test Centre readout: counts of archived unknown WHOOP 5 record versions.
- Decide on decoding only if v22 appears on your strap. Skip entirely on WHOOP 4.

**A4 `phase6-hardware-gate`**
- Run `PHASE6_HARDWARE_CHECKLIST.md` (link, haptics, alarms, bridges, MONOLITH layer).
- Add new rows: detector state seen; smart-alarm log lines.
- Archive the Test Centre bundle.

---

## 4. Phase B: Signal-processing upgrades, toggle-swap (≈2 weeks)

Build order: B0 → B1 → B2 → B4 → B3. B3 last because it touches live alarm behaviour.

**B0 `metric-envelope`** (decision 2). Pure Kotlin plus tests. No UI.

**B1 `personal-quiet-load`** (toggle `monolith.lab.personalQuietLoad`; only takes effect with Banister mode on)
- `analytics/PersonalQuietLoad.kt`:
  - `dailyQuietWakingHrr` = median per-minute %HRR over worn waking minutes. Use the existing HRmax/RHR inputs StrainScorer uses. Null if > 0.40 or waking coverage is thin.
  - `personalQuietHrr` = median of the prior 28 days. Abstain below 3 days; calibrating at 3–6; trusted at ≥ 7.
  - Net TRIMP, with `trimp(h) = h·a·e^{b·h}` per minute using **StrainScorer's existing sex coefficients**:
    - living block (h < 0.40): `max(0, Σ[trimp(h_t) − trimp(q)])`. Quiet minutes may offset other living minutes.
    - exercise block (h ≥ 0.40): `Σ[trimp(h_t) − trimp(q)]`. Never debited.
  - Map to 0–100 with **StrainScorer's existing log mapping**, so the axis means the same thing. Do not import OpenStrap's 0–21 scale (this answers Phase B Open Question 1).
- Upstream hook (smallest seam): `StrainScorer`'s Banister path takes `sedentaryHrr: Double = banisterSedentaryHRR`, plus the net-block rule as an opt-in parameter. The caller that computes the stored daily Effort passes the personal `q` when the toggle is ON, so stored Effort, displayed Load and ACWR/CTL all agree. While q abstains (< 3 days), the caller uses the default 0.10. Default args keep upstream output byte-identical.
- Surface: Load tab rows `q`, baseline days, exercise/living/net TRIMP, final score.
- Tests: abstention ladder, block invariance (quiet minutes never reduce exercise), coefficient pairs, monotonicity, default-args byte-identity, and Load-tab trace parity.
- Turning the toggle on/off doesn't rewrite past days. Note that in the UI, or offer a recompute.

**B2 `rr-artifact-classifier` + `jitter-gate`** (toggle `monolith.lab.lipponenRr`)
- `analytics/RrArtifactClassifier.kt` (Lipponen & Tarvainen 2019):
  - dRR and mRR series with a 91-beat quartile-deviation threshold `5.2·QD`.
  - Labels: NORMAL / ECTOPIC / MISSED / EXTRA / LONG / SHORT.
  - **My correction to the spec:**
    - For RMSSD, *exclude* successive differences touching any non-NORMAL beat. Never spline-interpolate, because interpolation smooths RR and biases RMSSD down.
    - Apply only exact fixes: split a MISSED beat when RR/2 ≈ local median; merge an EXTRA beat when the sum ≈ local median.
    - Any run of ≥ 2 consecutive artifacts → segment break. Reuse the existing gap-aware RMSSD path.
- `analytics/RmssdJitterGate.kt`:
  - Lag-1 ACF of cleaned successive differences per 5-min window. White noise differenced gives ACF1 ≈ −0.5.
  - If ACF1 < `JITTER_ACF1_FLOOR` (named constant, initial −0.40, tuned from wear), compute a 64-beat Hann Welch PSD over 0.15–0.50 cycles/beat. A coherent peak counts as RSA → `EXEMPT_RSA`; a flat spectrum → `REJECTED_JITTER`.
  - Rationale: RSA at high breaths-per-beat also drives ACF1 negative, which is why the spectral exemption exists.
- Upstream hook: an optional cleaner parameter on the per-window RMSSD in `HrvAnalyzer` / `SleepStager.sessionHrvWindows`, defaulting to Malik. When the toggle is ON, the nightly HRV that gets stored (and feeds Readiness) uses Lipponen plus the gate. The HRV tab shows the active method and `nInput/nClean/nEctopic/nMissed/nExtra/nRuns/acf1/verdict`.
- Tests: clean sinus has 0 false positives; injected ectopic, missed and extra beats are each classified correctly; a 5-beat burst becomes a gap; white noise is rejected; a 0.25 Hz RSA sinusoid is exempt. **Recover multiple injected RMSSD values**, not one.

**B4 `sleep-stage-bounds`** (display-only, default ON)
- Upstream hook in `com/noop/analytics/SleepStagerV2.kt`: an additive `stageSessionPosteriors()` that runs **forward-backward** over the same private emissions and transitions. It returns a per-epoch posterior vector and a covered flag.
- Test: `stageSession()` output is byte-identical before and after the hook.
- UPSTREAM.md row: Android-only, no Swift twin; the reason is MONOLITH's Android-only parity policy.
- `analytics/SleepStageBounds.kt`, per stage s:
  - `lo[s]` = epochs whose Viterbi label is s with posterior ≥ 0.80;
  - `hi[s]` = `lo[s]` + ambiguous epochs where posterior(s) ≥ 0.20 + uncovered epochs;
  - `expected[s]` = Σ posterior(s).
  - Invariant: `0 ≤ lo ≤ point ≤ hi ≤ duration`.
- Abstains when V2 is off (`noopExperimentalSleepV2`, default true).
- UI: `[lo–hi min]` on MonolithSleepScreen stage rows and in the Restoration trace, with the label "Evidence bound, not a clinical confidence interval".

**B3 `causal-arousal-detector`** (replaces the watcher's decision only, opt-in)
- Toggle `monolith.lab.causalAlarm`.
- **Pre-window seed:** at `windowStart − 45 min`, request a normal offload so tonight's 1 Hz HR/RR/gravity is in Room. Reuse the existing Backfiller with no new commands. If the offload fails, the detector abstains and the legacy watcher stays live as a fallback.
- `alarm/CausalArousalDetector.kt`: an immutable state machine over 30 s epochs, past-only:
  - HR above the night's p10 baseline (from the seeded history), with a persistence requirement;
  - RR-derived short-window RMSSD drop;
  - gravity motion from stored samples, if they're fresh;
  - journal confounders optional later.
  - Outputs `AROUSED(runSec, conf)`, `SETTLED`, `ABSTAIN(OffWrist | Stale>60s | Warmup | ThinCoverage)`.
- Fires only through the existing `SmartAlarmScheduler.advanceTo`, which already clamps to [windowStart, deadline] and only moves earlier. The hard `setAlarmClock` and the strap firmware alarm stay untouched.
- Tests:
  - **prefix-invariance property**: output at t is identical regardless of appended data;
  - each abstention reason;
  - "never later than deadline" via the scheduler contract;
  - no fire on a flat stream.
- Hardware validation: 7 mornings of log lines comparing detector fire time vs. legacy watcher vs. actual wake.
- REM/NREM classification is deferred until there are PSG-labelled data (which we don't have).

---

## 5. Later phases, re-prioritised for how you use it (shift work, physique training)

| Phase | Item | Why / condition | Status |
|---|---|---|---|
| C1 | Alertness forecast (Åkerstedt–Folkard three-process) in Shift-Work Mode | High value for you. Builds on `ShiftWork.kt` and `CircadianEngine`. Shows a unitless trough window, abstains on missing nights, and refuses safety claims. | Done #25 |
| C2 | Illness CUSUM (Page 1954) under Drift Audit | Catches sub-threshold RHR/HRV creep. Additive beside `IllnessSignalEngine`. | Done #26 |
| C3 | PRSA deceleration capacity (Bauer 2006) | Cheap, robust, uses all-night RR. New metric row in the HRV tab. Depends on B2. | Done #28 |
| C4 | Phillips SRI + IS/IV/L5/M10 | Simple, uses stored sessions. Sleep tab card. | Done #29 |
| C5 | CVHR apnea screen (Hayano 2011) | Default-off. Labelled "screen, not diagnosis". Needs B2. | Done #30 (Lab, off) |
| D | Percentile-of-you badges, overreaching conjunction (load ratio × multi-night RHR) | Uses the envelope. Non-causal wording. | Done #31, #34 |
| E | Tasker inbound buzz (per-install token, explicit package, 1.5 s rate limit) + outbound DOUBLE_TAP; weather context (network is allowed per V2 Decision 1) | Power-user value. BLE write goes through the existing curated buzz command only. | E1 #34, E2 #37; hardware evidence open (V2, V3) |
| F1 | Lab toggle `monolith.lab.hrvSws`: nightly RMSSD from SWS-staged 5-min windows, fallback to pooled whole-night, abstain on thin coverage | Method cited to papers (Herzig et al. 2017), not to the my-whoop audit. | Done (Lab, off) |
| F2 | Running VO2max (Lab, off): ACSM running equation + HR-VO2 fit from GPS running workouts | Replaces the earlier "D-defer" row; beside upstream's non-exercise estimate, not replacing it. Depends on V3. | Open (STATE) |
| F3 | 100 Hz pedometer: spike first, report only | Needs a raw IMU stream (battery cost). Drop if it needs a new BLE command. | Open (STATE), may be dropped |
| Always | Lint re-enable (L1), Kotlin 2.0 / AGP bump (L2) | Phase 8, only when upstream sync stops. | Open (STATE) |

Status and ordering live in `docs/monolith/STATE.md` "Open, in order"; this table is the rationale.

---|---|---|
| C1 | Alertness forecast (Åkerstedt–Folkard three-process) in Shift-Work Mode | High value for you. Builds on `ShiftWork.kt` and `CircadianEngine`. Shows a unitless trough window, abstains on missing nights, and refuses safety claims. |
| C2 | Illness CUSUM (Page 1954) under Drift Audit | Catches sub-threshold RHR/HRV creep. Additive beside `IllnessSignalEngine`. |
| C3 | PRSA deceleration capacity (Bauer 2006) | Cheap, robust, uses all-night RR. New metric row in the HRV tab. Depends on B2. |
| C4 | Phillips SRI + IS/IV/L5/M10 | Simple, uses stored sessions. Sleep tab card. |
| C5 | CVHR apnea screen (Hayano 2011) | Default-off. Labelled "screen, not diagnosis". Needs B2. |
| D | Percentile-of-you badges, overreaching conjunction (load ratio × multi-night RHR) | Uses the envelope. Non-causal wording. |
| D-defer | Running VO2max, 100 Hz pedometer | Low value for physique training. The pedometer needs a raw IMU stream (battery cost). |
| E | Tasker inbound buzz (per-install token, explicit package, 1.5 s rate limit) + outbound DOUBLE_TAP; weather context (network is allowed per V2 Decision 1) | Power-user value. BLE write goes through the existing curated buzz command only. |
| Always | Lint re-enable, Kotlin 2.0 / AGP bump | Phase 8, only when upstream sync stops. |

---

## 6. Critical files

- **New** (`android/app/src/main/java/io/demonad/monolith/`):
  - `trace/MetricEnvelope.kt`
  - `ble/DataWithheldDetector.kt`
  - `analytics/{PersonalQuietLoad, RrArtifactClassifier, RmssdJitterGate, SleepStageBounds}.kt`
  - `alarm/CausalArousalDetector.kt`
  - plus tests under `android/app/src/test/java/io/demonad/monolith/...`
- **Extend:**
  - `trace/{FormulaTraceDrawer, LoadHrvTrace, FormulaTrace}.kt`
  - `ui/{MonolithSleepScreen, MonolithLiveScreen, MonolithSheets}.kt`
  - `settings/MonolithSettingsCard.kt`
- **Upstream hooks (UPSTREAM.md rows):**
  - `com/noop/analytics/SleepStagerV2.kt` (posteriors API)
  - `com/noop/analytics/StrainScorer.kt` (sedentary-HRR parameter) + the daily-Effort caller
  - `com/noop/analytics/HrvAnalyzer.kt` / `SleepStager.sessionHrvWindows` (cleaner parameter)
  - `com/noop/ble/WhoopConnectionService.kt` (detector selection + pre-window offload)
  - Backfiller / `EmptySyncTracker` (expose nothing-banked count)
- **Reuse:**
  - `StrainScorer` (coefficients, 0–100 map)
  - `HrvAnalyzer` (gap-aware RMSSD, `classifyCoverage`)
  - `SleepStager.sessionHrvWindows`
  - `SmartAlarmScheduler.advanceTo`
  - `SystemicLoadSingleResolverTest` (pattern for the new source-guard tests)
  - `RawHistoryArchive`
  - Test Centre logging

## 7. Verification

- Every PR: `cd android && ./gradlew --no-build-cache --rerun-tasks assembleFullDebug testFullDebugUnitTest`, then `bash ci/check-design-tokens.sh`, `bash ci/check-vocabulary.sh`, `bash ci/check-permissions.sh`.
- With all Lab toggles OFF, the existing suite (798 test files) passes unchanged. The byte-identity tests (`stageSession`, StrainScorer default args, HRV default cleaner) also pass.
- Real-world check: wear with each toggle ON; if the numbers look wrong, flip it OFF.
- BLE-path items (A2 hooks, B3): hardware log evidence from the strap, stated in the PR.

---

## 8. Kickoff prompt

Use the "Resume prompt" at the bottom of `docs/monolith/STATE.md`, and name the item from its "Open, in order"
table. The earlier kickoff prompt (pinned to `main @ a902e47`) is superseded.
