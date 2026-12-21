# X plan: screenshot defects and "calibrating" despite daily wear (2026-12-15)

Source: owner screenshots of Today, Vitals, HRV/RHR/Calories detail and Backup (2026-12-15), read against `main` at `065d8a1`. Status lives in `STATE.md`; this file is the spec for X1-X5.

## Context

From the 7 screenshots plus the code:

1. **MONOLITH has never scored a night from the strap.** Every HRV/RHR reading is tagged "Whoop", which is `WhoopRepository.WHOOP_SOURCE` (an imported WHOOP export, Nov 24 to Dec 6, 13 nights). On-device nights would be tagged "On-device" (`my-whoop-noop`), and there are none. So readiness for Dec 7 to 15 is null. The official WHOOP app stays installed (owner's call). Upstream's own data says that a strap co-resident with the WHOOP app has its history trimmed before NOOP can read it (`docs/RR-OPTIMIZATION.md:55`: 3 of 8 nights had enough R-R).
2. **The 4.0 sync failure is invisible in the MONOLITH shell.** `DataWithheldVerdict.ownNotice` is false on a WHOOP 4.0 because it defers to upstream's banner (`lastSyncError`, `staleRecordBanner`, "history synced N ago" in `com/noop/ui/LiveScreen.kt:309`). `MonolithLiveScreen` and `MonolithTodayScreen` never render that banner, so the user gets no signal at all.
3. **The Readiness copy is wrong.** "Needs a few scored nights to build its HRV baseline" shows next to "BASELINE: 13 NIGHTS". The baseline exists; the problem is that last night was never scored (`MonolithTodayScreen.kt:191`, condition `recovery == null`).
4. **Restore fails** (`DataBackup.importFrom`, the post-swap quick_check at step 6b, SQLITE_IOERR_SHORT_READ). The staged file passed check 3c, so the backup itself is fine. Cause: `WhoopDatabase.close()` drops the singleton, but `WhoopRepository` keeps its `dao`, and the live HR persister (LINK UP, writing every few seconds) reopens the old helper mid-swap. That reopen recreates `-wal`/`-shm` on the file being replaced.
5. **The Calories tile shows "--" / "HR estimate" while Health Connect has the value.** The MONOLITH tile reads only `activeKcalEst`. Upstream #616 defines one calorie value, imported-first (`TodayScreen.kt:684-703`), and the tile breaks it.
6. **Smaller copy and tint bugs:**
   - The DC card prints the raw wire code ("No reading: thin_coverage", `AnalyticsCards.kt:49`).
   - "No reading" for skin temp is tinted optimal green.
   - The imported-day Restoration brief reads "-- deep and -- REM. Restoration --." (an import has no efficiency or stages, so `restFromDaily` returns null).

Not a bug: the Dec 6 values (99% readiness, HRV 121) are WHOOP's own imported figures.

**Do now (workaround):** disconnect the strap (Devices → Disconnect, or Bluetooth off), then retry Restore. That stops the live writer that races the swap.

> **Update (2026-12-15):** Q1 (#51) shipped the calorie tile (imported-first, source shown), the abstain-reason text, neutral tints for absent values, and Vitals Monitor reading the newest scored night. X3 keeps only the readiness `NO_NIGHT` state and the imported-sleep brief; X4 shrinks to an optional single-resolver extraction.

## Step 0: diagnose the co-resident nights (no PR, runs in parallel)

After one more night, the owner shares the strap log and the diagnostics export (Settings → Strap log → Share). Read three things from it:
- **Offload outcomes:** `banked nothing`, `staleRecordLine`, the empty streak, and whether the trim cursor advanced.
- **Live-persist coverage overnight:** live insert failures, disconnects, and Doze gaps.
- **Why the engine did not produce a night:** sleep detection abstained, or there was no data.

This decides X5 (below). If the live stream is banked all night, the engine should be able to score from it. If the link drops overnight, the fix is connection keep-alive, not scoring.

## Items (one branch and one PR each, from latest `origin/main`; STATE.md row in the same PR)

### X1 `claude/x1-restore-swap`: race-free restore (do first, owner is blocked)
- `importFrom` keeps steps 1 to 3c (validate and quick_check the staged file). Then it stops swapping live:
  - It moves the staged file to `noop_whoop.db.pending-restore`, along with the settings file.
  - It writes a marker and returns `NeedsRestart`. The caller already exits the process.
- New `io.demonad.monolith.backup.PendingRestore.applyIfPresent(context)` is called first in `Application.onCreate` / `MonolithBoot`, before anything can open the DB. It:
  - snapshots the current DB to `.import-bak`
  - copies the pending file over the DB and deletes the sidecars
  - runs the existing quick_check (`sqliteQuickCheckFailure`, made `internal`)
  - rolls back on failure
  - applies `BackupSettingsBridge`
  - clears the marker
  - records the outcome in prefs so the next screen can show it.
- Reuse the existing rollback and quarantine logic in `DataBackup.kt` (moved, not duplicated). Each `com.noop` edit (DataBackup, Application hook) gets a row in `UPSTREAM.md`.
- Fix the failure copy. It must not claim the backup is damaged when the staged file passed.
- Tests (Robolectric, real files):
  - a pending file swaps in
  - a corrupt pending file rolls back and keeps the old DB
  - no marker means no-op
  - a marker with a missing file clears itself
  - existing `DataBackup` tests stay green.

### X2 `claude/x2-sync-visibility`: show strap sync state in the MONOLITH shell
- `MonolithLiveScreen` renders the same sync line upstream shows: backfilling with chunk count / `lastSyncError` / "history synced N ago". Read `LiveState` directly; no new resolver.
- Today gets a compact chip under the day strip (e.g. "SYNC: no history 3×" or "SYNCED 2h AGO"), shown only when there is something to say.
- On a 4.0 with `emptyStreak ≥ 3` while live HR works, add a one-line, hedged hint: the strap's stored history may be going to another app (e.g. the WHOOP app); MONOLITH scores nights from what it records live, so keep it connected overnight.
- Tests: pure copy function in `io.demonad.monolith.ui` (state → copy). The existing `DataWithheldSingleResolverTest` still holds.

### X3 `claude/x3-honest-empty-states`: readiness and vitals stop saying "calibrating" when they aren't
- New pure `MonolithReadouts.readinessState(day, priorDays)`:
  - `BUILDING` when the baseline has fewer than 4 nights: keep the current copy.
  - `NO_NIGHT` when the baseline exists and this day has no score: "No night scored for {day}. Last scored night {date} ({source}). Wear overnight and sync."
  - `SCORED`.
- The pillar sub reads "NO NIGHT", not "CALIBRATING", in the `NO_NIGHT` case. HRV/RHR tiles and Vitals Monitor rows show "No night scored" instead of "Baseline building" when a 30-day range exists.
- `AnalyticsCards`: map `AbstainReason.wire` to strings (`thin_coverage`, `need_baseline`, …) and fall back to the code.
- Skin temp "No reading" gets the ash tint.
- The Restoration brief on a day with sleep but no stages: "Slept 7h 50m (imported, no stage detail)."
- New strings in `monolith_ui_strings.xml` (escape `'`, check with aapt2). Run the vocabulary and design-token gates.
- Tests: `readinessState` table test, abstain-reason mapping test.

### X4 `claude/x4-calories-one-definition`: one calorie value
- Extract upstream's #616 block (`TodayScreen.kt:690-703`) into `com.noop.ui.CaloriesResolver.byDay(repo, strapId)`. This is an additive extraction with an `UPSTREAM.md` row, and upstream behaviour is unchanged.
- `TodayScreen` and `MonolithTodayScreen` both call it. The tile subtitle names the source ("Health Connect" / "HR estimate"); the vs-30d delta uses the same series.
- Tests:
  - the resolver is imported-first and falls back to the estimate
  - pin that upstream Today's value is unchanged for a fixture.

### X5 (gated on Step 0): co-resident overnight scoring

> **Superseded (2026-12-16) by `Y_PLAN.md` (Y1-Y6).** The 2026-12-15 backup shows MONOLITH does score nights from the 4.0 with the WHOOP app installed (stored history arrives on RR channel 8 daily; 11 nights Dec 3-13). Readiness reads 1-14 % because the Charge baseline is seeded with Health Connect rows about 2x off the strap's own HRV/RHR. Context #1 below ("never scored a night") and "Not a bug: the Dec 6 values" are wrong: every `my-whoop` row is a Health Connect backfill, not a WHOOP export, and Dec 2-6 readiness is NOOP's own score.
Scope decided by the diagnostics:
- **Live stream banked all night, but the engine abstains on coverage:** document the abstain reason in-app (X3 already surfaces it) and evaluate whether the engine's coverage floor is reached. No threshold changes without evidence.
- **Link drops overnight:** a keep-alive / reconnect investigation. This is a BLE change; name in the PR what still needs a strap to confirm.

Recorded in STATE.md as a hardware-lane item if it needs nights of data.

## Order
X1 → X2 → X3 → X4. Step 0 runs alongside them; X5 comes after Step 0. Add X1 to X5 to the STATE.md Open list in X1's PR.

## Verification (each PR)
```bash
cd android && ./gradlew --no-build-cache --rerun-tasks assembleFullDebug testFullDebugUnitTest
cd .. && bash ci/check-design-tokens.sh && bash ci/check-vocabulary.sh && bash ci/check-permissions.sh
```
(or `tools/verify.sh` cold). `VocabProseGuardTest`'s ratchet must not go up.

On-device checks (owner):
- **X1:** restore while the strap is LINK UP; the app restarts with the restored data and the restore outcome is shown.
- **X2:** the sync line and chip appear after a sync.
- **X3:** Today reads "No night scored … last scored Dec 6".
- **X4:** the Calories tile matches the Health Connect detail list.
