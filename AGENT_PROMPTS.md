# MONOLITH // Phased AI Agent Execution Prompts

Use these three sequential prompts in **Claude Code CLI** or **Gemini Tasks** with access to both `Demonad112/edge` (base commit `b52d617`, read-only source) and `Demonad112/monolith` (target repository). Do not advance to the next prompt until the current phase compiles cleanly, passes all unit tests, and passes the zero-network manifest audit.

---

## Prompt 1: Clean-Room Scaffold + Pure Kotlin Protocol & Math (`Phase 1` & `Phase 2`)

```text
Read MONOLITH_SPEC.md in the root of this repository. You are building MONOLITH // Local Biometric Engine (`io.demonad.monolith`) as a clean-room multi-module Android project, selectively extracting only proven core logic from `../edge` (base commit `b52d617`) while leaving all bloat behind.

Execute Phase 1 and Phase 2 strictly according to the spec:
1. Initialize the 6-module Gradle project (`app`, `core-ble`, `core-dsp`, `core-engine`, `core-vault`, `ui-obsidian`) using the exact pinned versions in Section 1 (AGP 8.6.1, Gradle 8.7, JDK 17, Kotlin 2.0.21, KSP 2.0.21-1.0.28, Compose BOM 2024.12.01, Room 2.7.1, WorkManager 2.10.0, minSdk 26, compileSdk 35, targetSdk 35), manual DI (`MonolithAppContainer`), and the DAG dependency rules in Section 3.
2. Enforce pure Kotlin JVM (`kotlin("jvm")`) for `core-dsp` and `core-engine` with zero `android.*` imports.
3. Inspect `../edge/:core:protocol` (read-only) to extract ONLY verified framing and decoding logic into `core-dsp`: `Reassembler`, `Framing` (`CRC8` poly `0x07`, `CRC16-Modbus` poly `0xA001` init `0xFFFF`, `CRC32`), `Whoop4Parser`, `Whoop5Parser`, `HistoricalStreams`, and R-R interval filtering (`[300 ms, 2000 ms]` bounds + `>20%` rolling 5-interval median ectopic rejection).
4. Inspect `../edge/:core:analytics` (read-only) to extract and refactor deterministic math into `core-engine` using Section 2 nomenclature (`ReadinessScore` with trailing 60-day `ln(RMSSD)` Z-score + inverted RHR Z-score + Restoration + 7d CV stability, hypertrophy-weighted `SystemicLoad` augmenting Banister TRIMP with anaerobic set burst detection, `RestorationAudit` with circular circadian regularity & load-adjusted sleep debt, `DriftAuditReport`, `ProtocolEntry`, and `FormulaTrace` audit models).
5. Write pure-JVM JUnit5 unit tests in `core-dsp` and `core-engine` covering captured 4.0 and 5.0/MG hex payloads, ectopic beat rejection, 60-day rolling baselines, acute overreaching, illness drift, and shift-work circadian inversion.
6. Configure `.github/workflows/build.yml` to run `./gradlew testDebugUnitTest assembleDebug` AND a manifest audit step that fails CI if `android.permission.INTERNET` exists in any manifest.

Verify CI/Gradle compilation and all unit tests pass with zero errors before concluding.
```

---

## Prompt 2: Surgical BLE Ingestion & Encrypted Vault (`Phase 3` & `Phase 4`)

```text
Read MONOLITH_SPEC.md. Phase 1 and Phase 2 are complete. Now execute Phase 3 (`core-ble`) and Phase 4 (`core-vault`):

1. Inspect `../edge/:core:ble` (read-only) to extract ONLY verified hardware transport logic into `core-ble`:
   - Service UUIDs (`61080001-8d6d-82b8-614a-1c8cb0f8dcc6` for 4.0; `fd4b0001-cce1-4033-93ce-002d5875f58a` for 5.0/MG; `"WHOOP"` name fallback).
   - `WhoopGattClient` (`TRANSPORT_LE`, `requestMtu(247)`, sequential CCCD subscription queue, WHOOP 5.0/MG `CLIENT_HELLO` `aa0108000001e67123019101363e5c8d`, and `SEND_HISTORICAL_DATA` ring-buffer offload).
   - `WhoopSyncService` (`connectedDevice` ForegroundService with `IMPORTANCE_MIN`, capped exponential reconnect backoff `2s -> 4s -> 8s -> 16s -> 30s -> 60s`), `BootCompletedReceiver`, `BluetoothStateReceiver`, `SyncWatchdogWorker` (15-min WorkManager), and `BleRuntimeBridge` (`StateFlow<Int?>` live HR).
   - Drop all widget/KWGT broadcast calls, hardcoded debug MACs, and `edge_ble_prefs` naming.
2. Implement `core-vault` with WAL-mode Room database (`monolith_vault.db`, Room 2.7.1) and indexed entities (`DeviceEntity`, `HrSampleEntity`, `RrIntervalEntity`, `Spo2SampleEntity`, `SkinTempSampleEntity`, `RespSampleEntity`, `GravitySampleEntity`, `BatterySampleEntity`, `RestorationSessionEntity`, `TrainingSessionEntity`, `DailyRollupEntity`, `ProtocolLogEntity`), plus the 60-second `VaultRepository.recomputeToday()` loop.
3. Port the streaming WHOOP `.zip` archive importer (`physiological_cycles.csv`, `sleeps.csv`, `workouts.csv`) from `../edge/:core:data`, implement `VaultExporter` (JSON, CSV, and hot SQLite `VACUUM INTO` snapshots), and build `EdgeLegacyImporter` to migrate validated records from an `edge_telemetry.db` snapshot while dropping `hc_sync_ledger` and corrupt rows. Do NOT port `DemoDataSeeder` or `:core:integrations`.

Verify all `core-ble` and `core-vault` tests pass via `./gradlew testDebugUnitTest`.
```

---

## Prompt 3: OLED Brutalist Console & Foreground Wiring (`Phase 5`)

```text
Read MONOLITH_SPEC.md. Execute Phase 5 to implement `ui-obsidian` and wire `app`:

1. Build `ObsidianTheme` in `ui-obsidian` using the OLED brutalist palette (`#050505` Void canvas, `#111111` Basalt cards, `1dp` `#222222` borders, `#DC2626` Arterial Crimson traces, `#F5F5F0` Bone White tabular figures (`tnum` / `JetBrains Mono`), `#71717A` Slate labels).
2. Build the single-screen primary telemetry console (zero onboarding carousels, zero 5-tab bloat, zero Glance/KWGT/HealthConnect code):
   - Top status bar: BLE link state, strap battery %/mV, ring-buffer sync progress, and live HR readout (`BleRuntimeBridge`).
   - Hero split block: Readiness (0–100) and Systemic Load (0.0–21.0) gauges; tapping any calculated metric opens the `FormulaTrace` audit drawer.
   - Nocturnal Restoration card: RHR nadir, `ln(RMSSD)` rebound vs. 60-day baseline, SWS/REM restorative fraction, load-adjusted sleep debt, and circular circadian regularity.
   - Drift Audit strip: Skin temp delta (°C), respiratory rate delta, and `NORMAL` / `ELEVATED` / `ALERT` status flags.
   - Protocol Log drawer: Fast binary daily toggles for non-zero execution, macro adherence, stimulant cutoff, and shift variance.
   - Vault & Hardware sheet: Strap pairing/MAC controls, user age / custom `HRmax` / baseline sleep requirement inputs, and JSON/CSV/SQLite Vault export + WHOOP `.zip` / `Edge` DB import actions.
3. Wire `app` via `MonolithAppContainer` (manual DI) to launch the `connectedDevice` Foreground BLE Service and 15-minute `SyncWatchdogWorker`.
4. Audit the merged manifest to verify `android.permission.INTERNET` is completely absent.

Verify `./gradlew testDebugUnitTest assembleDebug` passes and produces `monolith-debug.apk`.
```
