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

## Sync procedure (manual, until Phase 7 adds `tools/sync-upstream.sh`)

1. Read upstream `CHANGELOG.md` between the pinned commit and the target.
2. In an upstream clone: `git diff 2a1de76 <new-sha> -- . ':!.github' ':!marketing' ':!README.md' > up.patch`
3. In this repo: `git apply --3way up.patch`, then resolve conflicts.
4. Update the pinned commit above. Run CI and redo the Phase 6 hardware checklist for any BLE change.
