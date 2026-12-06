# MONOLITH // Phased AI Agent Execution Prompts

Use these three sequential prompts in **Claude Code CLI** or **Gemini Tasks** with GitHub MCP Server access to both `Demonad112/edge` (branch `main`, verified commit `b52d617`, `spec/SPEC-edge-v1.md` — read-only source) and `Demonad112/monolith` (target repository). Do not advance to the next prompt until the current phase compiles cleanly, passes all unit tests, and passes the zero-network manifest audit in Android CI.

---

## Prompt 1: Clean-Room Scaffold + Pure Kotlin Protocol & Math (`Phase 1` & `Phase 2`)

```text
Read MONOLITH_SPEC.md in Demonad112/monolith. You are an expert Android systems and BLE protocol engineer building MONOLITH // Local Biometric Engine (`io.demonad.monolith`) as a clean-room multi-module Android project, selectively extracting proven core logic from Demonad112/edge (branch: main, verified commit: b52d617, spec: spec/SPEC-edge-v1.md) while leaving all bloat behind.

Hard Boundaries:
1. NEVER add `android.permission.INTERNET` to any `AndroidManifest.xml` (CI enforces zero network permission).
2. Keep `core-dsp` and `core-engine` 100% pure JVM (`kotlin("jvm")`) with zero `android.*` imports and keep their JUnit tests passing.
3. Pinned Toolchain: AGP 8.6.1, Gradle 8.7, JDK 17, Kotlin 2.0.21, KSP 2.0.21-1.0.28, Compose BOM 2024.12.01, Room 2.7.1 (WAL mode — keep >=2.7.1 to avoid the KSP2/Kotlin 2.0 suspend-Unit bug), WorkManager 2.10.0, minSdk 26, compileSdk/targetSdk 35, manual DI (`MonolithAppContainer`).
4. Use GitHub MCP Server (`push_files` / `create_or_update_file`) to commit changes to `Demonad112/monolith` and verify Android CI passes after every push.

Execute Phase 1 and Phase 2:
1. Inspect `Demonad112/edge` (`spec/SPEC-edge-v1.md`, `:core:protocol`, and `:core:analytics`) via GitHub MCP Server (read-only).
2. Scaffold the 6-module Gradle project (`app`, `core-ble`, `core-dsp`, `core-engine`, `core-vault`, `ui-obsidian`) enforcing the DAG dependency rules in Section 3 of `MONOLITH_SPEC.md`.
3. Extract ONLY verified framing and decoding logic from `Demonad112/edge/:core:protocol` (adapted from `muftiarfan/noop`) into `core-dsp`: `Reassembler`, `Framing` (`CRC8` poly `0x07`, `CRC16-Modbus` poly `0xA001` init `0xFFFF`, `CRC32`, `SEND_HISTORICAL_DATA` command builder), `Whoop4Parser`, `Whoop5Parser`, `HistoricalStreams` (`decodeHistorical` / `extractHistoricalStreams`), `Streams`, and R-R interval filtering (`[300 ms, 2000 ms]` bounds + `>20%` rolling 5-interval median ectopic rejection).
4. Extract and refactor deterministic math from `Demonad112/edge/:core:analytics` (`HrvAnalyzer`, `ReadinessEngine`, `SleepAnalytics`, `WorkoutAnalytics`, `FormulaTrace`) into `core-engine` using Section 2 nomenclature (`ReadinessScore` with trailing 60-day `ln(RMSSD)` Z-score + inverted RHR Z-score + Restoration + 7d CV stability, hypertrophy-weighted `SystemicLoad` augmenting Banister TRIMP with anaerobic set burst detection, `RestorationAudit` with gravity+HR sleep staging, circular circadian regularity & load-adjusted sleep debt, `DriftAuditReport`, `ProtocolEntry`, and `FormulaTrace` audit models).
5. Write pure-JVM JUnit5 unit tests in `core-dsp` and `core-engine` covering captured 4.0 and 5.0/MG live/historical hex payloads, ectopic beat rejection, 60-day rolling baselines, acute overreaching, illness drift, and shift-work circadian inversion.
6. Configure `.github/workflows/build.yml` to run `./gradlew testDebugUnitTest assembleDebug`, audit all manifests to fail CI if `android.permission.INTERNET` exists, and support signed release APKs.

Push via GitHub MCP Server and verify Android CI passes cleanly before concluding.
```

---

## Prompt 2: Surgical BLE Ingestion, Ring-Buffer Offload & Encrypted Vault (`Phase 3` & `Phase 4`)

```text
Read MONOLITH_SPEC.md in Demonad112/monolith. Phase 1 and Phase 2 are complete. Now execute Phase 3 (`core-ble`) and Phase 4 (`core-vault`):

1. Inspect `Demonad112/edge/:core:ble` and `:core:data` via GitHub MCP Server (read-only) to extract ONLY verified hardware transport and persistence logic:
   - Service UUIDs (`61080001-8d6d-82b8-614a-1c8cb0f8dcc6` for WHOOP 4.0; `fd4b0001-cce1-4033-93ce-002d5875f58a` for WHOOP 5.0/MG; `"WHOOP"` device name fallback).
   - `WhoopGattClient` (`TRANSPORT_LE`, `requestMtu(247)`, sequential CCCD subscription queue, WHOOP 5.0/MG `CLIENT_HELLO` `aa0108000001e67123019101363e5c8d`), and wire `Framing.buildCommand(SEND_HISTORICAL_DATA)` on reconnect to offload multi-hour offline strap ring buffers (HR, R-R, SpO2, skin temp, respiration, gravity).
   - Doze-proof `connectedDevice` `WhoopSyncService` (`IMPORTANCE_MIN`, capped exponential reconnect backoff `2s -> 4s -> 8s -> 16s -> 30s -> 60s`), `BootCompletedReceiver`, `BluetoothStateReceiver`, `SyncWatchdogWorker` (15-min WorkManager), and `BleRuntimeBridge` (`StateFlow<Int?>` live HR).
   - Drop all `EdgeWidgetRefresher.refreshAll()` and `KwgtTaskerBroadcaster.broadcast()` calls, hardcoded debug MACs, and `edge_ble_prefs` naming.
2. Implement `core-vault` with WAL-mode Room database (`monolith_vault.db`, Room 2.7.1) and indexed entities (`DeviceEntity`, `HrSampleEntity`, `RrIntervalEntity`, `Spo2SampleEntity`, `SkinTempSampleEntity`, `RespSampleEntity`, `GravitySampleEntity`, `BatterySampleEntity`, `RestorationSessionEntity`, `TrainingSessionEntity`, `DailyRollupEntity`, `ProtocolLogEntity`).
3. Wire the 60-second `VaultRepository.recomputeToday()` loop to ingest all backfilled `skin_temp_sample`, `resp_sample`, `spo2_sample`, and `gravity_sample` tables into daily baseline rollups and automatic nightly gravity + HR sleep staging.
4. Port `WhoopCsvImporter` (streaming official WHOOP `.zip` archive parser for `physiological_cycles.csv`, `sleeps.csv`, `workouts.csv`), implement deterministic `VaultExporter` (JSON, CSV, and hot SQLite `VACUUM INTO` snapshots), and build `EdgeLegacyImporter` to migrate validated records from an `edge_telemetry.db` snapshot while dropping `hc_sync_ledger` and corrupt rows. Do NOT port `DemoDataSeeder`, `PdfDocument` reports, or `:core:integrations`.

Push via GitHub MCP Server and verify all unit tests and Android CI checks pass.
```

---

## Prompt 3: OLED Brutalist Console & Foreground Wiring (`Phase 5`)

```text
Read MONOLITH_SPEC.md in Demonad112/monolith. Execute Phase 5 to implement `ui-obsidian` and wire `app`:

1. Build `ObsidianTheme` in `ui-obsidian` using the OLED brutalist palette (`#050505` Void canvas, `#111111` Basalt cards, `1dp` `#222222` borders, `#DC2626` Arterial Crimson traces, `#F5F5F0` Bone White tabular figures (`tnum` / `JetBrains Mono`), `#71717A` Slate labels) plus an adaptive monochrome OLED launcher icon.
2. Build the single-screen primary telemetry console (zero onboarding carousels, zero 5-tab bloat, zero Glance/KWGT/HealthConnect code):
   - Top status bar: BLE link state, strap battery %/mV, ring-buffer sync progress, and live HR readout (`BleRuntimeBridge`).
   - Hero split block: Readiness (0–100) and Systemic Load (0.0–21.0) gauges; tapping any calculated metric opens the `FormulaTrace` audit drawer.
   - Nocturnal Restoration card: RHR nadir, `ln(RMSSD)` rebound vs. 60-day baseline, gravity + HR sleep staging blocks (SWS/REM restorative fraction), load-adjusted sleep debt, and circular circadian regularity.
   - Drift Audit strip: Skin temp delta (°C), respiratory rate delta, SpO2 baseline, and `NORMAL` / `ELEVATED` / `ALERT` status flags.
   - Signal Inspector drawer: Multi-track pinch-to-zoom Compose Canvas overlays (HR, R-R, skin temp, SpO2, respiration) and 30d/60d/90d historical trend drill-downs.
   - Protocol Log drawer: Fast binary daily toggles for non-zero execution, macro adherence, stimulant cutoff, and shift variance.
   - Vault & Hardware sheet: Strap pairing/MAC controls, user profile settings (age, custom `HRmax` override, baseline sleep requirement), and JSON/CSV/SQLite Vault export + WHOOP `.zip` / `Edge` DB import actions.
3. Wire `app` via `MonolithAppContainer` (manual DI) to launch the `connectedDevice` Foreground BLE Service and 15-minute `SyncWatchdogWorker`.
4. Audit all manifests to verify `android.permission.INTERNET` is completely absent.

Push via GitHub MCP Server and verify Android CI builds `monolith-debug.apk` and passes all checks.
```
