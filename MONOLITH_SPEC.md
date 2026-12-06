# MONOLITH // Local Biometric Engine — Architecture & Selective Migration Specification

**Application ID:** `io.demonad.monolith`  
**Display Title:** `MONOLITH // Local Biometric Engine`  
**Subtitle:** `Autonomic & Hypertrophy Load Telemetry`  
**Source Repository:** `Demonad112/edge` (Base Commit `b52d617` — read-only surgical extraction source)  
**Target Repository:** `Demonad112/monolith` (Clean-room multi-module Kotlin/Compose build)

---

## 1. Architectural Mandate & Design Constraints

MONOLITH is a 100% offline, local-first Android biometric and central nervous system (CNS) telemetry engine engineered for WHOOP 4.0 and WHOOP 5.0 / MG strap hardware. It pairs directly over Bluetooth Low Energy (BLE), executes deterministic physiological and hypertrophy-weighted load algorithms on-device with full `FormulaTrace` transparency, and persists all telemetry inside a local SQLite database (`The Vault`) with zero cloud dependencies or recurring SaaS bloat.

* **Zero-Network Guarantee:** `android.permission.INTERNET` is strictly excluded from all source sets and manifests. Automated GitHub Actions CI manifest inspection enforces zero telemetry leakage.
* **Pure Kotlin Domain Core:** `core-dsp` and `core-engine` compile as pure Kotlin JVM modules (`kotlin("jvm")`) with zero `android.*` imports so packet framing, signal filtering, and baseline math run deterministically under JUnit5 without emulator overhead.
* **Pinned Toolchain Parity (Proven on `b52d617`):**
  * AGP `8.6.1`, Gradle `8.7`, JDK `17`, Kotlin `2.0.21`, KSP `2.0.21-1.0.28`
  * `minSdk = 26`, `compileSdk = 35`, `targetSdk = 35`
  * Jetpack Compose BOM `2024.12.01`, Navigation Compose `2.8.5`, Room `2.7.1` (WAL mode — resolves KSP2 `suspend Unit` compilation bug), WorkManager `2.10.0`, Kotlinx Coroutines `1.9.0`, Kotlinx Serialization JSON `1.7.3`
  * Manual Dependency Injection via `MonolithAppContainer` (zero Hilt/Dagger reflection overhead)
* **OLED Brutalist UI (`ui-obsidian`):** Pitch-black `#050505` void canvas, `#111111` basalt cards with `1dp` `#222222` borders, `#DC2626` arterial crimson telemetry traces, `#F5F5F0` bone-white tabular numerals (`tnum` / `JetBrains Mono`), and `#71717A` slate metadata.

---

## 2. Deterministic Lexicon (Anti-WHOOP Nomenclature)

All Kotlin classes, Room entities/columns, UI strings, and documentation in `io.demonad.monolith` must strictly adhere to this vocabulary. Do not import legacy consumer-wearable terminology into the new codebase.

| Prohibited Legacy Term | MONOLITH Standard Term | Code / Schema Identifier | Physiological & Engineering Definition |
| :--- | :--- | :--- | :--- |
| Recovery (%) | **Readiness** | `ReadinessScore` (`0..100`) | Acute autonomic rebound derived from trailing 60-day log-normal RMSSD ($\ln(\text{RMSSD})$), inverted RHR Z-score, Restoration ratio, and 7-day HRV CV stability, paired with a `FormulaTrace` breakdown. |
| Day Strain (0–21) | **Systemic Load** | `SystemicLoad` (`0.0..21.0`) | Composite cardiovascular + neuromuscular stress index combining Banister TRIMP heart-rate reserve impulse with anaerobic hypertrophy set burst detection on an asymptotic 21-point scale. |
| Sleep Performance | **Restoration** | `RestorationAudit` | Overnight parasympathetic floor efficiency, measuring duration spent below nocturnal RHR nadir, restorative SWS+REM fraction, 7-day load-adjusted sleep debt, and circular circadian regularity. |
| Health Monitor | **Drift Audit** | `DriftAuditReport` | Multi-variable anomaly check flagging skin temperature elevation ($>+0.5^\circ\text{C}$), respiratory rate spikes ($>+1.5\text{ bpm}$), RHR elevation ($Z_{\text{RHR}} > +1.5$), or HRV suppression ($Z_{\text{HRV}} < -1.5$). |
| Behavioral Journal | **Protocol Log** | `ProtocolEntry` | Lean binary daily audit tracking non-zero execution, macro adherence, stimulant timing, and rotating shift variance (explicitly avoiding heavy journal/mood/LLM bloat). |
| Cloud Sync / Backup | **The Vault** | `VaultRepository` | Local SQLite database (WAL mode) with deterministic JSON/CSV export, hot `VACUUM INTO` snapshots, and one-time historical import. |

---

## 3. Target Multi-Module Topology (`io.demonad.monolith`)

Enforce a strict directed acyclic graph (DAG) in Gradle. Lower-level modules must not depend on upper-level modules.

```text
monolith/
├── app/                  # [Android Application] MonolithAppContainer (Manual DI), Foreground BLE Service, WorkManager Watchdog/Drift Audits
├── core-ble/             # [Android Library] GATT client (MTU 247, CCCD queues), UUID registry, CLIENT_HELLO handshake, ring-buffer offload, reconnect watchdog
├── core-dsp/             # [Pure Kotlin JVM] Reassembler, CRC8/CRC16-Modbus/CRC32 framing, Whoop4/Whoop5 parsers, R-R ectopic filter, RMSSD
├── core-engine/          # [Pure Kotlin JVM] Rolling 60-day baselines, ReadinessScore, hypertrophy SystemicLoad, RestorationAudit, DriftAuditReport, FormulaTrace
├── core-vault/           # [Android Library] Room DB (WAL mode) entities/DAOs, VaultExporter (JSON/CSV/SQLite), EdgeLegacyImporter & WHOOP .zip streaming parser
└── ui-obsidian/          # [Android Library] Jetpack Compose OLED brutalist theme, custom Canvas PPG/HRV/Load charts, FormulaTrace drawer, single-screen console
```

### Dependency Rules
* `app` -> depends on `core-ble`, `core-dsp`, `core-engine`, `core-vault`, `ui-obsidian`
* `ui-obsidian` -> depends on `core-engine` (domain models & `FormulaTrace` only; zero direct BLE or Room access)
* `core-vault` -> depends on `core-engine`
* `core-ble` -> depends on `core-dsp` (emits validated raw frames & `BleRuntimeBridge` live HR state)
* `core-engine` -> depends on `core-dsp`
* `core-dsp` -> standard library + `kotlinx-coroutines-core` only

---

## 4. Surgical Extraction & Triage Matrix (`Demonad112/edge` @ `b52d617` -> `MONOLITH`)

When inspecting `Demonad112/edge` (commit `b52d617`), extract ONLY the proven hardware protocol constants, CRC/packet framing, mathematical engines, and validated historical data. Leave all experimental scaffolding, dual-flavor demo bloat, and unrequested integrations behind.

| Subsystem / Source in `Edge` | PORT & REFACTOR (Keep — Proven Core) | LEAVE BEHIND (Drop as Bloat) |
| :--- | :--- | :--- |
| **BLE Discovery & Handshake** (`WhoopBleScanner`, `WhoopGattClient`, `WhoopSyncService`) | • Primary Service UUIDs:<br>  - WHOOP 4.0: `61080001-8d6d-82b8-614a-1c8cb0f8dcc6`<br>  - WHOOP 5.0 / MG: `fd4b0001-cce1-4033-93ce-002d5875f58a`<br>  - Fallback name prefix `"WHOOP"`<br>• `connectedDevice` Foreground Service (`IMPORTANCE_MIN`), `TRANSPORT_LE`, `requestMtu(247)`, sequential CCCD subscription queue.<br>• WHOOP 5.0 / MG init frame `CLIENT_HELLO`: `aa0108000001e67123019101363e5c8d`<br>• Capped exponential reconnect backoff (`2s -> 4s -> 8s -> 16s -> 30s -> 60s`), `BootCompletedReceiver`, `BluetoothStateReceiver`, and 15-min `SyncWatchdogWorker`.<br>• `HistoricalStreams.kt` & `SEND_HISTORICAL_DATA` ring-buffer offload logic. | • Legacy `com.edge.whoop` package & `edge_ble_prefs` naming.<br>• Dead GATT scanning experiments or hardcoded debug MAC addresses.<br>• Direct widget/KWGT broadcast hooks inside `WhoopSyncService`. |
| **Packet Framing & Decoders** (`:core:protocol`: `Reassembler`, `Framing`, `Whoop4Parser`, `Whoop5Parser`, `Streams`) | • Byte stream `Reassembler.feed(bytes)` chunk reassembly.<br>• Transport CRC validation: WHOOP 4.0 (`CRC8` poly `0x07`), WHOOP 5.0/MG (`CRC16-Modbus` poly `0xA001`, init `0xFFFF`), and inner payload `CRC32`.<br>• Bit-shift decompression & decoders for HR, R-R intervals (ms), SpO2, Skin Temp ($^\circ\text{C}$), Respiration, Tri-axial Accelerometer/Gravity, and Battery SOC/mV.<br>• `BleRuntimeBridge` (`StateFlow<Int?>`) fast-path live HR dispatch. | • Uncalibrated/experimental FFT stubs and verbose raw hex dump loggers in production paths. |
| **Analytics & Math** (`:core:analytics`: `HrvAnalyzer`, `ReadinessEngine`, `SleepAnalytics`, `WorkoutAnalytics`, `FormulaTrace`) | • `FormulaTrace` audit model exposing intermediate variables and equation steps.<br>• R-R physiological bounds $[300\text{ ms}, 2000\text{ ms}]$ + $>20\%$ rolling 5-interval median ectopic rejection.<br>• Log-normal $\ln(\text{RMSSD})$ Z-score against trailing 60-day baseline ($\max(\sigma_{60}, 0.05)$) and 7-day CV ($\text{CV}_{7\text{d}}$).<br>• Tanaka $\text{HR}_{\max} = 208 - (0.7 \times \text{age})$, Karvonen HRR, Banister TRIMP, ACWR (`EWMA_7d / EWMA_28d`), circular circadian regularity, load-adjusted sleep debt, and multi-variable anomaly flags (`NORMAL`, `ELEVATED`, `ALERT`). | • Legacy "Recovery / Strain / Illness" naming (refactor to `Readiness`, `SystemicLoad`, `DriftAudit`).<br>• Endurance-only strain bias (augment TRIMP with anaerobic hypertrophy set burst multiplier). |
| **Database & Portability** (`:core:data`: `EdgeDatabase`, `ZipImporter`, `DataExporter`) | • WAL-mode SQLite schema design for core telemetry (`device`, `hr_sample`, `rr_interval`, `spo2_sample`, `skin_temp_sample`, `resp_sample`, `gravity_sample`, `battery_sample`, `sleep_session`, `workout`, `daily_rollup`, `protocol_log`).<br>• Streaming WHOOP `.zip` archive parser (`physiological_cycles.csv`, `sleeps.csv`, `workouts.csv`).<br>• Deterministic JSON, CSV, and SQLite `VACUUM INTO` Vault export/import + one-time `EdgeLegacyImporter`. | • `DemoDataSeeder` & `demo` product flavor (`com.edge.whoop.demo`) — build single clean production target.<br>• `hc_sync_ledger` table and PDF clinical report generator (`PdfDocument`). |
| **UI & Integrations** (`:app`, `:core:integrations`) | • Tabular monospace (`tnum`) numeric discipline and custom Compose Canvas chart rendering primitives. | • **Drop `:core:integrations` entirely:** Jetpack Glance AppWidgets, KWGT/Tasker broadcast intents, and Health Connect sync.<br>• Legacy 5-tab Material3 UI (`CockpitScreen`, `SleepScreen`, `RawInspectorScreen`, `WorkoutsScreen`, `SettingsScreen`) — replace with single-screen `ui-obsidian` brutalist console + `FormulaTrace` & `Protocol Log` drawers. |
| **Build & CI** (`libs.versions.toml`, GitHub Actions) | • Pinned Gradle/Kotlin/Compose/Room/WorkManager version catalog and zero-network manifest audit workflow. | • Dual-flavor APK build matrix (`full`/`demo`) and unused Glance/HealthConnect dependencies. |

---

## 5. Phased Agent Execution Plan

Execute these tasks sequentially in `Demonad112/monolith`. Do not proceed to the next phase until Gradle compilation, manifest network audits, and unit tests pass for the active phase.

### Phase 1: Clean-Room Repository & Module Scaffold
* **Action:** Initialize the root Gradle project (`io.demonad.monolith`, `minSdk = 26`, `compileSdk = 35`, `targetSdk = 35`, AGP `8.6.1`, Gradle `8.7`, Kotlin `2.0.21`, KSP `2.0.21-1.0.28`, Compose BOM `2024.12.01`, Room `2.7.1`, WorkManager `2.10.0`) with the exact 6-module DAG defined in Section 3 and manual DI (`MonolithAppContainer`).
* **Action:** Configure `.github/workflows/build.yml` to run `./gradlew testDebugUnitTest assembleDebug` AND an automated manifest check failing the build if `android.permission.INTERNET` appears anywhere.
* **Acceptance Criteria:** `./gradlew tasks` resolves all 6 modules with zero circular dependencies and CI workflow passes on an empty shell.

### Phase 2: `core-dsp` & `core-engine` (Pure Kotlin Protocol, Math & `FormulaTrace`)
* **Action:** Port `Reassembler`, `Framing` (`CRC8` `0x07`, `CRC16-Modbus` `0xA001`/`0xFFFF`, `CRC32`), `Whoop4Parser`, `Whoop5Parser`, `HistoricalStreams`, and R-R filtering ($[300\text{ ms}, 2000\text{ ms}]$, $>20\%$ 5-interval median rejection) from `../edge` (`:core:protocol` + `HrvAnalyzer`) into `core-dsp`.
* **Action:** Port and upgrade deterministic math from `../edge` (`:core:analytics`) into `core-engine` using Section 2 nomenclature (`ReadinessScore`, hypertrophy-weighted `SystemicLoad`, `RestorationAudit` with gravity+HR sleep staging, `DriftAuditReport`, `ProtocolEntry`, and `FormulaTrace` audit models).
* **Acceptance Criteria:** 100% pure-JVM JUnit5 unit tests pass against captured 4.0 and 5.0/MG hex byte payloads, trailing 60-day baseline fixtures, acute overreaching, illness drift, and shift-work circadian inversion.

### Phase 3: `core-ble` (Surgical Hardware Ingestion & Ring-Buffer Offload)
* **Action:** Extract `WhoopBleScanner` (UUIDs `61080001-...` and `fd4b0001-...`), `WhoopGattClient` (`MTU 247`, sequential CCCD queue, `CLIENT_HELLO` `aa0108000001e67123019101363e5c8d`), `WhoopSyncService` (`connectedDevice` FGS, `2s..60s` exponential backoff), `BleRuntimeBridge`, `SyncWatchdogWorker` (15-min WorkManager), and `SEND_HISTORICAL_DATA` ring-buffer offload from `../edge` into `core-ble`.
* **Action:** Strip all widget/KWGT callbacks and legacy `edge_ble_prefs` names; emit clean `core-dsp` flows.
* **Acceptance Criteria:** Zero `Edge` identifiers remain in `core-ble`; packet framing and reconnect state-machine tests pass.

### Phase 4: `core-vault` (WAL Room Persistence & Surgical Data Migration)
* **Action:** Implement WAL-mode Room database (`monolith_vault.db`) in `core-vault` with indexed entities (`DeviceEntity`, `HrSampleEntity`, `RrIntervalEntity`, `Spo2SampleEntity`, `SkinTempSampleEntity`, `RespSampleEntity`, `GravitySampleEntity`, `BatterySampleEntity`, `RestorationSessionEntity`, `TrainingSessionEntity`, `DailyRollupEntity`, `ProtocolLogEntity`) and a 60-second background recompute loop (`VaultRepository.recomputeToday()`).
* **Action:** Port the streaming WHOOP `.zip` archive importer (`physiological_cycles.csv`, `sleeps.csv`, `workouts.csv`), implement deterministic JSON/CSV/`VACUUM INTO` `VaultExporter`, and build `EdgeLegacyImporter` to cleanly migrate validated rows from an exported `edge_telemetry.db` snapshot while dropping legacy `hc_sync_ledger` and corrupt records.
* **Acceptance Criteria:** Round-trip Room integration tests verify WAL persistence, streaming `.zip` import, `Edge` DB migration, and deterministic Vault export/restore.

### Phase 5: `ui-obsidian` & `app` Wiring (OLED Brutalist Console)
* **Action:** Implement `ObsidianTheme` in `ui-obsidian` (`#050505` Void canvas, `#111111` Basalt cards, `1dp` `#222222` borders, `#DC2626` Arterial Crimson traces, `#F5F5F0` Bone White `tnum` numerals with `JetBrains Mono`, `#71717A` Slate labels).
* **Action:** Build the single-screen primary telemetry console (zero onboarding carousels, zero social feeds, zero multi-tab bloat):
  1. **Top Status Bar:** BLE link state, strap battery %/mV, ring-buffer sync progress, live HR readout (`BleRuntimeBridge`).
  2. **Hero Split Block:** **Readiness (0–100)** + **Systemic Load (0.0–21.0)** gauges (tapping any metric opens the `FormulaTrace` audit drawer).
  3. **Nocturnal Restoration Card:** RHR nadir, $\ln(\text{RMSSD})$ rebound vs. 60-day baseline, SWS/REM restorative ratio, sleep debt, and circular circadian regularity.
  4. **Drift Audit Strip:** Skin temp delta ($^\circ\text{C}$), respiratory rate delta, and `NORMAL` / `ELEVATED` / `ALERT` flags.
  5. **Protocol Log Drawer:** Fast binary daily toggles for non-zero execution, macro adherence, stimulant cutoff, and shift variance.
  6. **Vault & Hardware Sheet:** Strap pairing/MAC manager, user age / custom $\text{HR}_{\max}$ / baseline sleep target inputs, and JSON/CSV/SQLite Vault export & `.zip`/`Edge` import triggers.
* **Acceptance Criteria:** `./gradlew assembleDebug` produces `monolith-debug.apk` with zero `INTERNET` permissions in the merged manifest.
