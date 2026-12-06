# MONOLITH // Local Biometric Engine — Architecture & Selective Migration Specification

**Application ID:** `io.demonad.monolith`  
**Display Title:** `MONOLITH // Local Biometric Engine`  
**Subtitle:** `Autonomic & Hypertrophy Load Telemetry`  
**Source Repository:** `Demonad112/edge` (Branch: `main`, Verified Green Commit: `b52d617`, CI Run `#47637876943`, Reference Spec: `spec/SPEC-edge-v1.md`)  
**Target Repository:** `Demonad112/monolith` (Clean-room multi-module Kotlin/Compose build)

---

## 1. Architectural Mandate & Hard Boundaries

MONOLITH is a 100% offline, native Android (Kotlin + Jetpack Compose) biometric and central nervous system (CNS) telemetry engine engineered for WHOOP 4.0 and WHOOP 5.0 / MG straps. It pairs directly over Bluetooth Low Energy (BLE), executes deterministic physiological and hypertrophy-weighted load algorithms on-device with full `FormulaTrace` transparency, and persists all telemetry inside a local WAL-mode SQLite database (`The Vault`) with zero cloud dependencies or SaaS bloat.

### Non-Negotiable Hard Boundaries
1. **Zero-Network Guarantee:** NEVER add `android.permission.INTERNET` to any `AndroidManifest.xml`. GitHub Actions CI enforces an automated manifest audit that fails the build if any network permission appears.
2. **Pure-JVM Domain Core:** `core-dsp` and `core-engine` must remain 100% pure Kotlin JVM modules (`kotlin("jvm")`) with zero `android.*` imports and full JUnit5 unit test coverage.
3. **Pinned Toolchain Parity (Verified Green on `b52d617`):**
   * AGP `8.6.1`, Gradle `8.7`, JDK `17`, Kotlin `2.0.21`, KSP `2.0.21-1.0.28`
   * `minSdk = 26`, `compileSdk = 35`, `targetSdk = 35`
   * Jetpack Compose BOM `2024.12.01`, Navigation Compose `2.8.5`, WorkManager `2.10.0`, Kotlinx Coroutines `1.9.0`, Kotlinx Serialization JSON `1.7.3`
   * Room `2.7.1` (WAL mode — keep `>= 2.7.1` to prevent the KSP2 / Kotlin 2.0 `suspend-Unit` compilation bug)
   * Manual Dependency Injection via `MonolithAppContainer` (zero Hilt/Dagger reflection overhead)
4. **Strict Scope Boundaries (Out of Scope Unless Explicitly Requested):**
   * Heavy clinical/wellness logging (body weight, blood labs, medications, food/macro databases, mood scales, free-text journals) — replaced strictly by MONOLITH's lightweight binary `Protocol Log` toggles.
   * Conversational AI coaches or LLM text summaries.
   * Strap haptic/motor writers (silent wake alarms, vibration HR boundary alerts, breathwork pacing motors).
   * Cloud sync, user accounts, or multi-platform targets (iOS, Web, Desktop).
5. **OLED Brutalist UI (`ui-obsidian`):** Pitch-black `#050505` void canvas, `#111111` basalt cards with `1dp` `#222222` borders, `#DC2626` arterial crimson telemetry traces, `#F5F5F0` bone-white tabular numerals (`tnum` / `JetBrains Mono`), `#71717A` slate metadata, and an adaptive OLED monochrome launcher icon.

---

## 2. Deterministic Lexicon (Anti-WHOOP Nomenclature)

All Kotlin classes, Room entities/columns, UI strings, and documentation in `io.demonad.monolith` must strictly adhere to this vocabulary. Do not import legacy consumer-wearable terminology into the new codebase.

| Prohibited Legacy Term | MONOLITH Standard Term | Code / Schema Identifier | Physiological & Engineering Definition |
| :--- | :--- | :--- | :--- |
| Recovery (%) | **Readiness** | `ReadinessScore` (`0..100`) | Acute autonomic rebound derived from trailing 60-day log-normal RMSSD ($\ln(\text{RMSSD})$), inverted RHR Z-score, Restoration ratio, and 7-day HRV CV stability, paired with a `FormulaTrace` breakdown. |
| Day Strain (0–21) | **Systemic Load** | `SystemicLoad` (`0.0..21.0`) | Composite cardiovascular + neuromuscular stress index combining Banister TRIMP heart-rate reserve impulse with anaerobic hypertrophy set burst detection on an asymptotic 21-point scale. |
| Sleep Performance | **Restoration** | `RestorationAudit` | Overnight parasympathetic floor efficiency, measuring duration spent below nocturnal RHR nadir, gravity + HR sleep staging (SWS/REM restorative fraction), 7-day load-adjusted sleep debt, and circular circadian regularity. |
| Health Monitor | **Drift Audit** | `DriftAuditReport` | Multi-variable anomaly check flagging skin temperature elevation ($>+0.5^\circ\text{C}$), respiratory rate spikes ($>+1.5\text{ bpm}$), RHR elevation ($Z_{\text{RHR}} > +1.5$), or HRV suppression ($Z_{\text{HRV}} < -1.5$). |
| Behavioral Journal | **Protocol Log** | `ProtocolEntry` | Lean binary daily audit tracking non-zero execution, macro adherence, stimulant cutoff, and rotating shift variance. |
| Cloud Sync / Backup | **The Vault** | `VaultRepository` | Local SQLite database (WAL mode) with deterministic JSON/CSV export, hot `VACUUM INTO` snapshots, and one-time historical import. |

---

## 3. Target Multi-Module Topology (`io.demonad.monolith`)

Enforce a strict directed acyclic graph (DAG) in Gradle. Lower-level modules must not depend on upper-level modules.

```text
monolith/
├── app/                  # [Android Application] MonolithAppContainer (Manual DI), Foreground BLE Service, WorkManager Watchdog/Drift Audits
├── core-ble/             # [Android Library] GATT client (MTU 247, CCCD queues), UUID registry, CLIENT_HELLO handshake, ring-buffer offload, reconnect watchdog
├── core-dsp/             # [Pure Kotlin JVM] Reassembler, CRC8/CRC16-Modbus/CRC32 framing, Whoop4/Whoop5 parsers, HistoricalStreams, R-R ectopic filter, RMSSD
├── core-engine/          # [Pure Kotlin JVM] Rolling 60-day baselines, ReadinessScore, hypertrophy SystemicLoad, RestorationAudit, DriftAuditReport, FormulaTrace
├── core-vault/           # [Android Library] Room DB (WAL mode) entities/DAOs, VaultExporter (JSON/CSV/SQLite), WhoopCsvImporter (.zip) & EdgeLegacyImporter
└── ui-obsidian/          # [Android Library] Jetpack Compose OLED brutalist theme, multi-track pinch-to-zoom Canvas charts, FormulaTrace drawer, single-screen console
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

Inspect `Demonad112/edge` (`spec/SPEC-edge-v1.md` and module source trees at commit `b52d617`) to extract ONLY proven protocol framing, BLE transport, deterministic analytics, and data portability logic. Leave all demo flavors, widget/Health Connect integrations, and UI bloat behind.

| Subsystem / Source in `Edge` | PORT & REFACTOR (Keep — Proven Core) | LEAVE BEHIND (Drop as Bloat) |
| :--- | :--- | :--- |
| **BLE Discovery & Transport** (`:core:ble`: `WhoopBleScanner`, `WhoopGattClient`, `WhoopSyncService`, `BleRuntimeBridge`, `SyncWatchdogWorker`, `Boot`/`Bluetooth` receivers) | • Primary Service UUIDs:<br>  - WHOOP 4.0: `61080001-8d6d-82b8-614a-1c8cb0f8dcc6`<br>  - WHOOP 5.0 / MG: `fd4b0001-cce1-4033-93ce-002d5875f58a`<br>  - Fallback name prefix `"WHOOP"`<br>• Doze-proof `connectedDevice` Foreground Service (`IMPORTANCE_MIN`), `TRANSPORT_LE`, `requestMtu(247)`, sequential CCCD subscription queue.<br>• WHOOP 5.0 / MG init frame `CLIENT_HELLO`: `aa0108000001e67123019101363e5c8d`<br>• Capped exponential reconnect backoff (`2s -> 4s -> 8s -> 16s -> 30s -> 60s`), `BootCompletedReceiver`, `BluetoothStateReceiver`, and 15-min `SyncWatchdogWorker`.<br>• Wire `Framing.buildCommand(SEND_HISTORICAL_DATA)` on reconnect to offload multi-hour offline strap ring-buffers.<br>• `BleRuntimeBridge` (`StateFlow<Int?>`) fast-path live HR dispatch. | • Legacy `com.edge.whoop` package & `edge_ble_prefs` naming.<br>• `EdgeWidgetRefresher.refreshAll()` and `KwgtTaskerBroadcaster.broadcast()` hooks inside `WhoopSyncService`.<br>• Dead GATT scanning experiments or hardcoded debug MAC addresses. |
| **Framing & Decoders** (`:core:protocol`: `Reassembler`, `Framing`, `Whoop4Parser`, `Whoop5Parser`, `HistoricalStreams`, `Streams` — adapted from `muftiarfan/noop`) | • Byte stream `Reassembler.feed(bytes)` chunk reassembly.<br>• Transport CRC validation: WHOOP 4.0 (`CRC8` poly `0x07`), WHOOP 5.0/MG (`CRC16-Modbus` poly `0xA001`, init `0xFFFF`), and inner payload `CRC32`.<br>• Live & historical decoders (`decodeHistorical` / `extractHistoricalStreams`) for HR, R-R intervals (ms), SpO2, Skin Temp ($^\circ\text{C}$), Respiration, Tri-axial Accelerometer/Gravity, and Battery SOC/mV. | • Uncalibrated/experimental FFT stubs and verbose raw hex dump loggers in production paths. |
| **Deterministic Analytics** (`:core:analytics`: `HrvAnalyzer`, `ReadinessEngine`, `SleepAnalytics`, `WorkoutAnalytics`, `FormulaTrace`) | • `FormulaTrace` audit model exposing intermediate variables and equation steps on every calculated metric.<br>• R-R physiological bounds $[300\text{ ms}, 2000\text{ ms}]$ + $>20\%$ rolling 5-interval median ectopic rejection.<br>• Log-normal $\ln(\text{RMSSD})$ Z-score against trailing 60-day baseline ($\max(\sigma_{60}, 0.05)$) and 7-day CV ($\text{CV}_{7\text{d}}$).<br>• Tanaka $\text{HR}_{\max} = 208 - (0.7 \times \text{age})$ (with user custom $\text{HR}_{\max}$ override), Karvonen HRR, Banister TRIMP augmented with anaerobic hypertrophy set burst detection, ACWR (`EWMA_7d / EWMA_28d`), gravity + HR sleep staging, circular circadian regularity, load-adjusted sleep debt, and multi-variable anomaly flags (`NORMAL`, `ELEVATED`, `ALERT`). | • Legacy "Recovery / Strain / Illness" naming (refactor to `Readiness`, `SystemicLoad`, `DriftAudit`). |
| **Persistence & Portability** (`:core:data`: `EdgeDatabase`, `EdgeRepository`, `WhoopCsvImporter`, `DataExporter`) | • WAL-mode SQLite schema design for core telemetry (`device`, `hr_sample`, `rr_interval`, `spo2_sample`, `skin_temp_sample`, `resp_sample`, `gravity_sample`, `battery_sample`, `restoration_session`, `training_session`, `daily_rollup`, `protocol_log`).<br>• Streaming `WhoopCsvImporter` for official WHOOP `.zip` archives (`physiological_cycles.csv`, `sleeps.csv`, `workouts.csv`).<br>• Deterministic JSON, CSV, and SQLite `VACUUM INTO` Vault export/import + one-time `EdgeLegacyImporter` for `edge_telemetry.db`. | • `DemoDataSeeder` & `demo` product flavor (`com.edge.whoop.demo`) — single clean production target only.<br>• `hc_sync_ledger` table and `PdfDocument` clinical report generator. |
| **Integrations & UI** (`:core:integrations`, `:app`) | • Tabular monospace (`tnum`) numeric discipline and multi-track pinch-to-zoom Compose Canvas charts with 30d/60d/90d trend drill-downs. | • **Drop `:core:integrations` entirely:** `EdgeCompactWidget` (2x2), `EdgeCockpitWidget` (4x2), `EdgeTrendWidget` (4x3), `KwgtTaskerBroadcaster` (`$br(edge, ...)$`), and `HealthConnectExporter`.<br>• Legacy 5-tab Material3 layout (`Cockpit`, `Sleep`, `Raw Inspector`, `Workouts`, `Settings`) — replace with single-screen `ui-obsidian` brutalist console + `FormulaTrace`, `Signal Inspector`, and `Protocol Log` drawers. |
| **Build & CI** (`libs.versions.toml`, `.github/workflows/`) | • Pinned Gradle/Kotlin/Compose/Room/WorkManager version catalog, zero-network manifest audit workflow, and signed release APK build path. | • Dual-flavor APK build matrix (`full`/`demo`) and unused Glance/HealthConnect dependencies. |

---

## 5. Phased Agent Execution Plan (Including Edge V1.1 Refinements)

Execute these tasks sequentially in `Demonad112/monolith`. Use GitHub MCP Server (`push_files` / `create_or_update_file`) to commit changes to `Demonad112/monolith` and verify Android CI passes after every push.

### Phase 1: Clean-Room Repository & Module Scaffold
* **Action:** Initialize the root Gradle project (`io.demonad.monolith`, `minSdk = 26`, `compileSdk = 35`, `targetSdk = 35`, AGP `8.6.1`, Gradle `8.7`, Kotlin `2.0.21`, KSP `2.0.21-1.0.28`, Compose BOM `2024.12.01`, Room `2.7.1`, WorkManager `2.10.0`) with the exact 6-module DAG defined in Section 3 and manual DI (`MonolithAppContainer`).
* **Action:** Configure `.github/workflows/build.yml` to run `./gradlew testDebugUnitTest assembleDebug`, verify zero `android.permission.INTERNET` entries across all manifests, and support signed release APK builds when keystore secrets are present.
* **Acceptance Criteria:** `./gradlew tasks` resolves all 6 modules with zero circular dependencies and CI passes on the clean scaffold.

### Phase 2: `core-dsp` & `core-engine` (Pure Kotlin Protocol, Math & `FormulaTrace`)
* **Action:** Inspect `Demonad112/edge/:core:protocol` and extract `Reassembler`, `Framing` (`CRC8` `0x07`, `CRC16-Modbus` `0xA001`/`0xFFFF`, `CRC32`, `SEND_HISTORICAL_DATA` command builder), `Whoop4Parser`, `Whoop5Parser`, `HistoricalStreams` (`decodeHistorical` / `extractHistoricalStreams`), `Streams`, and R-R filtering ($[300\text{ ms}, 2000\text{ ms}]$, $>20\%$ 5-interval median rejection) into `core-dsp`.
* **Action:** Inspect `Demonad112/edge/:core:analytics` and port deterministic math into `core-engine` using Section 2 nomenclature (`ReadinessScore`, hypertrophy-weighted `SystemicLoad`, `RestorationAudit` with gravity+HR sleep staging, `DriftAuditReport`, `ProtocolEntry`, and `FormulaTrace` audit models).
* **Acceptance Criteria:** 100% pure-JVM JUnit5 unit tests pass against captured 4.0 and 5.0/MG live/historical hex byte payloads, trailing 60-day baseline fixtures, acute overreaching, illness drift, and shift-work circadian inversion.

### Phase 3: `core-ble` (Surgical Hardware Ingestion & Ring-Buffer Offload)
* **Action:** Inspect `Demonad112/edge/:core:ble` and extract `WhoopBleScanner` (UUIDs `61080001-...` and `fd4b0001-...`), `WhoopGattClient` (`MTU 247`, sequential CCCD queue, `CLIENT_HELLO` `aa0108000001e67123019101363e5c8d`), `WhoopSyncService` (`connectedDevice` FGS, `2s..60s` exponential backoff), `BleRuntimeBridge`, `SyncWatchdogWorker` (15-min WorkManager), and `BootCompletedReceiver` / `BluetoothStateReceiver` into `core-ble`.
* **Action:** Wire `Framing.buildCommand(SEND_HISTORICAL_DATA)` directly into `WhoopGattClient` / `WhoopSyncService` on reconnect so multi-hour offline strap ring-buffers (HR, R-R, SpO2, skin temp, respiration, gravity) offload automatically. Strip all widget/KWGT callbacks and legacy `edge_ble_prefs` names.
* **Acceptance Criteria:** Zero `Edge` identifiers remain in `core-ble`; packet framing, ring-buffer offload, and reconnect state-machine tests pass.

### Phase 4: `core-vault` (WAL Room Persistence & Surgical Data Migration)
* **Action:** Implement WAL-mode Room database (`monolith_vault.db`, Room `2.7.1`) in `core-vault` with indexed entities (`DeviceEntity`, `HrSampleEntity`, `RrIntervalEntity`, `Spo2SampleEntity`, `SkinTempSampleEntity`, `RespSampleEntity`, `GravitySampleEntity`, `BatterySampleEntity`, `RestorationSessionEntity`, `TrainingSessionEntity`, `DailyRollupEntity`, `ProtocolLogEntity`).
* **Action:** Feed all backfilled sensor streams (`skin_temp_sample`, `resp_sample`, `spo2_sample`, `gravity_sample`) into the 60-second `VaultRepository.recomputeToday()` loop and automatic nightly gravity + HR sleep staging.
* **Action:** Port `WhoopCsvImporter` (streaming official WHOOP `.zip` parser for `physiological_cycles.csv`, `sleeps.csv`, `workouts.csv`), implement deterministic JSON/CSV/`VACUUM INTO` `VaultExporter`, and build `EdgeLegacyImporter` to migrate validated rows from an `edge_telemetry.db` snapshot while dropping `hc_sync_ledger` and corrupt records.
* **Acceptance Criteria:** Round-trip Room integration tests verify WAL persistence, backfilled sensor rollups, streaming `.zip` import, `Edge` DB migration, and deterministic Vault export/restore.

### Phase 5: `ui-obsidian` & `app` Wiring (OLED Brutalist Console)
* **Action:** Implement `ObsidianTheme` in `ui-obsidian` (`#050505` Void canvas, `#111111` Basalt cards, `1dp` `#222222` borders, `#DC2626` Arterial Crimson traces, `#F5F5F0` Bone White `tnum` numerals with `JetBrains Mono`, `#71717A` Slate labels) plus an adaptive OLED monochrome launcher icon.
* **Action:** Build the single-screen primary telemetry console (zero onboarding carousels, zero 5-tab bloat, zero Glance/KWGT/HealthConnect code):
  1. **Top Status Bar:** BLE link state, strap battery %/mV, ring-buffer sync progress, live HR readout (`BleRuntimeBridge`).
  2. **Hero Split Block:** **Readiness (0–100)** + **Systemic Load (0.0–21.0)** gauges (tapping any metric opens the `FormulaTrace` audit drawer).
  3. **Nocturnal Restoration Card:** RHR nadir, $\ln(\text{RMSSD})$ rebound vs. 60-day baseline, gravity+HR sleep staging blocks (SWS/REM restorative fraction), sleep debt, and circular circadian regularity.
  4. **Drift Audit Strip:** Skin temp delta ($^\circ\text{C}$), respiratory rate delta, SpO2 baseline, and `NORMAL` / `ELEVATED` / `ALERT` flags.
  5. **Signal Inspector Drawer:** Multi-track pinch-to-zoom Compose Canvas overlays (HR, R-R, skin temp, SpO2, respiration) and 30d/60d/90d historical trend drill-downs.
  6. **Protocol Log Drawer:** Fast binary daily toggles for non-zero execution, macro adherence, stimulant cutoff, and shift variance.
  7. **Vault & Hardware Sheet:** Strap pairing/MAC manager, user profile settings (age, custom $\text{HR}_{\max}$ override, baseline sleep requirement), and JSON/CSV/SQLite Vault export & `.zip`/`Edge` import triggers.
* **Acceptance Criteria:** `./gradlew testDebugUnitTest assembleDebug` passes and CI verifies zero `INTERNET` permissions in the merged manifest.
