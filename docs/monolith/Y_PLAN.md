# Y plan: replaces X5 (2026-12-16)

Source: owner backup `.noopbak` (84 MB, schema 42, exported 2026-12-15 17:31 UTC), read read-only outside the repo, plus a code read of `main` at `059aa3d`. Status lives in `STATE.md`; this file is the spec for Y0-Y6. The backup itself is private health data: never commit it or any raw rows from it; only the aggregates below.

## Context
The 84 MB backup (schema 42, exported 2026-12-15 17:31 UTC) shows that MONOLITH *does* score nights from the 4.0. Readiness reads 1-14 % because the Charge baseline is seeded with imported nights that sit about 2x off the strap's own values. X5's premise ("never scored a night") is wrong. This plan records what was checked, then fixes the seed (Lab), the copy, and the HC sleep inflation. Sleep detection and the RHR gap get spikes first; no code changes there without evidence.

### Verified (2026-12-16, backup opened read-only)
- Own nights: `my-whoop-noop` dailyMetric for Dec 4 and 7-12, recovery 1.4/2.2/13.9/2.0/10.3/4.6/6.0. There are 14 own sleepSessions across 11 nights (Dec 3-13). RR is stored on ch8 (Oct 30 to Dec 15), ch10 and ch9. **Confirmed.**
- Imported rows: `my-whoop` Nov 23 to Dec 2, HRV 61-89, RHR 45-56. Own nights: HRV 26-65, RHR 63-78. **Confirmed.** Seam: `ChargeBaselines.history` (`com/noop/analytics/ChargeBaselines.kt:74`). It is called from `IntelligenceEngine.kt:1569-1580` (pass 2) and `ChargeBaselines.resolve` (`AppViewModel.kt:802`).
- Schedule rows: stage-less HC sleep at 14:10-22:00 local (21:10-05:00 UTC), 470 min, every day. **Confirmed.**
- Strap HR during sessions: median 73-98, p10 65-85. HR from RR on ch8 matches the stored bpm. The lowest 5-min mean per day is 61-75. **Confirmed.**

### Framing corrections
1. **HC rider vs real export can't be told apart reliably, and it doesn't need to be.** The HC importer writes `DailyMetric` under `my-whoop`, the same id as a WHOOP CSV (`HealthConnectImporter.kt:58,825`). DailyMetric has no source column, and `dataOrigin` is not kept for RHR, HRV or sleep. There is a fingerprint (`WhoopRepository.bareSleepAggregate` plus null recovery/strain/efficiency), but a real WHOOP export carries the same ~2x algorithm gap. So the toggle drops **all** imported seed nights. Every `my-whoop` row in this backup is HC-shaped; there was never a CSV export (this also corrects #50 and STATE).
2. **"WHOOP-app values" is unverified.** The importer does not record which app wrote HRV, RHR or sleep, so it could be Samsung Health or another writer. Owner check O1.
3. **Self-heal at ~Dec 23 is conditional.** The HC importer backfills a `my-whoop` row for every day that has no computed row (`coveredDays`). Each such row re-seeds while there are fewer than 14 valid own nights in 21 days.
4. **New:** own sessions overlap on Dec 4 (02:00-03:37 and 03:11-09:03 local).
5. **New:** ch10 has ~5x as many RRs as ch8. Its HR from median RR is 4-5 bpm above bpm and ch8, so ch10 likely carries extra short intervals. RMSSD agrees across channels; mean RR does not.
6. **New:** 14:10-22:00 local is either an afternoon schedule or a writer that stored local wall-clock as UTC, which would make the real schedule 21:10-05:00 local. Owner check O1.
7. **Restore trade-off.** X1 restore is a full replace: everything recorded after the export (Dec 15 re-pair onward) is lost, and the restored imports re-seed. **Do not Recalibrate after a restore**: `recalibrateRecoveryBaselines` sets epoch = now, which drops the restored own nights too. Without a restore, Recalibrate is the zero-code fix today.

## Owner actions (no PR)
- **O1:** Health Connect app → Browse data → HRV, Resting HR, Sleep: which app wrote each, and the schedule record's source and clock.
- **O2:** WHOOP app vs MONOLITH for Dec 4, 7 and 12 (or 2-3 new nights): RHR, HRV and sleep window.
- **O3, pick one:** (a) restore the 84 MB backup, then turn Y1 on once it ships; or (b) no restore, Recalibrate now.

## Items, in order (one branch and one draft PR each, from latest `origin/main`; STATE.md row in the same PR)

### Y0 `claude/y0-findings-docs`: docs only
- STATE.md: fix #50's "no on-device night scored", "WHOOP's own figures" (Dec 6) and the "7h50m" note (HC schedule record). Add the verified findings and corrections 1-7. Readiness Dec 2-6 in the 1 MB backup is NOOP's own score.
- X_FIX_PLAN.md: mark X5 superseded by this plan. Open list: X5 → Y1-Y6.
- Record V6 as mostly answered (see the V table). Aggregates only: no raw rows, no timestamps finer than the session.
- Done when: merged; the doc gates pass.

### Y1 `claude/y1-own-only-charge-baseline`: Lab `monolith.lab.ownOnlyChargeBaseline` (default OFF)
- **Hook:** an additive `@Volatile var seedFromImport = true` on `ChargeBaselines`, set only by `MonolithLab`. `history()` uses `imported` while it is true, `emptyList()` while it is false. One hook covers both seams: the engine's pass 2 and `ChargeBaselines.resolve` (dashboard rows, calibration count, confidence tier). `UPSTREAM.md` row. Android-only, no twin (same as the existing HrvAnalyzer/StrainScorer hooks).
- **Pass snapshot:** the flag joins the pass snapshot (G1 pattern: `NightlyHrvMode.current` at `AppViewModel.kt:1252` and `WhoopBleClient.kt:3212`, keyed at `IntelligenceEngine.kt:507/538`). Flipping it re-scores, and the all-off key stays unchanged.
- **Check pass 1:** `hrvBase1`/`rhrBase1` (`IntelligenceEngine.kt:747`) fold `hist` directly. Confirm that pass-1 recovery is never persisted; if it is, gate that too.
- **Behaviour:** with the toggle ON there are no imported nights. Fewer than 4 own nights means BUILDING (honest null). Respiration's `deviceEraEpoch` stays as is.
- **Method:** a composition rule, not a new score. Individual HRV baselines must come from one measurement method (Plews et al. 2012, 2013). The devices disagree beyond any agreement band (Bland & Altman 1986). Upstream's own #2525 comment says "different algorithms, never mixed past the cold start".
- **Settings:** a switch in `MonolithSettingsCard` (Lab group).
- **Tests:** `history()` default output pinned against a golden fixture (seed case + handoff case); toggle off means `seededByImport=false`, `importedNights=0`, and own-only values; engine pass-2 snapshot key all-off byte-identical; `resolve` follows the flag.
- **Risk:** a small rescore of the 21-day window on flip. Accepted.
- **Done when:** §7 passes. Owner check: with the backup restored and the toggle ON, Dec 9-12 readiness lands in a normal band and the logLine reads `hrv=own/N`.

### Y2 `claude/y2-readiness-seed-honesty`: say when the baseline is seeded by import
- **Source:** `AppViewModel.chargeBaselines` → `Resolved.hrvHistory.{seededByImport, ownValidNights, importedNights}`. No new resolver.
- **Copy:** `MonolithReadouts.readinessState` gets a SEEDED flag (or sub-state). Readiness pillar and brief: "Compared against N imported nights until 14 own nights (X so far)." Then: "Recalibrate (restarts from tonight)" or the Y1 Lab switch if it is present. Strings in `monolith_ui_strings.xml`, run through the vocab/design gates. `VocabProseGuardTest` ratchet must not go up.
- **Tests:** a `readinessState` table row for seeded, a copy test, and a pin that no seed line shows when `seededByImport=false`.
- **Depends on:** Y1 (for the pointer copy only).
- **Done when:** §7 passes. Owner check: the line shows on a seeded day and disappears with Y1 ON.

### Y3 spike: sleep over-detection on 4.0 (report only, results into STATE via a docs PR)
Status (2026-12-16): code-read half done (Y3a, STATE "Y3 report"); numeric half is Y3b, from the backup offline or owner check O4 (Test Centre → Sleep & Rest traces). Night 1 (Dec 16 one-night backup) recorded in STATE "Y3b night 1": not flagged, 0/1; nights 2-3 from O5.
- **Per session on this backup:** HR median and p10 against the day's own HR distribution; minutes with z-angle change < 5° per 5 min (van Hees et al. 2015, HDCZA); gravity density per HR sample; overlap with the HC schedule; the Dec 4 overlapping sessions; which upstream detector path fired (read `SleepStager`/detector thresholds).
- **Physiology check:** NREM HR falls below quiet wake (Trinder et al. 2001). A 10 h block at median 94 with no dip counts as evidence of wake.
- **Script:** outside the repo, never committed; only aggregates go into STATE.
- **Gate for any fix (Y6):** at least 3 sessions flagged on stated criteria, plus the owner's stated wake time (STATE D8; O2 is not possible).

### Y4 spike: RHR/HRV gap vs WHOOP (report only)
- **Split (2026-12-16):** Y4a code read shipped (STATE "Y4 report"); Y4b numeric half gated on O1, O2 and the backup. Night 1 recorded in STATE "Y4b night 1". O2 is not possible (WHOOP app not in use, 2026-12-16); no reference will exist (STATE D8): Y4b closes on strap-internal data.
- **Raw data:**
  - ch8 vs ch10 vs ch9 per night: RR counts, the short-RR fraction, the Lipponen & Tarvainen 2019 artifact classes (B2's classifier, offline).
  - RMSSD per Task Force 1996 on whole-night, last-SWS (Herzig et al. 2017) and lowest-HR windows.
  - Nadir HR and the engine's `rhr_primary_session`.
  - Why PRSA abstains `thin_coverage`.
- **No scoring changes without evidence.** Possible outcomes: an ingest bug (ch10 duplicates), a different window definition (Lab candidate), or real physiology/over-detection (Y3).

### Y5 `claude/y5-hc-sleep-guard`: Health Connect sleep total
Status (2026-12-16): shipped as #60 before O1 (the rule is source-agnostic); O1 and the backup replay remain owner checks.
- **Facts (code read):**
  - `HealthConnectImporter` sums every SleepSessionRecord on the wake day (`b.sleepMin += totalMin`). There is no per-source max (unlike steps, #589) and no interval union.
  - A stage-less record contributes its full span. Sessions are written under `my-whoop`.
  - #993 already demotes bare totals on the read side, but only when a computed night exists. HC-only days and the importer sum are uncovered.
- **Fix:** an additive hook at write-out, Lab `monolith.lab.hcSleepGuard` (default OFF per rule; flip proposed at R1). For each source package, take the union of its intervals, then the max across sources (the #589 rule). Drop the schedule shape: stage-less and the same local clock span (±2 min) on ≥3 of the 7 prior days. Session rows follow the same filter. `UPSTREAM.md` row.
- **Gated on:** O1 (the writer's package).
- **Tests:** a fixture with schedule + real overlapping sessions gives the real minutes; a single real night is unchanged; default OFF is byte-identical (pin).
- **Done when:** §7 passes, and a 1 MB-backup replay of Dec 3/4 reads ~467, not 933.

### Y6 (conditional on Y3): sleep-detection guard on 4.0
Scope set by the Y3 report (e.g. a wake veto on sustained HR with no dip, or a sparse-motion gate), Lab default OFF. Dropped if Y3 finds nothing.

## Status of the existing items
| Item | Now |
|---|---|
| V1 causal alarm, V2 Tasker, V3 weather, V5 tag | Unchanged, owner. (Strap DOUBLE_TAP events exist in the backup; the Tasker side is still unproven.) |
| V4 | **Can run offline:** the jitter gate's input is RR, and this backup holds 11 nights. Replay it outside the repo after Y3 (to exclude wake). The toggle-ON nights are no longer required. |
| V6 | **Mostly answered:** live persist 16-20 h/day, ch8 history reaches MONOLITH, nights are detected. Still missing: strap-log offload lines (banked nothing / trim cursor), whether nights after the Dec 15 re-pair score, and whether the history keeps arriving with the WHOOP app installed. One strap-log share after a night is enough. |
| X5 | Superseded by Y1-Y6. |
| B2t | After the V4 replay (and Y4's channel finding). |
| F3 | Dropped (D3) after the code read: raw 4.0 IMU only on the R10/R11 realtime stream, which needs a command Android never sends. See "F3 report" in STATE.md. |
| R1 | Last. Adds keep/flip/remove calls for Y1, Y5 and Y6. |

**Order:** Y0 → Y1 → Y2 → Y3 → Y5 (after O1) → Y4a → Y4b (with O5, D8) → Y6? → V4 replay → B2t → R1 (F3 dropped). V1-V3/V5/V6 run in parallel.

## Verification (each code PR)
`tools/verify.sh` (cold), or the §7 commands, plus `lintFullDebug` for UI PRs. Pin tests prove that the upstream defaults are byte-identical. Backup data stays outside the repo, opened read-only, and is never committed or sent anywhere.
