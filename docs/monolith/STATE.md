# MONOLITH state (2026-12-16)

The only state file. Repo `Demonad112/monolith`: Android-only fork of `ryanbr/noop`, pinned at upstream
`2a1de76` (`tools/sync-upstream.sh` to check). Hardware: WHOOP 4.0 + Galaxy S23 Ultra only (5/MG paths are
unit-tested only). Spec: `docs/monolith/MONOLITH_NEXT_STEPS_PLAN.md`. History (Handoffs 1-8, Phase 4-5
design notes): `docs/monolith/archive/HANDOFF.md`.

## Done

| Item | PR |
|---|---|
| Verifier preserves Gradle failures; archive permission fixtures skip only when chmod cannot deny writes | #42 |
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
| D2: overreaching conjunction uses recent calendar-week load (Vitals); `tools/verify.sh`; Robolectric jars offline | #34 |
| E1 Tasker bridge: inbound buzz (token, 1.5 s, curated buzz only) + outbound DOUBLE_TAP | #34, #44 |
| E2 weather card (Open-Meteo, 0.1° grid, Vitals, off) + COARSE location fix | #37, #44 |
| H0 Cold-cache builds past Maven Central 429s: Google's Maven Central mirror first, Gradle retries/timeouts (#36 closed, superseded) | #38 |
| H1 finish-plan docs refresh (STATE open list, #36 audit note, plan status column) | #39 |
| H2 CI: `android.yml` test step runs with `--no-build-cache` (tests execute, never FROM-CACHE) | #40 |
| F1 Lab `monolith.lab.hrvSws`: nightly HRV from SWS windows, pooled fallback, keep the upstream value under 6 windows; eligible sessions only and mode-aware re-scoring | #41, #43 |
| H3 continuation plan: D1 confirmed (upstream frozen), F2 dropped, G1 added, Open list reordered | #45 |
| G1 Lab rescore: `lipponenRr` and `personalQuietLoad` (BANISTER only) join the `NightlyHrvMode` pass snapshot, keying the day cache, the watermark and the `detectSleep` memo; all-off key unchanged | #46 |
| P1 vocabulary prose: `VocabProseGuardTest` scans `com.noop.ui` literals and pins the NOOP-term display count (153 -> 33, ratchet); display prose wrapped in `MonolithVocab.label`, one screen group per commit; floor = keys + other word senses | #47 |
| L1 lint re-enabled: `lintFullDebug` + baseline (571 issues), test sources ignored, lint heap 4g, CI step in `android.yml`; lockfile unchanged (lint configs already locked) | #48 (cold verify PASS 6936 tests, merged 2026-12-15) |
| Q1 on-device readout fixes (screenshots 2026-12-15): Today calories tile imported-first per day (upstream #616 rule, Health Connect before the strap HR estimate, source shown); Vitals monitor reads the newest scored night (`MonolithReadouts.latestNight`) and names it; abstain reasons in plain words (`AbstainText`, guard test covers every code); absent values drawn neutral, not green | #51 (merged 2026-12-15) |
| X plan (spec `X_FIX_PLAN.md`): X1-X5 + V6 added from the 2026-12-15 screenshots; X3/X4 rescoped after Q1 | #50 (merged 2026-12-15) |
| X1 race-free restore: `importFrom` validates then stages to `noop_whoop.db.pending-restore` + marker; `PendingRestore.applyIfPresent` (first in `NoopApplication.onCreate`) snapshots incl. `-wal`, swaps, quick_checks, rolls back, applies settings; outcome Toast via `MonolithBoot`; copy no longer calls a passed backup damaged. Cold verify PASS 6953 tests. Owner check open: restore while LINK UP | #52 (merged 2026-12-15) |
| X2 strap sync visibility: pure `SyncStatus` (`io.demonad.monolith.ui`) from `LiveState` + the one data-withheld verdict; Live console sync line (offloading/chunks > `lastSyncError` > "history synced N ago", upstream order, `relativeAgo`), Today chip under the day strip (only when there is something to say), hedged 4.0 hint "stored history may be going to another app" when the verdict is not CLEAR, `!ownNotice` and live HR works; `m_sync_*` strings; `SyncStatusTest` | #53 (merged 2026-12-15) |
| L2 Kotlin 1.9.24 -> 2.0.21, KSP 2.0.21-1.0.28 (KSP1 default; Room 2.6.1 builds), Compose compiler Gradle plugin; AGP 8.5.2 / Gradle 8.7 kept; locks + verification metadata regenerated; `app/schemas` unchanged; cold verify 6941 tests, 0 failed; Jacoco budgets unchanged (pinned by tests) | #49 (merged 2026-12-15) |
| X3 honest empty states (rest after Q1): `MonolithReadouts.readinessState` (BUILDING < 4 prior HRV nights / NO_NIGHT with last scored night / SCORED; NaN = unscored), Today pillar sub + badge "NO NIGHT" vs "CALIBRATING", readiness brief "No night scored for Dec 14. Last scored night Dec 6", stageless-night Restoration brief ("Slept 7h50m, with no stage detail"), HRV/RHR tiles "No night scored" when the baseline exists; no "(imported)" tag (`DailyMetric` has no source; import and strap share `my-whoop`); `readinessStateTable` test | #54 |
| Y0 findings from the 2026-12-15 backup recorded (this file, `Y_PLAN.md`); X5 superseded by Y1-Y6; V6 mostly answered | #56 |
| X4 one calorie definition: upstream #616 merge extracted to `com.noop.ui.CaloriesResolver` (verbatim + per-day `Source`); upstream Today and the MONOLITH tile (`DailyCalories`) both call `byDay`; `CaloriesResolverPinTest` pins upstream values and order against the pre-X4 block; `UPSTREAM.md` row | #55 |
| Y1 Lab `monolith.lab.ownOnlyChargeBaseline` (off): `ChargeBaselines.seedFromImport` hook drops the imported seed in `history()` (engine pass 2 + dashboard `resolve`); joins the `NightlyHrvMode` snapshot (`+ownbase`, all-off key unchanged); pass-1 recovery never persisted, left alone; Settings Lab switch; `OwnOnlyChargeBaselineTest` (golden seed + handoff pins). Owner check open: backup restored + ON, Dec 9-12 readiness normal, logLine `hrv=own/N` | #57 |
| Y2 readiness seed honesty: `MonolithReadouts.seed` reads `AppViewModel.chargeBaselines.hrvHistory` (no new resolver); `ReadinessState.Scored`/`NoNight` carry a SEEDED `seed`; Today pillar sub "Seeded X/14", brief badge SEEDED, brief "Compared against N imported nights until 14 own nights (X so far)." + pointer to Recalibrate (restarts from tonight) or the Y1 Lab switch; newest day only; absent when not seeded (incl. Y1 ON). `readinessStateTable` seeded rows, `ReadinessSeedCopyTest` (copy + no-line pin). Owner check open: line shows on a seeded day, gone with Y1 ON | #58 |
| Y4a RHR/HRV gap spike, code-read half: 4.0 RR is read from one channel per UTC hour (ch8 > ch9 > ch10); HRV = mean 5-min RMSSD over the whole detected session; RHR = lowest gated 5-min bin, which session over-calling cannot raise, so the 15-20 bpm gap to HC is data (O1/O2), not method; PRSA `thin_coverage` = no strap night on that wake day. Report: "Y4 report" below; numeric half is Y4b | #62 |
| F3 code read (100 Hz pedometer spike): the 4.0 raw 6-axis IMU exists only on the type-43 R10/R11 realtime stream (variant 1917, 100 Hz, 1 pkt/s), which MONOLITH stops on every connect and never arms; arming it is a command write Android never sends, realtime-only and costly. **F3 dropped (D3).** Report: "F3 report" below | #61 |
| R1 prep: "R1 decision table" (every opt-in switch: change, seam, default-pin test, evidence item, current evidence, provisional call per D7; pin gaps for B3/C5/E1 outbound) + README change list; no code, no flips | #63 |
| Y3a sleep over-detection spike, code-read half: the live HR gate compares each still run with the median HR of the whole 54 h read window (no personal sleep band is passed), widened to x1.30 on posture-stable runs; overnight-centred runs face no dip test; the daytime guard accepts one 5-min dip below 0.95 x median; the Dec 4 overlap (26 min, 27 % of the shorter) sits under both dedup bars. Report: "Y3 report" below; O4 added; numeric half is Y3b | #59 |
| Y5 Lab `monolith.lab.hcSleepGuard` (off): `HealthConnectImporter.sleepGuard` hook (collects records only while installed); `io.demonad.monolith.ingest.HcSleepGuard` drops stage-less records whose local clock start and end repeat (±2 min, same source) on ≥ 3 of the 7 prior wake days, collapses same-source overlaps to min(union, sum), takes the max across sources (#589 rule); session rows follow the drop. Settings Lab switch; `HcSleepGuardTest` (Dec 3/4 shape: 470 schedule + 467 night reads 467). Built before O1 (the rule is source-agnostic). Owner check open: O1 package, and after the next import with it ON the 7h50m nights read their real minutes. Schedule sessions imported earlier are not deleted | #60 |
| Y3b/Y4b night 1: Dec 16 one-night backup read offline (aggregates only, "Y3b night 1" / "Y4b night 1"). Window confirmed by the owner, not flagged (0/1 toward Y6); the hour rule keeps ch8 at 4-51 % coverage and drops ch10 at 83-97 %, which costs HRV coverage (46 vs 106 windows), not level; strap HR ~82 asleep on both channels; O2 dropped, D8 (strap data + owner times only), O5 added | #65 |
| R1a opt-in defaults pin: `OptInDefaultsTest` (Robolectric, `io.demonad.monolith.lab`) reads every switch on a fresh `noop_prefs`: the 7 `monolith.lab.*` keys, `monolith.weather.enabled`, `monolith.automation.inboundBuzz` / `outboundDoubleTap` are unstored and `false`, the loaded state is off (after first turning all ON, so stale memory fails), the all-off load leaves the upstream hooks at upstream values, and reflection fails on an 8th unpinned `monolith.lab.*` key. Tests only, no default flips | #64 |
| R1b flip Y1 + Y5 to default ON (D8 evidence: the 2026-12-15 and Dec 16 backups): `MonolithLab.load` defaults `DEFAULT_OWN_ONLY_CHARGE_BASELINE` / `DEFAULT_HC_SLEEP_GUARD` = true; upstream hook defaults unchanged (`seedFromImport` true, `sleepGuard` null), so the hook-null pins stay byte-identical. `OptInDefaultsTest`: Y1/Y5 load ON, the other 8 switches off, default load installs only those two hooks, G1 snapshot moves to `whole+ownbase` (one re-score on update, stable across loads), both OFF is stored and loads upstream hooks. Settings switches kept. README left for R1 | #66 |
| BLE-H1 (BLE audit #3, #6, #7): Samsung counts as an aggressive-kill vendor, so the S23 gets the Unrestricted battery row and a Device care deep link; opening the app re-arms a dead link when nothing is pending and the user did not disconnect; the Bluetooth on/off listener lives for the whole process, not only while the foreground service runs. Device check: V7 | BLE-H1 |
| BLE-H2 (BLE audit #4, #5, #8, #9): a GATT throw with Bluetooth on no longer switches auto-reconnect off; a timed-out automatic rescan retries on the backoff (which now grows); radio on tries the saved strap before scanning; a failed service discovery refreshes the GATT cache and retries once, then drops the link instead of leaving it connected with no data; a connect that never produced a GATT client schedules the next attempt. Device check: V7 | BLE-H2 |
| BLE-H3 (BLE audit #1, #2): a drop with the screen off reconnects passively at once instead of waiting on a timer that freezes in CPU suspend; the connection service is `START_STICKY` and reconnects to the saved strap when Android restarts it after a kill. Device check: V7 | BLE-H3 |
| Z1 restore from Settings restarts: both Settings `NeedsRestart` branches (import, oversize retry) relaunch through `io.demonad.monolith.backup.RestoreRestart` (the #57 sequence Backup & sync already used) instead of a "fully close and reopen" Toast. With background connection on, the FGS kept the process alive, the strap kept syncing into the current store, and the staged file replaced it at the next process death. `RestoreRestartWiringTest` (source scan: every `NeedsRestart` branch in `com.noop.ui` restarts). Owner check: restore from Settings, app relaunches with the backup | #69 |
| Z2 restore schema gate: `DataBackup.importFrom` refuses a backup whose `PRAGMA user_version` Room cannot migrate to this build (newer than `SCHEMA_VERSION` 42, or v1: the chain starts at 2) before staging, with a plain "nothing was restored" message. Before, such a file passed quick_check, was applied at the next start, the rollback snapshot was deleted, and every database open then threw (no downgrade path, no destructive fallback). v0 (empty file) unchanged. `BackupSchemaGateTest` (real SQLite: verdict table, floor pinned to `ALL_MIGRATIONS`, file never mutated) | #71 |
| Z3 instruments follow the Effort display scale: the tension rail (Live tab, Today instruments hero), the load manometer and the trace drawer's "hero shows" note printed the raw 0..100 Effort while the Today pillar and Live rows used the Settings scale, so under WHOOP 0..21 one screen showed 68.0 beside 14.3. They now go through `UnitFormatter.effortDisplay` / `effortScaleMax`; bar fills and ACWR stay on 0..100; display only, no stored value changes. `EffortReadoutTest` (scale table, both call sites pass the scale) | #73 |

## Open, in order

Continuation plan (2026-12-13), scope: ship-ready v1. One PR per item, branch `claude/<item>` from latest
`origin/main`, opened ready and merged on green CI, merge commits, STATE updated in the same PR.

| # | Item | Branch | Depends | Done when |
|---|---|---|---|---|
| Y3b | Y3 numeric half: per-session HR vs the day's own sustained-low HR, z-angle (van Hees 2015), gravity density, gate verdicts. Input: one-night backups (O5, offline script, never committed), the 84 MB backup **or** O4 traces. Report only. **Night 1 (Dec 16) recorded: not flagged, 0/1** | docs PR | O5, O4 or backup | Y3 report table filled for ≥ 3 nights; gates Y6 |
| Y4b | Y4 numeric half: per night, the RR channel chosen per UTC hour and each channel's coverage ratio; RMSSD whole-session vs SWS-only vs last-SWS; lowest 5-min HR vs the HC RHR row and its writer; ch10 beats that duplicate ch8 at a 1-2 s offset. Input: one-night backups (O5, offline, never committed) Strap-internal only (D8). Report only. **Night 1 (Dec 16) recorded** | docs PR | O5 (O1 optional) | Y4 report table filled for ≥ 3 nights; a scoring change only with evidence |
| Y6 | Sleep-detection guard on 4.0 (Lab, off), scope from Y3 (candidates in the Y3 report) | tbd | Y3b | dropped if Y3 finds nothing |
| V1-V5 | Hardware evidence (Addy lane, below). Gates v1; runs in parallel. V4 unblocked (G1 shipped) | `claude/v-hardware-results` | - | results recorded here, Addy to-dos moved to Done with dates |
| B2t | Tune `JITTER_ACF1_FLOOR` (-0.40) from V4 data (V4 can be an offline replay of the backup's RR, after Y3) | `claude/b2-jitter-tune` | V4 | value + rationale in PR, test updated, default path unchanged |
| R1 | v1: apply the "R1 decision table" below (keep off / flip default / remove per toggle, each call confirmed by its evidence item) and its README list; STATE "Done" final. Prep done (table + README list); Y1/Y5 flips done (R1b) | `claude/r1-v1` | all above | merged; tag `v1.0` pushed from a local clone |

Order (spec `Y_PLAN.md`): Y1, Y2, Y3a, Y5 (shipped; default ON since R1b) → Y3b (after O4 or with the backup) → Y4a (shipped) → Y4b (with O5, D8) → Y6? → V4 replay → B2t → R1
(F3 dropped after its code read, D3). V1-V3/V5/V6 run in parallel. X5 is superseded by Y1-Y6.

Owner checks (no PR): **O1** Health Connect app → Browse data → HRV, Resting HR, Sleep: which app wrote
each, and the schedule record's source and clock. ~~**O2** WHOOP app vs MONOLITH for 2-3 nights: RHR, HRV,
sleep window.~~ Not possible: the WHOOP app is not in use (owner, 2026-12-16). No independent reference will exist either (owner, 2026-12-16: WHOOP 4.0 only, no chest strap or
other tests; personal project). **Rule (D8): strap data plus the owner's stated sleep/wake times are the only
evidence; the strap's HR is taken as the wearer's HR.** **O5** send a one-night backup after 2 more nights (same export as Dec 16), with actual sleep/wake times; feeds
Y3b/Y4b nights 2-3. **O3** pick one: restore the 84 MB backup (loses data after its export; then Y1 ON once it
ships), or no restore and Recalibrate now. **O4** Test Centre (More tab) → Sleep & Rest, 3+ nights, answer the
questionnaire (actual sleep/wake times, awake-but-still windows), share the report: per-run gate lines
(`accepted` / `hrConfirm` / `daytimeGuard`, `restingHR`, `baseline`) and the `sleep-detect summary` (`sparse=`).
Feeds Y3b. Never Recalibrate after a restore: epoch = now drops the
restored own nights too.

Dropped: F3 100 Hz pedometer (2026-12-16, D3): raw IMU on 4.0 needs arming the R10/R11 realtime stream
(a command write Android never sends), streams only while connected and costs airtime, strap flash and battery.
"F3 report" below. F2 running VO2max (2026-12-13). Stored routes keep `LatLng` only (`WorkoutRow.routePolyline`,
`GpsSession` track, activity-file import), so per-segment speed does not exist; low value for physique training.

Decisions:
- D1 (confirmed 2026-12-13): upstream frozen at `2a1de76`; L1 -> L2 now. Re-sync only for BLE/security fixes.
- D2: the my-whoop audit below is a verification note only; don't "fix" `W_HRV` to match it.
- D3: drop F3 if it needs a new BLE command. Applied 2026-12-16: dropped.
- D4: E1 shipped without BLE hardware evidence; V2 closes it. v1 is not done without it.
- D5: light mode under Obsidian: dark-only for v1, unless used outdoors.
- D6 (done): Open-Meteo CC BY 4.0 attribution is in `m_wx_note`.
- D8 (2026-12-16): no external reference (WHOOP app, chest strap, lab tests) will exist. Evidence for any
  item is strap data plus the owner's stated times; gates that named O2 use that instead. Personal project:
  a plausible, consistent result is enough, not a validation study.
- D7: every Lab feature (B2, B3, C5, E2, F1) gets a keep/flip/remove call at R1; no wear data = stays off.

### R1 decision table (prep, 2026-12-16)

Every opt-in switch MONOLITH ships, read from `io.demonad.monolith.lab.MonolithLab` (7 `monolith.lab.*` keys;
`monolith.lab.quietHrrHistory` is B1's storage, not a switch) plus E2 (`WeatherPrefs`) and E1 (`TaskerBridge`),
which sit outside `MonolithLab` under their own keys. All default `false` in `noop_prefs` except Y1 and Y5 (ON since R1b), outside the `.noopbak`
whitelist. Calls are provisional; R1 confirms each one against its evidence item. D7 applied: no wear data with
the switch ON = stays off. "Seam" = the upstream hook (`UPSTREAM.md` row) or the MONOLITH-only reader.

| Switch (key) | What it changes | Seam / hook | Default-pin test | Evidence it needs | Current evidence | Provisional call |
|---|---|---|---|---|---|---|
| B1 `monolith.lab.personalQuietLoad` | Daily Banister TRIMP (Effort / Systemic Load) counts personal quiet minutes; BANISTER method only | `StrainScorer.dailyBanisterHook`, read in `AnalyticsEngine` daily Effort + `TodayScreen` live recompute; joins the G1 pass snapshot (`+pql`) | `PersonalQuietLoadTest.defaultArgsAreByteIdentical`, `LabRescoreTest.allOffKeyAndWatermarkAreByteIdentical` | None assigned (not in D7's list, no V item). Needs 14+ days ON with BANISTER, vs the incumbent Effort | none | keep off (pending a V item; none planned, so off at R1) |
| B2 `monolith.lab.lipponenRr` | Per-window RR cleaning: Lipponen & Tarvainen 2019 classes + RMSSD jitter gate replace the Malik clean for stored nightly HRV (feeds Readiness) | `HrvAnalyzer.windowCleaner` -> `SleepStager.sessionHrvWindows` / `sessionAvgHRV` / `detectSleep` memo; G1 snapshot (`+lipponen`) | `RrArtifactClassifierTest.defaultCleanerIsByteIdentical`, `LabRescoreTest.allOffKeyAndWatermarkAreByteIdentical` | V4 (7+ nights or the offline backup replay, after Y3b), then B2t (`JITTER_ACF1_FLOOR`); Y4 (ch8/ch10 RR finding) | none: V4 not run; backup holds 11 nights of RR (Y0 findings), replay waits on Y3b | keep off (pending V4, B2t) |
| B3 `monolith.lab.causalAlarm` | Smart alarm: causal arousal detector may fire earlier (clamped to the window); the legacy watcher's fire is suppressed only while the detector holds a baseline | `WhoopConnectionService` `causalAlarm?.suppressLegacy()`; `CausalAlarmRunner` reads the flag each 30 s tick | **none for the default.** Off-path is code-only (`suppressLegacy()` returns false when off); `CausalArousalDetectorTest` covers the detector, not the switch | V1 (7 mornings ON: causal vs legacy vs actual wake) | none (V1 open) | keep off (pending V1) |
| C5 `monolith.lab.cvhrScreen` | Shows the CVHR card on the Sleep tab. Display only; nothing stored or re-scored | `MonolithSleepScreen` reads the flag (MONOLITH-only, no upstream hook) | **none for the default** (`CvhrScreenTest` covers the method only) | None assigned (in D7, no V item). A screening display needs nights ON plus a reference; none planned | none | keep off (no evidence path; R1 may remove the switch, code stays) |
| F1 `monolith.lab.hrvSws` | Nightly HRV from SWS windows, pooled fallback, upstream value kept under 6 windows | `HrvAnalyzer.nightlyHook` in `AnalyticsEngine.analyzeDay`; nightly mode in the pass snapshot / watermark | `HrvSwsTest.defaultPathIsByteIdentical` | None assigned in V. Closest: Y4 (RMSSD whole-night vs last-SWS, Herzig et al. 2017) after O1/O2 | none (Y4 gated on O1/O2) | keep off (pending Y4) |
| Y1 `monolith.lab.ownOnlyChargeBaseline` | Charge baselines from own nights only; no imported seed (BUILDING under 4 own nights) | `ChargeBaselines.seedFromImport` -> `history()` (engine pass 2 + `resolve`); G1 snapshot (`+ownbase`) | Hook: `OwnOnlyChargeBaselineTest.defaultSeedCaseIsPinned`, `.defaultHandoffCaseIsPinned`, `.allOffSnapshotKeyIsUnchanged` (upstream path, unchanged). App default ON: `OptInDefaultsTest` | Under D8: strap data + owner times (O3 and the owner check superseded) | 2026-12-15 backup: imported seed ~2x off own nights, readiness 1.4-13.9 % ("Findings ... Y0"); Dec 16 one-night backup: own HRV 21 ms vs imported seed 60-121, readiness 1.1 % ("Y4b night 1" §5) | **flipped in R1b** (default ON; Settings switch turns it off) |
| Y5 `monolith.lab.hcSleepGuard` | HC import: drops schedule-shaped stage-less sleep records, same-source union, max across sources | `HealthConnectImporter.sleepGuard` (collects records only while installed) | Hook: `HcSleepGuardTest.hookDefaultsOff` (upstream null, unchanged). App default ON: `OptInDefaultsTest` | Under D8: strap data + owner times (O1 optional; the rule is source-agnostic) | Both backups carry the 470-min schedule-shaped HC record nightly; wake-day double counts in the Dec 16 backup: Dec 3 933.7 min, Dec 4 1010.3 min; fixture reads 467 (Done Y5 row) | **flipped in R1b** (default ON; Settings switch turns it off) |
| E2 `monolith.weather.enabled` | Vitals weather card (Open-Meteo, 0.1° grid, COARSE location); the app's only extra network call | `WeatherPrefs` / `WeatherCard` in `MonolithVitalsScreen` (MONOLITH-only; manifest COARSE row in `UPSTREAM.md` E2) | `WeatherContextTest.cardIsOffByDefault` | V3 (card renders; Precise vs Approximate GPS workout) | none (V3 open) | keep off (pending V3; opt-in network use stays off by default even after V3) |
| E1 `monolith.automation.inboundBuzz` | Tasker intent -> one curated strap buzz (token, 1.5 s rate limit, loops 1-3) | `TaskerBridge` receiver (manifest row in `UPSTREAM.md` E1) | `TaskerBridgeTest.disabledByDefaultRefusesEvenAValidToken` (gate only; the pref default in `load` is not pinned) | V2 (D4: v1 not done without it) | none (V2 open) | keep off (pending V2; remove if V2 fails) |
| E1 `monolith.automation.outboundDoubleTap` | Broadcasts strap DOUBLE_TAP to Tasker | `AppViewModel.dispatchDoubleTap` -> `TaskerBridge.onDoubleTap` | **none** (no-op when off is code-only) | V2 outbound half | partial: DOUBLE_TAP events exist in the Y0 backup; the Tasker side is unproven (Y_PLAN status table) | keep off (pending V2) |
| Y6 (not built) | Sleep-detection guard on 4.0 | tbd (Y3 report candidates) | tbd | Y3b, with the owner's stated wake time (D8) | none | not built unless Y3b flags ≥ 3 sessions |

Gaps for R1 (no code in this prep): B3, C5 and the E1 outbound switch had no test pinning the default; E1 inbound
pinned only the gate. **Closed by R1a (#64):** `OptInDefaultsTest` pins every key in this table to `false` on a fresh
`noop_prefs` (stored default and loaded state) and fails on a new unpinned `monolith.lab.*` key. A flip means changing the `getBoolean(..., false)`
default and its pin test in the same PR (R1b did this for Y1 and Y5); upstream defaults stay byte-identical either way (the pin tests compare
against the hook-null path, not the switch default).

README changes R1 needs (`README.md`, not edited yet):
1. **Status** paragraph: replace "v2 Phases 0 to 5 ... Phase A" with v1: what ships on by default, and the R1
   outcome per switch.
2. **Hardware**: the title line says "WHOOP 4.0 / 5.0 / MG"; say tested on WHOOP 4.0 + Galaxy S23 Ultra only,
   5.0/MG paths unit-tested only.
3. **Lab section** (new): each surviving switch, where it is (Settings > MONOLITH), what it changes, default.
4. **Network and permissions** (new): no telemetry; the weather card is the only extra call (Open-Meteo,
   0.1° grid, CC BY 4.0, D6) and needs approximate location; the Tasker bridge (token, package
   `io.demonad.monolith` / `.debug`).
5. **Build**: point at `tools/verify.sh` and the §7 gates; platform 35 + build-tools 35.0.0; lint runs in CI.
6. **License** line: "has not been pushed yet (see the handoff)" -> the `legacy-edge-final` tag on `80b8a80`
   once V5 is done (the handoff is archived); add the `v1.0` tag.
7. **Upstream**: "NOOP 12.1" checked against the `UPSTREAM.md` pin (`2a1de76`, frozen, D1).

### Verification note: accuracy audit vs my-whoop (2026-12-11)

Comparison source: `johnmiddleton12/my-whoop` (server/ingest/app/analysis + `whoop_protocol.json`), read side by
side. **Not a clean-room source: its licence was not checked and part of it is reverse-engineered protocol. No
code or constants may come from it; F1 cites papers.** Matches: type-47 V24/V12/V5 offsets; RMSSD (300-2000 ms,
>=20 beats, gap-aware, Task Force); RHR 5-min bin floor (NOOP adds a sparse/implausible-bin gate); baseline
EWMA (half-lives 14/21, winsor 3, hard outlier 5, seed 4, trust 14, stale 14, floors 5 ms / 2 bpm / 0.5 brpm;
NOOP adds an early-adapt window); recovery logistic (k 1.6, Z0 -0.20, bands 34/67, sleep 0.85/0.12, RHR/resp/
sleep weights); strain constants (7201, Banister 0.64/1.92/1.67). Divergences, left as-is (upstream defaults
stay byte-identical):
1. `W_HRV` 0.55 vs 0.60 to fund skin temp. The "no-skin-temp path identical to the pre-skin-temp model" comment
   in `RecoveryScorer` is wrong (effective HRV weight 0.579, under 1 point of recovery).
2. Nightly HRV = mean of 5-min window RMSSDs over the whole night; the reference prefers last-SWS, then pooled
   whole-night. Candidate alternative: F1. Not executed numerically.

Vitals refreshes weather while the card is visible and expires observations on their reported timestamp.
The weather lookup abstains if no fresh location fix is available.

## Addy to-dos: hardware lane (WHOOP 4.0 + S23 Ultra)

| # | Check | Pass looks like |
|---|---|---|
| V1 | B3: 7 mornings with `monolith.lab.causalAlarm` ON | per morning: "Smart alarm (causal): detector fired at" vs "legacy watcher fired at" vs actual wake time |
| V2 | E1: Settings > MONOLITH > Inbound strap buzz ON, copy token. Tasker Send Intent, action `io.demonad.monolith.action.BUZZ`, package shown in Settings (`io.demonad.monolith.debug` for the Android CI APK), Broadcast Receiver, extras `token:<token>`, `loops:2`. Outbound: Tasker event Intent Received `io.demonad.monolith.event.DOUBLE_TAP` | one buzz + strap-log "Automation buzz: accept loops=2"; a second send within 1.5 s logs `rate_limited`; the Tasker profile fires on double tap |
| V3 | E2: Settings > MONOLITH > Weather context ON, grant approximate. Start a GPS workout once each Precise / Approximate | Weather card (temp, feels-like, sky, humidity, wind); Precise gives a route, Approximate a route-less workout |
| V4 | B2: wear with the Lipponen/jitter toggle ON for 7+ nights | jitter-gate log values to tune `JITTER_ACF1_FLOOR` |
| V6 | Mostly answered by the 2026-12-15 backup (live persist 16-20 h/day, ch8 history arrives, nights detected). Still: after one night since the Dec 15 re-pair, share Settings > Strap log | offload outcome lines (banked nothing / trim cursor); nights after the re-pair score |
| V5 | Tag `legacy-edge-final` -> **`80b8a80`** (not `869ea20`), from a local clone (the sandbox proxy blocks tag pushes): `git fetch origin main && git tag legacy-edge-final 80b8a80 && git push origin legacy-edge-final` | tag on `80b8a80` |
| V7 | BLE hardening (BLE-H1/H2/H3, BLE audit 2026-12-21): one night screen-off with the strap dropping at least once; kill the process with the screen off (`adb shell su -c kill $(pidof <package>)` or a Samsung battery kill); Bluetooth off/on with "Keep connected in background" OFF; walk out of range past one rescan; open the app after a drop with no reconnect pending, and after a user Disconnect | "screen off, reconnecting passively now" then a connect within seconds of the strap returning; "Connection service restarted by Android after a kill"; teardown + reconnect on the radio toggle; "Automatic rescan found nothing; trying again in Ns" with N growing; "App opened with no link" reconnects, and does not after a user Disconnect; S23 shows the keep-alive battery row |

Optional: pre-warm Gradle in the "Monolith Android" environment's setup script (after the SDK lines):
`if [ -d monolith/android ]; then (cd monolith/android && ./gradlew --no-daemon -q :app:syncRobolectricJars :app:dependencies || true); fi`.
The mirror alone already fixes the 429s.

Hardware-result template (paste into a session; it records them via `claude/v-hardware-results`):

```
Item: V<n> (<feature>) · Device: WHOOP 4.0 + S23 Ultra · App build: <commit or versionName>
Dates/nights: <...>
Strap-log lines (verbatim, with timestamps): <...>
What I saw vs expected: <...>
Verdict: pass / fail / unclear
Record in STATE.md (Addy to-dos -> Done, with dates). If fail: open a separate item; don't fix in the results PR.
```

## Rules

- New code in `io.demonad.monolith.*`, returns `MetricEnvelope`. Clean-room from papers, no AGPL (OpenStrap) code.
- `com.noop.*` edits additive only, each with an `UPSTREAM.md` row. Upstream defaults byte-identical, pinned
  by tests. Lab toggles default off, swapping the method at the existing seam. Parity: `PARITY_POLICY.md`.
- One PR per item, merge commits (never squash), merged on green CI `android.yml`; run §7 locally when the SDK is present.
- Standing decisions (don't relitigate): network allowed; full haptics; widgets, Health Connect, HR rebroadcast,
  GPS in. Devices: WHOOP 4/5/MG only, everything else gated, not deleted. Kotlin package stays `com.noop`.
  Obsidian default, tokens only, upstream data colours. License PolyForm NC, personal use only.
- After any upstream sync: `python3 ci/monolith_vocab.py --write` (the vocabulary gate fails until you do).

## Gotchas

- Run §7 as `tools/verify.sh` (cold) or `tools/verify.sh --warm` / `--tests '<pattern>'`. It prints
  the Gradle/JUnit results and exits non-zero on any Gradle, test, or gate failure. Don't edit sources while a
  Gradle run is in flight (aapt2 read a half-written `monolith_strings.xml`: "Premature end of file").

- Cloud SDK: env setup script installs it at `/opt/android-sdk` (`platforms;android-35`, `build-tools;35.0.0`),
  sets `ANDROID_HOME`. JDK 21 locally, 17 in CI. Cold §7 Gradle run: 7m11s, 6886 tests.
- Maven Central's CDN returns HTTP 429 to ~1 in 4 requests from the cloud egress IP, and Gradle 8.7 does not
  retry a 429. `settings.gradle.kts` therefore resolves Maven Central modules from Google's mirror
  (`maven-central.storage-download.googleapis.com`) first, with `mavenCentral()` as fallback; checksums still
  go through `verification-metadata.xml`. On a fresh `GRADLE_USER_HOME` a probe of every Maven Central module
  in the lockfile plus the KSP/Kotlin plugins and Robolectric jars went from 32 failures (all 429) to 0, all
  served by the mirror. Don't remove the mirror. The Default cloud environment blocks `dl.google.com`
  (`google()` and the SDK), so §7 only runs in the "Monolith Android" environment.
- Three permission fixtures in `StrapLogArchiveTest` skip when chmod cannot make the test directory
  unwritable, such as in a root container. Other failures fail verification. Robolectric's `android-all-instrumented` jars now come from Gradle (`syncRobolectricJars`,
  offline mode), so the old HTTP 429 failures are gone; a Robolectric bump must update both pinned jar versions
  in `app/build.gradle.kts` and `--write-verification-metadata sha256`.
- Run `assembleFullDebug testFullDebugUnitTest` together on a cold tree (Room schema oracle).
- Lint is on (L1): CI runs `./gradlew lintFullDebug` against `app/lint-baseline.xml` (571 baselined issues,
  40 of them errors), test sources ignored, `android.experimental.lint.heapSize=4g` (the 2 GB daemon heap OOMs).
  A new error fails CI; run it locally before a PR that touches UI/manifest/resources. `updateLintBaseline` only
  to drop fixed issues, never to absorb new ones.
- Android string files: `'` must be `\'`. A heredoc that eats backslashes breaks aapt2 ("Can not extract
  resource"). Check with `$ANDROID_HOME/build-tools/35.0.0/aapt2 compile <file> -o /tmp/x/`.
- `gh pr` / GraphQL is unavailable in cloud sessions; use `gh api`. PRs open ready for review (a draft
  can be marked ready with `gh api -X POST repos/Demonad112/monolith/pulls/N/ccr/ready_for_review`). Review requests to Demonad112
  fail (PR author).
- `.claude/settings.json` has no deny rules since 2026-12-14; the no-force-push / no-`main`-push rule still holds.

## Y4 report: RHR/HRV gap vs WHOOP on 4.0, code-read half (2026-12-16)

O1/O2 and the backup are not available here, so the numeric half is Y4b. Upstream defaults only (all Lab
toggles off). Gap from Y0: strap nights RHR 63-78 / HRV 26-65 vs the HC rows' RHR 45-56 / HRV 61-89.

1. **RR channel (`WHOOP4_RR_INTERVALS_SQL`, `WhoopDao.kt:164`).** A WHOOP 4 scores one RR source per UTC
   hour, in order ch8 (type-47 history) > ch9 (type-40 live) > ch10 (0x2A37, stamped on receipt) > untagged.
   Channels never mix inside an hour, and an exact `(ts, rrMs, seq)` collision is promoted to ch8. Side
   effects: an hour with any ch8 beat drops all its ch9/ch10 beats, even if ch8 covers only minutes of it;
   an hour without ch8 scores ch10, where every beat of one notification shares a second. Y0's ch10 (~5x
   ch8's count, median-RR HR +4-5 bpm) is one of these: if ch10 over-counts, the #1118 gate (beat-time /
   wall-clock > 1.10, `HrvAnalyzer.kt:439`) blanks the **whole session's** HRV, not just that hour.
2. **HRV (`SleepStager.sessionAvgHRV`).** Mean of per-5-min-window RMSSD over the whole detected session,
   Malik-cleaned and gap-aware, ≥ `MIN_BEATS` clean beats per window; daily = in-bed-weighted mean across the
   session pool. Lipponen (B2) and SWS-only (F1) apply only with their Lab toggles. Over-called wake (Y3)
   enters every window average, so HRV is pulled down by it. That matches the direction of the gap, but the
   size needs Y4b (whole-session vs SWS vs last-SWS on the same nights).
3. **RHR (`SleepStager.sessionRestingHR`).** Lowest 5-min bin mean (≥ 5 samples, ≥ 25 bpm) inside the
   longest physiology session (#2522). That is a **minimum**: adding wake time to a session cannot raise it,
   and any longer-window definition (stage mean, last-SWS mean) sits at or above it. So neither Y3's
   over-detection nor the method can produce a 15-20 bpm gap. Y0 also found the whole-day lowest 5-min mean
   at 61-75 and ch8 RR-derived HR agreeing with the stored bpm. Either the HC RHR rows are not this
   strap's nights (O1: which app wrote them) or the strap reads high on the wrist (O2). **No scoring change
   follows from the code.** Nadir HR is the same number.
4. **PRSA `thin_coverage` (`Prsa.kt:82`).** Abstains below 200 DC anchors after B2 cleaning, over the
   wake day's main-sleep RR (`PrsaResolver`). A real 4.0 night has tens of thousands of beats, so this
   abstain means that day has no strap session with RR (after the Dec 15 re-pair the phone DB has no Dec
   3-13 nights; HC schedule or stage-less sessions carry no RR). It is not an RR-density problem.

Y4b, per night: hour-by-hour chosen channel and each channel's coverage ratio; whether #1118 blanked the
session; RMSSD whole-session / SWS / last-SWS; lowest 5-min HR vs the HC RHR row and its writer (O1);
WHOOP app RHR/HRV for the same nights (O2); the fraction of ch10 beats that repeat a ch8 beat 1-2 s off.
Candidate if Y4b shows partial-hour loss: choose the channel per 5-min window instead of per hour (Lab, off).

### Y4b night 1 (Dec 16 one-night backup, 2026-12-16)

One-night `.noopbak` (schema 42, ~5 MB, exported Dec 16 17:12 local), read read-only outside the repo; aggregates
only. One `my-whoop-noop` session, 01:14-10:09 local (535 min, UTC-7 assumed), stored eff 0.975, RHR 69,
HRV 21.3 ms, readiness 1.1 %, `hrv_rr_overcount` 0. Owner: the WHOOP app is not in use and no reference exists, so O2 cannot run (D8).

| Measure | ch8 (history) | ch10 (0x2A37) |
|---|---|---|
| Chosen by the hour rule | all 10 UTC hours (ch8 has beats in each) | never |
| Per-hour coverage (seconds with a beat / seconds) | 0.04-0.51 (session 0.22) | 0.60-0.97 (0.83-0.97 before the last hour) |
| 5-min windows with ≥ 20 clean diffs (of 107) | 46 | 106 |
| RMSSD whole session, mean / median of windows (ms) | 20.8 / 17.5 | 18.6 / 16.5 |
| RMSSD inside deep stages, mean (windows) | 16.7 (9) | 12.6 (26) |
| RMSSD last deep stage (6 min, 2 windows) | 22.9 | 21.8 |
| HR from median RR (bpm) | 81.7 | 86.2 |
| ch10 beats repeating a ch8 beat (same RR, ±2 s) | - | 0.5 % |

HR stream: session median 82, p10 72, lowest 5-min mean 69.2 (= stored RHR). Stages: light 301, deep 102,
REM 108, wake 10 min. Readings:
1. **Partial-hour loss is real but does not move the level.** The hour rule scores ch8 at 4-51 % coverage and
   discards a ch10 stream that covers almost every second; RMSSD agrees within ~2 ms either way. A per-5-min
   channel choice would more than double HRV's windows (stability), not change readiness inputs.
   Not worth a Lab switch on one night.
2. **ch10 is not ch8 duplicated** (0.5 %). Its median-RR HR sits +4.5 bpm above ch8 again (Y0: +4-5), with
   more beats per second covered, so short extra intervals remain the likely cause; it does not reach the score
   while ch8 exists in the hour.
3. **The strap itself reads ~82 asleep.** Both channels and the bpm stream agree; the #1118 gate did not fire.
   The gap to the HC RHR rows (45-56, Nov 24-Dec 6, writer unknown, O1) is data, as Y4a §3 said. No
   independent reference exists (D8), so the strap value is taken as the wearer's HR: **no scoring change**.
4. **Deep-stage RMSSD below whole-night** (both channels) is the reverse of the usual SWS pattern (vagal
   dominance in N3); either deep is mis-staged on this night or HRV is depressed. Last-SWS (Herzig et al. 2017)
   rests on 6 min here and is not usable. Note for F1: SWS-only HRV would read lower, not higher, on this night.
5. **Readiness 1 % is the Y1 seed artifact**: own HRV 21 vs imported seed rows 60-121. Y1 ON is the fix to try.
## F3 report: 100 Hz pedometer on 4.0, code read (2026-12-16)

Question: does the WHOOP 4.0 path already deliver a raw IMU / accelerometer stream at a usable rate without a
new BLE command? **No. F3 is dropped (D3).** Code read only (`com.noop.ble`, `com.noop.protocol`, step paths);
no firmware or decompiled code.

Where 4.0 motion can come from:

| Carrier | What it holds | Rate | Sent today? |
|---|---|---|---|
| Type-47 `HISTORICAL_DATA` v24/v12 (`HIST_V24`, `HistoricalStreams.kt`) | DSP gravity vector `gravity_x/y/z` @40/44/48 (f32); HR, RR, SpO2/skin/resp raw. **No** dynamic acceleration, step counter or raw axes | ≤ 1 record/s (Y0: ≤ 1 Hz, ~1/3 of HR samples in December) | yes, every offload |
| Type-47 v25 (4.0 fw ≥ 1.92) | gravity i16 @73/75/77 + PPG; no HR | ≤ 1/s | decoded if the strap sends it; this strap sends v24 |
| Type-43 `REALTIME_RAW_DATA`, data_len 1917 ("R10/R11" IMU variant) | 100 samples/axis of accel (1/4096 g) + gyro (±2000 dps), columnar i16, plus HR/RR header (upstream schema note `whoop_protocol.json` `packets/REALTIME_RAW_DATA/variants/1917`, "Gen4-verified") | **100 Hz**, 1 pkt/s; the flood (IMU + 1921 optical) runs ~2.1 frames/s, ~3.8 KB/s | **stopped**: `runConnectHandshake` sends `SEND_R10_R11_REALTIME` (63) `[0x00]` on every connect (`WhoopBleClient.kt:9343`); Android never arms it (`WhoopBleClient.kt:9461`) and has no 1917 decoder. Swift notes the stop persists across reconnects |
| `REALTIME_IMU_DATA_STREAM` (51) / `HISTORICAL_IMU_DATA_STREAM` (52), `TOGGLE_IMU_MODE` (106), `Whoop5RawImu` | 1244-B 100 Hz 6-axis buffer | 100 Hz | 5/MG only (`startGroundTruthImuCapture` refuses other families; 52 is "never seen from a WHOOP 4") |
| v18 `dynamic_acceleration` @41, `step_motion_counter` @57, `V18AuxSample` | gravity-removed magnitude, strap step counter, aux slots | 1/s | 5/MG v18 decode only, so on 4.0 `dynAccel` stays null and `v18AuxSample` empty (matches Y0) |

Step paths: `StepSample` rows come only from the 5/MG v18 `step_motion_counter` (`HistoricalStreams.kt:1143`);
`SleepAwareStepCounter` wraps `StepsCounter` over those ticks and only counts gravity/aux availability. On a 4.0
there is no strap step counter at all, so there is nothing to refine either.

Why this trips D3:
- **It needs a command Android never sends.** Raw IMU on 4.0 means arming R10/R11 (`63 [0x01]`, the Swift
  Live-tab / continuous-capture arm) instead of the connect-time stop. Opcode 63 is in the enum and written
  every connect, but only as "off"; turning it on is a new BLE write path with the BLE-safety hardware-evidence
  rule attached.
- **Realtime only.** The 1917 frames are not banked in history, so steps would exist only while the phone holds
  the link. Disconnected stretches (16-20 h/day of live persist in Y0 at best) count zero; that is not a
  pedometer.
- **Cost.** Upstream stops the flood on connect because it "eats BLE airtime and dominates the strap's flash
  (blocking dense biometric retention + disconnected operation)" and slows offload (the 60 s backfill idle
  watchdog exists for it); Swift calls it the battery-hungry part and has a marginal-radio fallback (#80) that
  stops arming it after repeated drops. 24/7 at ~3.8 KB/s is ~330 MB/day over BLE.
- **Not reachable from gravity.** ≤ 1 Hz gravity is far below gait frequency (~1.6-2.2 Hz, Nyquist ≥ 5 Hz
  for a usable pedometer); it cannot carry steps.

Follow-up: none opened. If ever wanted, the only scoped variant is a bounded, user-started 4.0 raw capture
(the Swift `captureRawAccel` shape) for a workout window, with a Phase 6 hardware log and a battery delta. That
is a new BLE command under D3, so it stays out of v1.

## Y3 report: sleep over-detection on 4.0, code-read half (2026-12-16)

Backup not in the cloud container, so the numeric half (Y3b) is open. Path read: `IntelligenceEngine` →
`AnalyticsEngine.analyzeDay` (`AnalyticsEngine.kt:480`) → `SleepStager.detectSleep` (`SleepStager.kt:1501`).
Live call passes no `sleepHRBaseline`; `useSleepStagerV2` only changes staging, not detection.

Detection ladder for one still run (constants in `SleepStager.kt`):
1. **Spine.** Gravity delta between consecutive samples < 0.01 g; a sample is "still" when ≥ 70 % of a rolling
   15-min window is still; runs break on class change or a gravity gap > 20 min; runs < 15 min merge into
   neighbours. Per-sample deltas, not angles: at ≤ 1 Hz with gaps, desk sitting reads still as easily as sleep.
2. **Sparse path.** `isGravitySparse` is true when gravity spans < 50 % of the HR span **or** any gravity gap
   > 20 min. With December's density (~1/3 of HR samples) the 4.0 nights very likely take it, which lets
   `buildRuns` and `bridgeSparseSleep` (gap ≤ 90 min, active ≤ 30/60 min) stitch runs while HR stays "in band".
3. **Length.** > 60 min and ≤ 16 h. A 10 h block passes.
4. **HR confirm (`confirmSleepWithHR`).** Run median HR ≤ `baseline` × 1.05, or × 1.30 when the run is
   posture-stable (≥ 90 % of ≥ 20 judged minutes with gravity variance < 0.05 g²). **`baseline` is the median
   HR of the whole read window**: day start − 30 h to the next local midnight (54 h for a past day,
   `StreamReadCap.LOOKBACK_SECONDS`, `sleepReadWindowEnd`). It mixes wake and sleep and moves with how much
   of the day was sedentary. At × 1.30, a run at median 94 passes whenever the window median is ≥ 72.3; at
   × 1.05, whenever it is ≥ 89.5. The same `baseline` × 1.05 decides "in band" for the sparse bridges.
5. **Off-wrist.** Drop at ≥ 50 % off-wrist coverage. Irrelevant here (HR present).
6. **Daytime guard, only if the run's centre is 11:00-20:00 local.** ≥ 90 min and `restingHR` (the lowest
   well-populated 5-min mean in the run) ≤ 0.95 × `baseline`. One quiet 5-min bin clears it, so a 4 h sedentary
   afternoon (Dec 8 14:02-18:06) can pass. Inside 3 h of an overnight wake the bar is 0.90 × (H7).
   **Overnight-centred runs face no dip test at all**: the Dec 10 23:14 → 09:13 block only had to pass step 4.

So the code admits exactly the shape Y0 reported: a long, still, overnight run whose HR never falls below
quiet wake (Trinder et al. 2001) is accepted as long as its median is within 5-30 % of a 54 h median that
itself includes that run. Nothing compares the run with the wearer's **own sleep HR**.

Dec 4 overlap (02:00-03:37 and 03:11-09:03 local): 26 min overlap, 27 % of the shorter session, under both
`SleepSessionDedup` bars (30 min, 50 % of the shorter), so both survive. Likely two day passes (Dec 4 and
Dec 5 windows) with different window medians and gravity reads cutting the run differently. To confirm in Y3b.

Y3b, per session (backup offline or O4 traces): median and p10 HR vs the window `baseline` the gate saw and vs
the day's own lowest sustained HR; posture-stable yes/no (which multiplier applied); `sparse` yes/no;
5-min z-angle change < 5° fraction (van Hees et al. 2015); minutes inside the HC schedule; the gate verdict.
The Y6 gate stays as written in `Y_PLAN.md`: ≥ 3 sessions flagged on stated criteria plus the owner's stated sleep/wake times (D8; O2 is not possible).

Y6 candidates, not decided (Lab, off; each is a test on the existing seam, upstream default pinned):
- **Own-sleep band**: thread `sleepHRBaseline` from `adaptiveOvernightHRBaseline` over the trailing nights'
  overnight medians (the parameter already exists, upstream never passes it live). Risk: circular on an
  over-calling history; seed it from nights that pass a dip test.
- **Overnight dip test**: apply the daytime guard's dip rule to overnight runs too, on a sustained dip
  (e.g. the median of the run's lowest third vs its first 30 min), per Trinder 2001.
- **Sparse gate**: below a gravity density floor, require the dip test before the sparse bridges stitch.

### Y3b night 1 (Dec 16 one-night backup, 2026-12-16)

Same backup as "Y4b night 1". The read window holds only ~20 h of data (the DB starts at the Dec 15 re-pair), so
the gate `baseline` is mostly this night.

| Session | Min | HR median / p10 | Gate baseline, ratio, mult | Posture-stable | Sparse | Grav/HR | z-angle Δ < 5° | Dip | Owner window | Flag |
|---|---|---|---|---|---|---|---|---|---|---|
| Dec 16 01:14-10:09 | 535 | 82 / 72 | 83, 0.99, × 1.05 | no (0.887 of 151 judged min, bar 0.90) | yes (gravity gaps to 25.6 min) | 0.25 | 0.63 of 27 adjacent 5-min pairs (50/107 blocks have gravity) | 0.119 | about right, no long awake stretch | no |

Column notes: ratio = session median / window median HR; mult = the multiplier `confirmSleepWithHR` applies
(posture-stable gives × 1.30); dip = 1 − (median of the lowest third of 5-min HR bins / median HR of the first
30 min), the Trinder 2001 candidate from the Y6 list; daytime guard does not apply (overnight-centred).

Readings: the run passed the strict × 1.05 band only because the window is mostly the run itself, the failure
mode the code read names; the night is still real (owner-confirmed, 12 % sustained dip, staged with 10 min
wake). The candidate dip test would have accepted it. **0/1 sessions flagged toward the Y6 gate (≥ 3).** Gravity
covers under half the 5-min blocks, so the z-angle column is thin; the HR side carries this night.

## Findings from the 2026-12-15 backup (2026-12-16, Y0)

Backup: 84 MB `.noopbak`, schema 42, exported 2026-12-15 17:31 UTC, opened read-only outside the repo
(private, never committed). Aggregates only. Spec and corrections: `Y_PLAN.md`.

- **MONOLITH scores nights on the 4.0.** 14 `my-whoop-noop` sessions over 11 nights (Dec 3-13), staged,
  efficiency 0.87-0.99; strap HR 16-20 h/day Dec 7-13. Stored history reaches MONOLITH while the WHOOP app
  is installed: RR channel 8 (historical) every day, plus 10 (standard) and 9 (realtime). The #50 claim
  "no on-device night scored" was wrong.
- **Readiness 1.4-13.9 % on Dec 4, 7-12 is a baseline-seed artifact.** `ChargeBaselines.history` (#2525)
  seeds HRV/RHR with imported nights until 14 valid own nights in the 21-day window. The imported rows
  (Nov 23-Dec 2, HRV 61-89 ms, RHR 45-56) sit about 2x off the strap's own nights (HRV 26-65, RHR 63-78),
  so every own night scores as a crash. `deviceEraEpoch` (#459) buckets both to WHOOP. Self-heal at ~Dec 23
  is conditional: the HC importer backfills a `my-whoop` row on any day without a computed row, and each
  re-seeds while own valid nights < 14.
- **Every `my-whoop` row is a Health Connect backfill**, not a WHOOP export (no recovery/strain/stages; the
  importer writes under the same id). Which app wrote HRV/RHR to Health Connect is not recorded (O1). The
  Dec 6 "99 % / 120 ms" note was not WHOOP's figure; Dec 2-6 readiness in the later backup is NOOP's own
  score from those rows.
- **"7h50m, no stages" is a schedule-shaped HC SleepSessionRecord**: 470 min at 14:10-22:00 local
  (21:10-05:00 UTC) every day, the #993 pattern (or a writer storing local time as UTC). The importer sums
  every session on the wake day with no per-source max or interval union, so a schedule plus a real night
  doubles `totalSleepMin` (Dec 3 ~934 in the later backup). #993 demotes bare totals on read only when a
  computed night exists.
- **Strap HR is high during detected sleep**: session median 73-98 bpm, p10 65-85; lowest 5-min mean per
  day 61-75 vs Health Connect RHR 45-56. HR from ch8 RR matches stored bpm. RMSSD agrees across ch8/ch10,
  but ch10 holds ~5x ch8's RR count and its median-RR HR is 4-5 bpm higher (extra short intervals?). Y4.
- **Sleep probably over-calls on 4.0**: e.g. Dec 10 23:14 → Dec 11 09:13 local, 599 min at median 94 bpm;
  Dec 8 14:02-18:06 at median 98. Gravity density fell to ~1/3 of HR samples in December, `dynAccel` null.
  Two own sessions overlap on Dec 4 (02:00-03:37 and 03:11-09:03 local). Y3.
- **F3**: gravity at ≤1 Hz, `v18AuxSample` empty: no raw IMU on the current path. Confirmed by the code read
  ("F3 report"); F3 dropped.
- **Later backup (Dec 16 00:53 UTC, ~1 MB)**: the phone DB no longer holds the strap raw data or the Dec 3-13
  nights; strap data restarts at a re-pair on Dec 15 20:51 UTC. Restoring the 84 MB backup (X1) brings them
  back (O3).

## Handoff (2026-12-15): L1, Q1, X plan, X1, X2, L2, X3 merged; X4 in review

- **L1 = #48** merged 2026-12-15 (cold `tools/verify.sh` PASS, 6936 tests; CI green).
- **Q1 = #51** and **X plan = #50** merged 2026-12-15.
- **X1 = #52** merged 2026-12-15 (CI green). Owner check open: restore while LINK UP.
- **X2 = #53** merged 2026-12-15 (CI green). Owner check: the sync line and chip appear after a sync.
- **X3 = #54** merged 2026-12-15. Owner check: Today on a day with no scored night reads NO NIGHT, not CALIBRATING.
- **L2 = #49** merged 2026-12-15 (Kotlin 2.0.21; see the Done row).
- **X4 = #55** (`claude/x4-calories-one-definition`): see the Done row. Owner check: the Calories tile matches upstream Today's Calories card for the same day.

Overlap with **#50** (X plan, docs-only draft from a parallel session, same screenshots): Q1 already ships
X3's abstain-text mapping and skin-temp tint and X4's MONOLITH side (imported-first calories, source subtitle,
vs-30d on the same series). Q1 duplicates upstream's #616 merge in `io.demonad.monolith.ui.DailyCalories`
rather than extracting a shared `com.noop.ui.CaloriesResolver`; X4 shrinks to that extraction plus the
upstream-unchanged pin. X3's remainder (`readinessState`, stageless Restoration brief) is #54. #50 finding: Dec 6 was
the last scored night, an imported WHOOP export; no on-device night has been scored yet (X1/X2/X5).

Seen on device but NOT fixed (data, not display; investigate on hardware):
- A night with total sleep (7h50m) but no efficiency and no deep/REM gives Restoration "--" (the brief now says "no stage detail", #54): upstream
  `restFromDaily` needs efficiency. **Answered (Y0):** the Health Connect schedule record, not sleep (Y5).
- Readiness 99% / HRV 120 ms on Dec 6: ~~WHOOP's own imported figures~~ **Corrected (Y0):** NOOP's own score from Health Connect rows.
- PRSA DC abstains `thin_coverage` on recent nights: check R-R coverage on 4.0 (V4 overlaps).

Next, in order (superseded 2026-12-16 by the Open list order above, spec `Y_PLAN.md`):
1. Y1, Y2 (code, unblocked); owner checks O1-O3.
2. Y3 spike; Y5 after O1; Y4 after O1/O2; then V4 replay, B2t, F3 code read, R1.

## Resume prompt

```
Repo Demonad112/monolith. Read CLAUDE.md, docs/monolith/STATE.md (incl. "Handoff"), docs/monolith/X_FIX_PLAN.md,
docs/monolith/Y_PLAN.md, then §5/§7 of docs/monolith/MONOLITH_NEXT_STEPS_PLAN.md. Take the next open Y item in
order (one branch + PR each, merge on green). Record V results via claude/v-hardware-results. Keep replies terse.
```
