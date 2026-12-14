# MONOLITH state (2026-12-14)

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
| L1 lint re-enabled: `lintFullDebug` + baseline (571 issues), test sources ignored, lint heap 4g, CI step in `android.yml`; lockfile unchanged (lint configs already locked) | #PR |

## Open, in order

Continuation plan (2026-12-13), scope: ship-ready v1. One PR per item, branch `claude/<item>` from latest
`origin/main`, draft first, merge commits, STATE updated in the same PR, `tools/verify.sh` before the PR.

| # | Item | Branch | Depends | Done when |
|---|---|---|---|---|
| P1 | Vocabulary prose: ~479 NOOP-term literals in `com.noop.ui` (274 in `AppChangelog.kt`, excluded; many are keys/logs). Add a source-scan guard test pinning the display-literal count (ratchet down only), then wrap with `MonolithVocab.label`, one screen per commit. D6 (Open-Meteo CC BY in `m_wx_note`) already done | `claude/p1-vocab-prose` | - | `ci/check-vocabulary.sh` green, guard at its floor, no upstream string changes |
| L2 | Kotlin 2.0.21 + KSP2 + Compose compiler Gradle plugin (now Kotlin 1.9.24, KSP 1.9.24-1.0.20, Compose compiler 1.5.14); keep AGP 8.5.2 / Gradle 8.7; regen locks and `verification-metadata.xml` | `claude/l2-kotlin2` | L1 | cold §7 green, Room schemas unchanged, byte-identity tests pass |
| V1-V5 | Hardware evidence (Addy lane, below). Gates v1; runs in parallel. V4 unblocked (G1 shipped) | `claude/v-hardware-results` | - | results recorded here, Addy to-dos moved to Done with dates |
| B2t | Tune `JITTER_ACF1_FLOOR` (-0.40) from V4 data | `claude/b2-jitter-tune` | V4 | value + rationale in PR, test updated, default path unchanged |
| F3 | 100 Hz pedometer. **Spike first**: does the 4.0 path already deliver a raw IMU stream without a new BLE command? Report only, no PR, if a new command or a big battery cost is needed | `claude/f3-pedometer` | V1-V4 | spike report here; a PR only with Phase 6 hardware log + battery delta. May be dropped |
| R1 | v1: decide each Lab toggle (keep off / flip default / remove) from V results; README; STATE "Done" final | `claude/r1-v1` | all above | merged; tag `v1.0` pushed from a local clone |

Order: P1 any time; L2 next (L1 done); V1-V5 in parallel; B2t when V4 lands; F3 spike after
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

## Handoff (2026-12-14): next two batches

State at handoff: G1 is #46 (draft, CI `build-and-test` green, all-off byte-identity pinned by `LabRescoreTest`);
merge it before starting so both batches branch from a `main` that has it. Nothing else open.

**Batch 1: P1 vocabulary prose** (`claude/p1-vocab-prose`, from latest `origin/main`, own draft PR).
1. Guard first: a JVM unit test (`io.demonad.monolith`) that scans `android/app/src/main/java/com/noop/ui/**/*.kt`
   for string literals containing a NOOP term (Charge, Recovery, Effort, Strain, Rest, Journal, Health Monitor,
   NOOP; same list as `MonolithVocab.rules`), excluding `AppChangelog.kt`, log/diag lines (`diag(`, `log(`,
   `externalLog(`, `Log.`), pref keys and `TestCentre` tags, and pins the count of what remains (display text).
   Ratchet: the test fails if the count goes UP or drops below the pinned floor without the pin being lowered.
2. Then wrap display literals with `MonolithVocab.label(...)` one screen per commit (Today, Sleep, Vitals,
   Trends/Load, Settings, then the rest), lowering the pin in the same commit. Never edit upstream
   `strings.xml`; if a string is a resource, it is already handled by `monolith_vocab.xml`.
3. Don't touch BLE, analytics or stored keys. Done when `ci/check-vocabulary.sh` is green, the guard sits at its
   floor, §7 passes.

**Batch 2: L1 lint re-enable, then L2 Kotlin 2** (`claude/l1-lint`, then `claude/l2-kotlin2` stacked or after merge).
- L1: workflow edits are allowed (deny rules removed 2026-12-14). Steps: `cd android && ./gradlew lintFullDebug --write-locks`;
  `git diff` the lockfiles and confirm additions only (no version changes); `lintFullDebug` with
  `lint { baseline = file("lint-baseline.xml") }` and `./gradlew updateLintBaseline`; add a lint step to
  `android.yml` and drop the "No lint step" header comment; also update the Gotchas line "Lint is off".
- L2 (only after L1 is merged): Kotlin 1.9.24 -> 2.0.21, KSP 1.9.24-1.0.20 -> 2.0.21-1.0.2x (KSP2), Compose compiler
  1.5.14 -> `org.jetbrains.kotlin.plugin.compose` plugin; keep AGP 8.5.2 / Gradle 8.7. Regenerate locks
  (`--write-locks`) and `--write-verification-metadata sha256`. Done when cold §7 is green, `app/schemas/` is
  unchanged, the byte-identity tests (HrvSws, LabRescore, PersonalQuietLoad, RrArtifactClassifier) pass, and
  the `IntelligenceEngineJacocoBudgetTest` budgets still hold (Kotlin 2 codegen can move bytecode size: if it
  does, re-pin with the measured value and say so in the PR, don't refactor upstream code to fit).

Per batch: `tools/verify.sh` cold before the PR (the `--tests` filter mode fails on a cold tree: Room schema
oracle), STATE "Done" row + Open-list update in the same PR, draft, report the link, don't watch.

## Resume prompt

```
Repo Demonad112/monolith. Read CLAUDE.md, docs/monolith/STATE.md (incl. "Handoff"), then §5/§7 of
docs/monolith/MONOLITH_NEXT_STEPS_PLAN.md. Do the two batches in STATE "Handoff": P1 vocabulary prose, then
L1 lint (then L2 if L1 merges). One branch + draft PR per item from latest origin/main, tools/verify.sh
cold before each PR, STATE updated in the same PR. Keep replies terse.
```
