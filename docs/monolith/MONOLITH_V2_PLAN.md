# MONOLITH v2: Plan to Rebuild MONOLITH on NOOP 12.1 (Live Features)

**Repos:** `Demonad112/monolith` (target), `Demonad112/noop` (v0.1 snapshot), `ryanbr/noop` (upstream source of the APK), `Demonad112/edge` (reference only)
**Reference binary:** `NOOP-android-v12.1.0.apk` (`com.noop.whoop.staging`, versionName 12.1.0-staging, versionCode 558)
**Date:** 2026-12-07 · **Status:** approved; Phases 0 to 5 merged, Phase 6 (hardware) pending. Next steps: see `docs/monolith/HANDOFF.md`.

---

## 1. Context

You want MONOLITH to work like the NOOP v12.1 Android APK: live strap features, haptics, automations, widgets, the full screen set. Today MONOLITH is far from that. Rebuilding it from the APK's real source tree and then applying MONOLITH's identity on top is the fastest and lowest-risk way to get there.

### Decisions locked in Q&A
| # | Decision | Effect |
|---|---|---|
| 1 | **Network allowed** | Remove the zero-INTERNET rule and the CI audit. Keep the AI Coach (BYO key), update check, Hevy, self-hosted push and backup sync. |
| 2 | **Haptics ban lifted (full set)** | Strap buzz, firmware smart alarm, double-tap actions, Breathe/Intervals cues, live-session zone cues, notification and call buzz. |
| 3 | **Extras: all four** | Glance widgets, Health Connect (read and write-back), HR rebroadcast (BLE peripheral), GPS live workouts. |
| 4 | **Devices: WHOOP 4/5/MG + standard HR straps** | Hide Oura, Polar PMD, Mi Band, Amazfit, Garmin-watch and FTMS gym equipment. |
| 5 | **License: personal / non-commercial** | Port NOOP source directly under PolyForm Noncommercial 1.0.0. |
| 6 | **Base: rebase on NOOP, then rebrand** | Upstream `android/` becomes MONOLITH's codebase. MONOLITH changes sit in a thin layer on top. |
| 7 | **UI: NOOP layout with the MONOLITH skin** | NOOP screens and navigation, the Obsidian OLED theme, MONOLITH vocabulary and FormulaTrace drawers. |

---

## 2. Findings

### 2.1 The APK and its source (facts)
- I decompiled the APK in the scratchpad (androguard). It has 8,254 `com.noop` classes and 4 dex files (~62 MB). Code is unminified; resource names are obfuscated.
- The APK's update checker points at `api.github.com/repos/ryanbr/noop/releases/latest`.
- `ryanbr/noop` HEAD `2a1de76` (2026-10-26) has `versionName 12.1.0` and `versionCode 558`. **It is the exact source of your APK.**
  - `android/`: 1,322 Kotlin files, ~315k LOC, 785 unit-test files.
  - Single `:app` module. Room schema v42. 9 locales, 2,744 English strings.
  - Its CI already runs `assembleFullDebug` and `testFullDebugUnitTest`.
- **License:** PolyForm Noncommercial 1.0.0 (required notice: "Copyright 2026 NoopApp"). Protocol facts (UUIDs, frame layouts, CRCs, command and event numbers) are explicitly free to reuse.
- **Network endpoints in the source.** Grepping every `https://` literal finds only these:
  - AI Coach: `api.anthropic.com`, `api.openai.com`, `generativelanguage.googleapis.com`
  - Update check: GitHub releases
  - AltStore JSON

  There is no telemetry endpoint. Hevy and self-hosted push use URLs you supply.
- **Package sizes (LOC):**

  | Package | LOC | Package | LOC |
  |---|---|---|---|
  | ui | 91k | ingest | 10.7k |
  | analytics | 36k | oura | 4.1k |
  | ble | 26k | widget | 3.4k |
  | data | 11k | push | 3.2k |
  | protocol | 10.4k | testcentre | 3.4k |

### 2.2 Live and feature inventory in NOOP 12.1 (from the APK and source)
| Area | What it does | Key classes |
|---|---|---|
| **BLE core** | WHOOP 4 and 5/MG connection, bond watchdog, CCCD and write queues, preferred PHY, reconnect backoff, CLIENT_HELLO, deep data, ECG probe (MG), R22 | `ble/WhoopBleClient` (13k LOC), `WhoopConnectionService` (FGS), `ReconnectBackoff`, `BondWatchdogBackoff` |
| **History offload** | Type-47 drain, trim-cursor ack, clock reference, stalled-link diagnostics | `Backfiller`, `BackfillPolicy`, `BackfillDrainGate`, `TrimCursorStore`, `RawHistoryArchive` |
| **Live state** | 36 fields: HR, RR stream, worn, charging, battery mV and SoC, backfilling, firmware, sync progress, WHOOP 5 detection | `LiveState`, `LiveHrSource`, `StandardHrSource` (0x180D) |
| **Live sessions** | Live HR-band classification with haptic cues; live workouts with GPS routes | `LiveSessionEngine`, `LiveSessionRunner`, `LiveSessionHaptics`, `LiveWorkoutScreen`, `location/LocationTracker` |
| **HR rebroadcast** | Phone advertises as a standard BLE HR sensor (GATT server), plus the strap's own `whoop_live_hr_in_adv_ind_pkt` config | `HrBroadcaster`, `GarminBroadcast` |
| **Haptics** | Buzz patterns (Single/Double/Triple/Long), Haptic Clock (buzzes the time), maverick buzz on 5/MG | `HapticClock`, `BuzzPattern`, `RUN_HAPTICS_PATTERN`, `RUN_HAPTIC_PATTERN_MAVERICK` |
| **Automations** | Double-tap → Buzz back, Haptic Clock, Mark moment, Sleep mark | `DoubleTapAction`, `AutomationsScreen` |
| **Smart alarm** | Firmware alarm plus a light-sleep wake window, wind-down reminders, re-armed at boot | `alarm/SmartAlarmScheduler`, `SleepWindowWatcher`, `WindDown*`, `SmartAlarmBootReceiver` |
| **Phone bridges** | Notification buzz per app, call alerts (including VoIP), Clock-app timer buzz | `notif/NoopNotificationListener`, `CallAlertController`, `PhoneCallReceiver`, `VoipCallClassifier` |
| **Biofeedback** | Breathe (Breathe/Calm/Resonance modes, protocol catalog, resonance pace sweep), Intervals, HR-down pacer | `BreathProtocolPlayer`, `ResonanceEngine`, `HrDownPacer`, `IntervalsScreen` |
| **Stress (live)** | Stress-onset detection with a motion gate, daytime stress, nudges | `StressOnsetDetector`, `DaytimeStress`, `StressIndex`, `StressNudgeCenter` |
| **Alerts** | Illness, battery, stale battery, inactivity/sedentary, strain target, scheduled reports | `notif/*Notifier`, `SedentaryDetector`, `IllnessSignalEngine` |
| **Analytics** | Recovery, strain, SleepStagerV2 (Viterbi), naps, HRV frequency domain (Lomb-Scargle), training load, recovery forecast, VO2max and fitness age, vitality, rhythm screener (Poincaré, ectopic fraction), cycle phase, steps, calories, weekly digest | `analytics/*` (131 files, with `*Trace` types: `RecoveryScorerTrace`, `HrvAnalyzerTrace`, `BaselinesTrace`, `SleepStagerTrace`) |
| **Widgets** | Live HR trace, Stress, Compact, Full, Coach Brief (Glance) | `widget/*` |
| **Data** | Room v42, corruption-preserving open helper, `.noopbak` backup, scheduled backup sync, storage footprint | `data/*`, `ui/BackupSync*` |
| **Ingest** | WHOOP CSV in and out, Apple Health, Health Connect read and write-back, FIT and activity files, lifting (Hevy), nutrition, lab-marker CSV, raw sensor export | `ingest/*` |
| **Screens (38)** | Today, Live, Sleep, Trends, Explore, Compare, Insights, Insights Hub, Intelligence, Health, Vital Signs, Stress, Workouts, Breathe, Intervals, Smart Alarm, Automations, Hydration, Lab Book, Rhythm, Coach, Devices, Data Sources, Backup Sync, Self-Hosted Push, Notifications, Power Saving, Steps Calibration, Test Centre, Settings, … | `ui/Destination` |

### 2.3 MONOLITH today (facts, local HEAD `359dbdf`; `origin/main` is one commit ahead at `869ea20`)
- It is the Edge codebase with a new skin. Package is `com.edge.*`, modules are `core/{protocol,analytics,data,ble,integrations}` + `:app`, about 6.2k LOC. None of the 6-module spec has been built.
- **Live data never reaches the UI.** Seven breaks:
  1. WHOOP 4 is never sent `TOGGLE_REALTIME_HR`, and WHOOP 5 frames decode to an empty map.
  2. The 15-minute watchdog calls `connect()`, which closes a healthy GATT link.
  3. The service and the UI use separate Room instances without multi-instance invalidation, so UI flows never update.
  4. The Inspector HR query has a frozen upper bound.
  5. Strap timestamps are used raw, with no clock correlation, so samples fall outside "today".
  6. Starting the FGS from the background breaks Android 12 and 14 rules.
  7. The UI shows "STREAMING" with zero data.
- **Placeholder values in the scoring path:**
  - `recomputeToday` hardcodes sleep performance 85, circadian 88, HRV 60 and age 30.
  - Sleep sessions are never created.
  - The SpO2, skin temperature, respiration and gravity tables are never written.
  - The CSV importer invents values when a column is missing.
- **Historical offload:** decoders exist, but nothing calls them, and they don't handle WHOOP 5.
- **The CI INTERNET audit is a no-op.** The manifest path is wrong and the step prints "Verified" anyway (run 47700561551).
- **Other issues:**
  - No Gradle wrapper.
  - `VACUUM INTO` export fails on API 26–29.
  - Glance widgets refresh only from demo or import data.
- **Worth keeping (your own work):**
  - Obsidian theme (`app/src/main/kotlin/com/edge/app/ui/theme/Theme.kt`)
  - Instrument components: 2D phase-space matrix, dual-rail tension bars, manometer (`ui/components/TelemetryComponents.kt`)
  - The FormulaTrace concept and cheatsheet (`ui/screens/EdgeScreens.kt`)
  - The MONOLITH vocabulary

### 2.4 `Demonad112/noop` (facts)
- This is a 3-commit v0.1.0 snapshot of NOOP, and its own README says it was never compiled.
- Its WHOOP 5 path is broken (looks up the wrong characteristic, never sends CLIENT_HELLO).
- GATT queue race: separate write and CCCD queues let CCCD writes get skipped.
- There is no foreground service, and the BLE client lives in a ViewModel.
- Upstream 12.1 has fixed all of this. **Don't port from this repo.** It is superseded by `ryanbr/noop`.

### 2.5 Interpretation
Porting NOOP subsystems into MONOLITH's current modules would mean re-deriving about 300k LOC of hard-won BLE and offload fixes. The upstream `AGENTS.md` documents dozens of strap-specific bugs (bond refusal, #1635, R22, empty offloads). Rebasing gives you all of that on day one. MONOLITH's real value is its identity and the audit and transparency layer, and both sit cleanly on top of NOOP's token-based design system (`ui/PaletteTokens.kt` → `ThemePreset`) and string resources.

---

## 3. Target architecture

```
monolith/                         (repo root = Gradle project, from ryanbr/noop android/ @ 2a1de76)
├── app/                          single :app module (upstream layout kept for clean syncs)
│   ├── src/main/java/com/noop/…  upstream source, Kotlin package unchanged
│   ├── src/main/java/io/demonad/monolith/…   MONOLITH-only layer:
│   │     theme/ObsidianTokens.kt, instruments/ (phase-space, tension rails, manometer),
│   │     trace/FormulaTraceDrawer.kt, protocol/ProtocolLogCatalog.kt, load/HypertrophyLoad.kt
│   └── src/main/res/values/      English strings with MONOLITH vocabulary overrides
├── gradle/ + gradlew             upstream wrapper (fixes the missing-wrapper gap)
├── .github/workflows/            android.yml (assemble + unit tests + lint + permission allowlist)
├── LICENSE (PolyForm NC 1.0.0) · NOTICE · UPSTREAM.md (pinned SHA + sync procedure)
└── MONOLITH_SPEC.md (rewritten as v2) · README.md
```

**Identity choices**
- `applicationId = "io.demonad.monolith"`, so it installs alongside NOOP. The Kotlin package and `namespace` stay `com.noop`. Renaming 1,322 files would make every upstream sync conflict, and the package name is invisible to users.
- App name **MONOLITH**, with an OLED monochrome adaptive launcher icon.
- Flavors: keep `full`, drop the `demo` flavor (per the original spec). Keep the `-PstagingRelease` path for debug-key artifacts.
- Toolchain: start on upstream's pins (AGP 8.5.2, Kotlin 1.9.24, KSP 1.9.24-1.0.20, compileSdk 35, targetSdk 34, Compose BOM 2024.06.00, Glance 1.1.1). The Kotlin 2.0 bump is deferred to Phase 8 so syncs stay clean. targetSdk 34 is fine for sideloading.

**Vocabulary mapping.** This is applied in English string resources and MONOLITH UI only. Class names stay upstream for merge safety.

| NOOP term | MONOLITH term |
|---|---|
| Recovery | **Readiness** |
| Strain / Effort | **Systemic Load** |
| Sleep performance | **Restoration** |
| Health Monitor / Illness | **Drift Audit** |
| Journal | **Protocol Log** |
| Backup | **The Vault** |

Locales: ship English only (`resourceConfigurations += "en"`). The other 8 locales would show NOOP's old terms.

**Device scope.** In `ui/AddDeviceWizard.kt` (`DeviceType`) and `ble/SourceCoordinator.makeSource`, expose only `Whoop5MG`, `Whoop4` and `HrStrap`. Gate the rest behind `BuildConfig.MULTI_DEVICE = false` rather than deleting the `oura/` and `polar/` packages. Deleting them would turn every upstream sync into conflicts. They can be deleted later if you stop syncing.

---

## 4. Phased execution

Each phase is one or more PRs on `claude/admiring-turing-66ue7w`, branched from `origin/main` (`869ea20`). CI must be green before the next phase starts.

### Phase 0: Re-base the repo (≈0.5 day)
1. Tag the legacy state `legacy-edge-final` at `80b8a80` (the legacy tip merged in `a086c1f`) so history is preserved.
2. Remove the Edge-derived tree: `core/*`, `app/` and `settings.gradle.kts`. Stash `Theme.kt`, `TelemetryComponents.kt` and the FormulaTrace cheatsheet for Phase 3.
3. Import upstream `android/` at `2a1de76` into the repo root. Record the SHA in `UPSTREAM.md`.
4. Add `LICENSE` (PolyForm NC, verbatim) and `NOTICE` (upstream notice plus MONOLITH additions). Keep `ATTRIBUTION.md` and `DISCLAIMER.md`.
5. CI: replace `android-ci.yml` with a port of upstream `android.yml` that runs `./gradlew assembleFullDebug testFullDebugUnitTest lintFullDebug`.
6. **Acceptance:** CI green with zero source edits. The APK installs and behaves like NOOP 12.1.

### Phase 1: Identity and network hygiene (≈1 day)
1. Set `applicationId io.demonad.monolith`, app label, launcher icon and `versionName 1.0.0` (record the upstream base in `UPSTREAM.md`).
2. Point the update check (`update/UpdateCheck`) at `Demonad112/monolith` releases and remove the AltStore source.
3. Drop the `demo` flavor and `DemoSeeder` wiring.
4. Add a **permission allowlist gate** in CI that diffs the merged manifest against `ci/permissions.allow`. Any new permission fails the build until you review it. This replaces the broken INTERNET audit.
5. **Acceptance:** MONOLITH and NOOP install side by side, and the merged-manifest permissions match the allowlist.

### Phase 2: Device-scope trim (≈1 day)
1. Gate `DeviceType` and the `SourceCoordinator` factories as described in §3, and hide experimental-brand UI and imports (`XiaomiBandImporter`, Oura settings).
2. Keep `StandardHrSource` (0x180D) for chest straps.
3. **Acceptance:** the Add Device wizard shows only WHOOP 5/MG, WHOOP 4 and Heart-rate strap. Unit tests stay green.

### Phase 3: Obsidian skin (≈2–3 days)
1. Add `ThemePreset.OBSIDIAN` and an `ObsidianTokens` `PaletteTokens`:
   - void `#050505`, basalt `#111111`, 1dp border `#222222`
   - crimson trace `#DC2626`, bone `#F5F5F0`, slate `#71717A`

   Make it the default preset. Keep the other presets selectable.
2. Add JetBrains Mono (tabular numerals) through the shared `StrandFont` tokens. Upstream `AGENTS.md` says "design system is law", so no hardcoded colors.
3. Port MONOLITH instruments (phase-space matrix, dual-rail tension bars, manometer) into `io/demonad/monolith/instruments`. Offer them as an alternate Today hero (`TodaySection.HERO`) and on Live.
4. Restyle the Glance widgets with Obsidian tokens.
5. **Acceptance:** screenshots of Today, Live, Sleep and Strain on Obsidian with no hardcoded colors (lint or grep check).

### Phase 4: MONOLITH vocabulary (≈1–2 days)
1. Override the English strings per the §3 table, and set `resourceConfigurations += "en"`.
2. Update in-app explainers (`HowNoopWorksScreen`, `ScoringGuideScreen`, `NoopLimitationsScreen`) to MONOLITH wording, keeping upstream credits intact.
3. **Acceptance:** a CI grep finds no user-visible "Recovery", "Strain" or "Journal" in English resources (with an allowlist for scientific terms such as "heart-rate recovery").

### Phase 5: MONOLITH features on top (≈1–2 weeks, one PR each)
1. **FormulaTrace drawer:** tapping Readiness, Systemic Load, Restoration or HRV opens a drawer bound to upstream's trace objects (`RecoveryScorerTrace`, `HrvAnalyzerTrace`, `BaselinesTrace`, `SleepStagerTrace`). It shows inputs, the equation steps and baseline state. No new math.
2. **Protocol Log:** a preset Journal catalog group (`JournalCatalog`) with binary toggles: non-zero execution, macro adherence, stimulant cutoff, shift variance. Those feed upstream's existing behavior-effect engine (`EffectRanker`, `DoseResponseEngine`).
3. **Hypertrophy-weighted Systemic Load:** an optional strain mode that augments TRIMP with anaerobic set-burst detection. Use `LiftMetrics` and lifting sessions where present (Hevy import or manual lifts). Unit tests use fixture sessions.
4. **Shift-work mode:** expose upstream `DayCycleMode` / `CircadianEngine` as a first-class setting, given the rotating-shift goal in your spec.
5. **Acceptance:** each feature has JVM unit tests, and the FormulaTrace values match the scorer outputs exactly (tested).

### Phase 6: Hardware validation of live features (≈3–5 days of wear testing)
BLE cannot be tested in CI, so this runs on a phone with a WHOOP 4 and, if available, a 5/MG. Disable NOOP's background service first, because two apps holding one strap will fight. Use the built-in Test Centre for reports.

Checklist:
- Scan, bond and live HR/RR in under 10 s
- Battery readout
- First offload covers about 14 days
- 8-hour overnight Doze survival with the FGS
- Reconnect after leaving range and after toggling Bluetooth
- Survives reboot
- Double-tap actions
- Buzz patterns and Haptic Clock
- Firmware smart alarm fires with the app killed
- Breathe and Intervals cues
- Live session zone cues
- Notification and call buzz
- HR rebroadcast picked up by a Garmin watch or gym equipment
- GPS live workout route
- All 5 widgets update from live data
- Health Connect read and write-back
- `.noopbak` import from your NOOP 12.1 install
- WHOOP CSV import
- 24-hour battery drain on phone and strap

**Acceptance:** every item passes, or is logged with a Test Centre bundle.

### Phase 7: Upstream sync process (ongoing, ≈0.5 day per sync)
- `tools/sync-upstream.sh <newSHA>` diffs `ryanbr/noop` `android/` from the pinned SHA to the new one, applies it with a 3-way merge, and runs CI.
- Expected conflict hot spots: `app/build.gradle.kts`, `PaletteTokens.kt`, English `strings.xml`, `AddDeviceWizard.kt`, `UpdateCheck.kt`.
- Sync monthly or on any upstream BLE fix. Read upstream `CHANGELOG.md` first.

### Phase 8: Deferred and optional
- Kotlin 2.0 / AGP 8.6+ / targetSdk 35 bump.
- Extract `protocol/` and pure analytics into JVM modules.
- Delete the gated multi-device code.

Do these only if you stop syncing upstream or need Play Store distribution.

---

## 5. Files and functions to reuse (no new code needed)
| Need | Reuse |
|---|---|
| Live link, offload, reconnect | `ble/WhoopBleClient.kt`, `ble/Backfiller.kt`, `ble/WhoopConnectionService.kt`, `ble/ReconnectBackoff.kt` |
| Live HR from chest straps | `ble/StandardHrSource.kt` |
| Rebroadcast | `ble/HrBroadcaster.kt` |
| Haptics, alarm, automations | `protocol/HapticClock.kt`, `alarm/*`, `ui/AutomationsScreen.kt`, `ui/SmartAlarmScreen.kt` |
| Phone bridges | `notif/NoopNotificationListener.kt`, `notif/CallAlertController.kt` |
| Live sessions and GPS | `ui/LiveSessionRunner`, `analytics/LiveSessionEngine`, `location/LocationTracker.kt`, `ui/LiveWorkoutScreen.kt` |
| Theming hook | `ui/PaletteTokens.kt` (`PaletteTokens`, `ThemePreset`), `ui/Theme.kt` |
| Trace data for FormulaTrace | `analytics/*Trace` types |
| Protocol Log substrate | `ui/JournalCatalog`, `analytics/EffectRanker`, `analytics/DoseResponseEngine` |
| MONOLITH visuals | legacy `TelemetryComponents.kt` and `Theme.kt` from tag `legacy-edge-final` |

---

## 6. Risks and blockers
1. **License scope.** PolyForm NC forbids commercial use. Running MONOLITH for clients of your managed-IT business, or using it to promote that business, would breach it. Personal use is fine. Keep the required notice in `LICENSE`/`NOTICE`. Rebasing also removes the GPLv3 Edge code, which avoids a GPL/PolyForm conflict; only your own MONOLITH UI code carries over.
2. **No decompiled code.** The APK was used only to identify the source and inventory features. All ported code comes from the public `ryanbr/noop` source. This also matches upstream `AGENTS.md`.
3. **Strap contention.** Only one app should own the WHOOP link. Uninstall NOOP or disable its service before Phase 6.
4. **BLE is hardware-only.** CI proves compilation and logic, not the link. Phase 6 is the real gate.
5. **Sync debt.** Every MONOLITH change to an upstream file costs merge effort. That's why the plan uses tokens, string overrides, flags and a separate `io.demonad.monolith` layer.
6. **Permission footprint grows.** The app gains INTERNET, READ_PHONE_STATE, RECORD_AUDIO (coach voice input), the notification listener, foreground location, exact alarms and BLUETOOTH_ADVERTISE. All are opt-in at runtime, and the CI allowlist catches creep.
7. **Size.** The APK is about 22 MB unminified (upstream disables R8 on purpose because it broke reflection). Accept that for now.
8. **Old MONOLITH data.** The current build never persisted live data correctly, so no `EdgeLegacyImporter` is planned. History comes in through a NOOP `.noopbak` file or a WHOOP CSV.

---

## 7. Verification (end to end)
1. **CI on every PR:** `./gradlew assembleFullDebug testFullDebugUnitTest lintFullDebug`, plus the permission allowlist diff and the vocabulary grep.
2. **Local:** after a branch switch, run `./gradlew --no-build-cache --rerun-tasks testFullDebugUnitTest` (upstream warns that Room/KSP caching can go stale).
3. **Device:** `adb install -r app/build/outputs/apk/full/debug/app-full-debug.apk`, then work through the Phase 6 checklist and keep a Test Centre bundle per run.
4. **Data:** import a `.noopbak` from NOOP 12.1, then compare Readiness and Systemic Load for 7 days against NOOP. Values should be identical before any Phase 5 strain-mode toggle.
5. **Release:** a signed release APK via `keystore.properties` (a GitHub secret in CI), published on `Demonad112/monolith` Releases, which the repointed update check reads.

---

## 8. Spec changes (MONOLITH_SPEC.md → v2)
- Remove the zero-network rule, the haptics ban and the widget/Health Connect drop.
- Replace the Edge extraction matrix with an "Upstream: ryanbr/noop @ SHA" section.
- Replace the 6-module DAG with "single `:app` module + `io.demonad.monolith` layer; module split deferred (Phase 8)".
- Keep the Obsidian palette, vocabulary and FormulaTrace transparency as MONOLITH's identity.
- Replace `AGENT_PROMPTS.md` with phase prompts matching §4.

---

## 9. Next step after approval
Per your instruction, nothing gets implemented yet. After you approve, I will only write this report to `/home/user/MONOLITH_v2_NOOP_Parity_Plan.md` and send it to you here as a download. Phase 0 starts only when you say go.
