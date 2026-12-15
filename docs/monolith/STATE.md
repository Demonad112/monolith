# MONOLITH state (2026-12-15)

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
| X3 honest empty states (rest after Q1): `MonolithReadouts.readinessState` (BUILDING < 4 prior HRV nights / NO_NIGHT with last scored night / SCORED; NaN = unscored), Today pillar sub + badge "NO NIGHT" vs "CALIBRATING", readiness brief "No night scored for Dec 14. Last scored night Dec 6", stageless-night Restoration brief ("Slept 7h50m, with no stage detail"), HRV/RHR tiles "No night scored" when the baseline exists; no "(imported)" tag (`DailyMetric` has no source; import and strap share `my-whoop`); `readinessStateTable` test | #54 |

## Open, in order

Continuation plan (2026-12-13), scope: ship-ready v1. One PR per item, branch `claude/<item>` from latest
`origin/main`, draft first, merge commits, STATE updated in the same PR, `tools/verify.sh` before the PR.

| # | Item | Branch | Depends | Done when |
|---|---|---|---|---|
| X4 | Optional: share one #616 calorie resolver between upstream Today and `DailyCalories` (Q1 shipped the behaviour as a MONOLITH copy) | `claude/x4-calories-one-definition` | - | one resolver, upstream value pinned; drop if not worth a `com.noop` edit |
| X5 | Co-resident overnight scoring (WHOOP app stays installed) | tbd | V6 | scope set from the V6 strap log |
| L2 | Kotlin 2.0.21 + KSP2 + Compose compiler Gradle plugin (now Kotlin 1.9.24, KSP 1.9.24-1.0.20, Compose compiler 1.5.14); keep AGP 8.5.2 / Gradle 8.7; regen locks and `verification-metadata.xml` | `claude/l2-kotlin2` | L1 | cold §7 green, Room schemas unchanged, byte-identity tests pass |
| V1-V5 | Hardware evidence (Addy lane, below). Gates v1; runs in parallel. V4 unblocked (G1 shipped) | `claude/v-hardware-results` | - | results recorded here, Addy to-dos moved to Done with dates |
| B2t | Tune `JITTER_ACF1_FLOOR` (-0.40) from V4 data | `claude/b2-jitter-tune` | V4 | value + rationale in PR, test updated, default path unchanged |
| F3 | 100 Hz pedometer. **Spike first**: does the 4.0 path already deliver a raw IMU stream without a new BLE command? Report only, no PR, if a new command or a big battery cost is needed | `claude/f3-pedometer` | V1-V4 | spike report here; a PR only with Phase 6 hardware log + battery delta. May be dropped |
| R1 | v1: decide each Lab toggle (keep off / flip default / remove) from V results; README; STATE "Done" final | `claude/r1-v1` | all above | merged; tag `v1.0` pushed from a local clone |

Order: X4 (optional) first (owner-facing bugs), L2 (#49 WIP) alongside; V1-V5 in parallel; B2t when V4 lands; F3 spike after
V; R1 last.

Dropped: F2 running VO2max (2026-12-13). Stored routes keep `LatLng` only (`WorkoutRow.routePolyline`,
`GpsSession` track, activity-file import), so per-segment speed does not exist; low value for physique training.

Decisions:
- D1 (confirmed 2026-12-13): upstream frozen at `2a1de76`; L1 -> L2 now. Re-sync only for BLE/security fixes.
- D2: the my-whoop audit below is a verification note only; don't "fix" `W_HRV` to match it.
- D3: drop F3 if it needs a new BLE command.
- D4: E1 shipped without BLE hardware evidence; V2 closes it. v1 is not done without it.
- D5: light mode under Obsidian: dark-only for v1, unless used outdoors.
- D6 (done): Open-Meteo CC BY 4.0 attribution is in `m_wx_note`.
- D7: every Lab feature (B2, B3, C5, E2, F1) gets a keep/flip/remove call at R1; no wear data = stays off.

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
| V6 | X5 input: after one night worn with the WHOOP app still installed, share Settings > Strap log (+ diagnostics export) | offload outcome lines, overnight live-persist coverage, sleep-detection abstain reason |
| V5 | Tag `legacy-edge-final` -> **`80b8a80`** (not `869ea20`), from a local clone (the sandbox proxy blocks tag pushes): `git fetch origin main && git tag legacy-edge-final 80b8a80 && git push origin legacy-edge-final` | tag on `80b8a80` |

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
- One PR per item, draft first, merge commits (never squash), §7 verification locally, CI `android.yml` confirms.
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
- `gh pr` / GraphQL is unavailable in cloud sessions; use `gh api`. PRs open as drafts; mark ready with
  `gh api -X POST repos/Demonad112/monolith/pulls/N/ccr/ready_for_review`. Review requests to Demonad112
  fail (PR author).
- `.claude/settings.json` has no deny rules since 2026-12-14; the no-force-push / no-`main`-push rule still holds.

## Handoff (2026-12-15): L1, Q1, X plan, X1, X2 merged; X3 in review

- **L1 = #48** merged 2026-12-15 (cold `tools/verify.sh` PASS, 6936 tests; CI green).
- **Q1 = #51** and **X plan = #50** merged 2026-12-15.
- **X1 = #52** merged 2026-12-15 (CI green). Owner check open: restore while LINK UP.
- **X2 = #53** merged 2026-12-15 (CI green). Owner check: the sync line and chip appear after a sync.
- **X3 = #54** (`claude/x3-honest-empty-states`): see the Done row. Owner check: Today on a day with no scored night reads NO NIGHT, not CALIBRATING.
- **L2 = #49** (`claude/l2-kotlin2`, draft, **WIP, never built**; owned by a separate session): version bumps + Compose plugin + doc rows only.
  CI is expected to fail until the locks are regenerated.

Overlap with **#50** (X plan, docs-only draft from a parallel session, same screenshots): Q1 already ships
X3's abstain-text mapping and skin-temp tint and X4's MONOLITH side (imported-first calories, source subtitle,
vs-30d on the same series). Q1 duplicates upstream's #616 merge in `io.demonad.monolith.ui.DailyCalories`
rather than extracting a shared `com.noop.ui.CaloriesResolver`; X4 shrinks to that extraction plus the
upstream-unchanged pin. X3's remainder (`readinessState`, stageless Restoration brief) is #54. #50 finding: Dec 6 was
the last scored night, an imported WHOOP export; no on-device night has been scored yet (X1/X2/X5).

Seen on device but NOT fixed (data, not display; investigate on hardware):
- A night with total sleep (7h50m) but no efficiency and no deep/REM gives Restoration "--" (the brief now says "no stage detail", #54): upstream
  `restFromDaily` needs efficiency. Find which path wrote that row (import vs strap staging) before changing anything.
- Readiness 99% / HRV 120 ms on Dec 6: per #50 these are WHOOP's own imported figures, not a MONOLITH score.
- PRSA DC abstains `thin_coverage` on recent nights: check R-R coverage on 4.0 (V4 overlaps).

Next, in order:
1. L2 on #49: `cd android && ./gradlew --write-locks :app:dependencies` (revert the two lock-exempt Robolectric
   lines), `--write-verification-metadata sha256`, KSP1 first (Room 2.6.1); try `ksp.useKSP2=true` only if Room
   builds with it. Done per the Open table: cold §7, `lintFullDebug`, `app/schemas/` unchanged, byte-identity
   tests, Jacoco budgets (re-pin only with the measured value, stated in the PR). STATE row, mark ready.
2. X plan (`X_FIX_PLAN.md`): X4 extraction (optional); X5 after V6.
3. V1-V5 (Addy, hardware) in parallel; then B2t, F3 spike, R1.

## Resume prompt

```
Repo Demonad112/monolith. Read CLAUDE.md, docs/monolith/STATE.md (incl. "Handoff"), docs/monolith/X_FIX_PLAN.md,
then §5/§7 of docs/monolith/MONOLITH_NEXT_STEPS_PLAN.md. Merge #54 (X3) once CI is green (mark ready, merge
commit). Then X4 (claude/x4-calories-one-definition, optional) per Handoff; L2 (#49) has its own session. Keep replies terse.
```
