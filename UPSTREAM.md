# Upstream

MONOLITH v2 is built on **NOOP** by NoopApp, licensed PolyForm Noncommercial 1.0.0.

| Field | Value |
|---|---|
| Upstream repo | https://github.com/ryanbr/noop |
| Pinned commit | `2a1de76` ("feat(analytics): give women Banister's published multiplier") |
| Upstream version | `versionName 12.1.0`, `versionCode 558` |
| Imported on | 2026-12-07 (Phase 0) |
| MONOLITH version | `1.0.0` (versionCode 1) on upstream `12.1.0` / 558 |
| Pre-rebase MONOLITH | tag `legacy-edge-final` (`80b8a80`) |

## What was imported

The full upstream tree at the pinned commit (`git archive 2a1de76`), with the layout unchanged, so that
syncs map path for path. The Android app is `android/` and builds on its own. The Swift sources
(`Strand/`, `Packages/`, `Tools/`) stay in the tree because Android unit tests read them as parity
oracles (`DecoderOracleTest`, `SchemaOracleTest`, `GermanLocalizationTest`, source-guard tests). MONOLITH
does not ship an iOS app.

Removed from the import:

| Path | Why |
|---|---|
| `.github/` | Upstream release, AltStore and Swift workflows need upstream secrets. Replaced by `.github/workflows/android.yml`. |
| `marketing/` | 25 MB of upstream store art. Nothing builds or tests from it. |
| `README.md` | Kept as `UPSTREAM_README.md`. `README.md` is MONOLITH's own. |

## MONOLITH changes on top of upstream

Phase 0 makes **no source edits**. The tracked list below grows as later phases land, and it is
the list of expected conflict points for a sync.

| Phase | Files touched in upstream paths |
|---|---|
| 0 | none (handoff: `docs/monolith/HANDOFF.md`) |
| 1 | `android/app/build.gradle.kts` (applicationId `io.demonad.monolith`, versionName `1.0.0` / versionCode 1, `demo` flavor removed), `ui/MainActivity.kt` (DemoSeeder block removed), `update/UpdateCheck.kt` and `ui/SettingsScreen.kt` (URLs via `io.demonad.monolith.MonolithLinks`). Deleted: `data/DemoSeeder.kt`, `app/src/demo/`, `altstore-source.json`, `Tools/update-altstore-source.sh`. Added without touching upstream files: `app/src/full/res` (app name, launcher icon), `app/src/fullDebug/res` (debug label), `ci/`. |
| 2 | `ui/AddDeviceWizard.kt` (non-WHOOP type rows gated), `ui/DataSourcesScreen.kt` (Mi Band DB import card gated), `ble/SourceCoordinator.kt` (`reconcile` refuses non-WHOOP sources without pausing WHOOP), `test/.../SourceCoordinatorAdoptionTest.kt` (one appended test). Gate: `io.demonad.monolith.DeviceScope.NON_WHOOP_DEVICES = false`. Nothing deleted: `oura/`, `polar/`, `StandardHrSource`, FTMS and Huami stay for clean syncs. |
| 3a | `ui/PaletteTokens.kt` (`AccentColor.OBSIDIAN` added first and made the default and unknown-value fallback; `ThemePreset.OBSIDIAN` added first; `AppearancePrefs` default `DARK`), `ui/Theme.kt` (`Palette.accent*` branch for `OBSIDIAN`; `NoopTheme` picks tokens via `MonolithTheme.tokens`; `NoopType` numerals, overline and mono use `MonolithType.numeric`), `ui/MainActivity.kt` (`NoopPrefs.showDayCycleBackground` default `false`, so a fresh install matches the Obsidian preset), `ui/SettingsScreen.kt` (Obsidian in the accent pill list), `ui/OnboardingScreen.kt` (dark swatch via `MonolithTheme.darkTokens()`). Added without touching upstream files: `io/demonad/monolith/theme/` (`ObsidianTokens`, `MonolithType`), `res/font/jetbrains_mono_*.ttf` (JetBrains Mono NL, OFL 1.1), `ci/check-design-tokens.sh`. Not mirrored to the Swift `AccentColor`/`ThemePreset` twins: MONOLITH ships Android only, and these enums are device-local display prefs outside the `.noopbak` whitelist. |
| 3b | `ui/TodayScreen.kt` (HERO section: `InstrumentHero` when `TodayHeroPrefs.style == INSTRUMENTS`, fed the screen's resolved `displayMetric.recovery` and `effortForDay`), `ui/SettingsScreen.kt` ("Today hero" Rings / Instruments row), `ui/MainActivity.kt` (`TodayHeroPrefs.load`), `widget/{NoopGlance,NoopCompactGlance,HrGlance,StressGlance,CoachBriefGlance}Widget.kt` (dark surface / text literals → `ObsidianPalette` basalt / bone / ash; Coach Brief accent → crimson; data colours unchanged), `widget/WidgetTheme.kt` (appearance default `"dark"`, matching `AppearancePrefs`). Added: `io/demonad/monolith/instruments/` (`PhaseSpace`, `Instruments`, `InstrumentHero`), `res/values/monolith_strings.xml`. |
| 4 | `android/app/build.gradle.kts` (`resourceConfigurations += "en"`), `ui/SettingsScreen.kt` (language picker gated by `io.demonad.monolith.MonolithLocale.LANGUAGE_PICKER = false`). Added without touching upstream files: `app/src/full/res/values/monolith_vocab.xml` (274 English overrides, **generated** by `ci/monolith_vocab.py` from upstream `strings.xml`), `ci/check-vocabulary.sh`. After a sync that changes English strings, run `python3 ci/monolith_vocab.py --write`; CI fails until you do. Hardcoded Kotlin labels are not covered (see `docs/monolith/HANDOFF.md`). |
| 5 | `ui/MainActivity.kt` (start-up hook now `io.demonad.monolith.MonolithBoot.load`), `ui/TodayScreen.kt` (InstrumentHero call: `displayDay`, `chargeBaselines`, `restoration`, `onOpenContributors`, `loadWorkouts`), `ui/SettingsScreen.kt` (one `MonolithSettingsCard(dayCycleMode)` call after Daily cycle). Added: `io/demonad/monolith/{trace,protocol,load,shift,settings}/`, `MonolithBoot.kt`. No analytics, schema or stored-value changes: FormulaTrace calls upstream's `RecoveryScorerTrace` / `RestScorer.subScoreLine`; Protocol Log items are ordinary custom journal questions; Hypertrophy load is display-only; shift-work calls `CircadianEngine.planShift`. |
| 7 (UI) | `ui/AppRoot.kt` only: while `MonolithSkin.shellEnabled` (default on), the Scaffold gets `MonolithHeader` as `topBar` on the five MONOLITH routes, `MonolithBottomBar` replaces `GlassBottomBar` (slot layout, overlay bar suppressed), `startDestination` is `m_today`, five `m_*` composables are registered beside upstream's, and the Devices / Breathe sheets and launch splash are hosted. Off restores upstream's shell exactly. Every upstream route is still registered and reached from the header grid (More) and each tab's "full view" link. Added without touching upstream files: `io/demonad/monolith/ui/` (shell, components, five screens, sheets, `MonolithReadouts`), `theme/MonolithSkin.kt` (Hybrid Tactical / Strict Obsidian), Chakra Petch (`res/font/chakra_petch_*.ttf`, OFL 1.1), brand drawables (`res/drawable-nodpi/monolith_*`), `res/values/monolith_ui_strings.xml`; `app/src/full/res/drawable/ic_launcher_*` now draw the wing-M emblem. `ObsidianPalette` values moved to the prototype hardware palette (names unchanged). No analytics, schema or stored-value changes: the tabs read `DailyMetric`, `RestScorer.restFromDaily`, `StrainScorer.effectiveEffort` (same live-Effort funnel as Today), `nextSmartAlarmEpochSec`, `HrZones.timeInZone`, `HydrationStore`, the caffeine log and `CoachViewModel`. |
| 7 (review, #7/#8 + follow-up) | `ui/AppRoot.kt`: NavHost root from `shellStartRoute(monolith)`; the Coach-off redirect is `coachRedirect(...)` and covers both Coach conversation routes in either shell. `ui/AppViewModel.kt`: `reconcileStrapAlarm` resolves the slot once through the new top-level `resolveStrapAlarmSlot` (smart alarm + Buzz companion, earliest wins), publishes it as `strapAlarmSlot` and arms that same value; the daily re-arm loop collects that flow and also re-arms `STRAP_ALARM_REFIRE_GRACE_MS` (5 min) after each fire (`strapAlarmRearmDelayMs`), and `STRAP_ALARM_REARM_INTERVAL_MS` moved from the private companion to top level. Added tests: `ShellRoutingTest`, `StrapAlarmSlotResolverTest`. Added without touching upstream files: `io/demonad/monolith/ReadinessAsOf.kt` (engine evaluated on rows up to the day, for past-day reads). The MONOLITH Sleep tab now reads `strapAlarmSlot` instead of `nextSmartAlarmEpochSec`. |
| 4b (vocabulary, Kotlin literals) | Display-only hardcoded labels wrapped in `io.demonad.monolith.MonolithVocab.label(…)`, which applies `ci/monolith_vocab.py`'s protected phrases and rules (pinned to the generated overlay by `MonolithVocabTest`). One import plus the wrapped literals in: `ui/WorkoutsScreen.kt`, `ui/SleepScreen.kt`, `ui/IntelligenceScreen.kt`, `ui/SleepMetricCardsUi.kt`, `ui/SleepMetricDetailLogic.kt`, `ui/AppleHealthScreen.kt`, `ui/HealthScreen.kt`, `ui/NoopLimitationsScreen.kt`, `ui/TrendsScreen.kt`, `ui/CoupledScreen.kt`, `ui/LiveSessionScreen.kt`, `ui/InsightsScreen.kt` (four correlation-card titles; their lower-case subtitles say "readiness" directly), `ui/InsightsHubScreen.kt` (at draw time only), `ui/CompareScreen.kt` (titles and the category header; category keys unchanged), `ui/LabBookScreen.kt` (titles; keys unchanged), `ui/LiveWorkoutScreen.kt`, `ui/MindSection.kt`, `ui/OnboardingScreen.kt`, `ui/SettingsScreen.kt`, `ui/TodayScreen.kt` (wordmark), `ui/Components.kt` (gauge wordmark), `ui/TrendsReport.kt` (PDF wordmark), `widget/NoopGlanceWidget.kt`, `widget/NoopCompactGlanceWidget.kt`. Keys untouched: `InsightsScreen.outcomeName`, `InsightsOutcome.outcomeName` / `outcomeKeyFor`, `CompareCatalog.categories` / `CompareMetric.category`, `LabSignal.key`. |

## Sync procedure (manual, until Phase 7 adds `tools/sync-upstream.sh`)

1. Read upstream `CHANGELOG.md` between the pinned commit and the target.
2. In an upstream clone: `git diff 2a1de76 <new-sha> -- . ':!.github' ':!marketing' ':!README.md' > up.patch`
3. In this repo: `git apply --3way up.patch`, then resolve conflicts.
4. Update the pinned commit above. Run CI and redo the Phase 6 hardware checklist for any BLE change.
