# MONOLITH // Local Biometric Engine — Architecture & Selective Migration Specification

**Application ID:** `io.demonad.monolith`  
**Display Title:** `MONOLITH // Local Biometric Engine`  
**Subtitle:** `Autonomic & Hypertrophy Load Telemetry`  
**Source Repository:** `Demonad112/edge` (Legacy prototype — read-only reference for surgical extraction)  
**Target Repository:** `Demonad112/monolith` (Clean-room multi-module Kotlin/Compose build)

---

## 1. Architectural Mandate & Design Constraints

MONOLITH is a local-first, offline-capable Android biometric telemetry engine engineered to ingest raw Bluetooth Low Energy (BLE) sensor packets from 4.0 and 5.0/MG wearable hardware, compute deterministic autonomic recovery and resistance-training load metrics on-device, and persist all records in an encrypted local database.

* **Zero Cloud / Zero SaaS Bloat:** No remote telemetry endpoints, no authentication walls, no analytics SDKs (Firebase, Crashlytics, Mixpanel), and no social/community features.
* **Pure Kotlin Domain Core:** `core-dsp` and `core-engine` must compile as pure Kotlin JVM modules (`kotlin("jvm")`) with zero `android.*` imports so signal filtering and baseline math run deterministically under JUnit5 without emulator overhead.
* **OLED Brutalist UI (`ui-obsidian`):** Pitch-black `#050505` void canvas, `#111111` basalt cards with `1dp` `#222222` borders, `#DC2626` arterial crimson telemetry traces, `#F5F5F0` bone-white tabular readouts (`JetBrains Mono`), and `#71717A` slate metadata.

---

## 2. Deterministic Lexicon (Anti-WHOOP Nomenclature)

All Kotlin classes, database columns, UI strings, and documentation in `io.demonad.monolith` must strictly adhere to this vocabulary. Do not import legacy consumer-wearable terminology into the new codebase.

| Prohibited Legacy Term | MONOLITH Standard Term | Code / Schema Identifier | Physiological & Engineering Definition |
| :--- | :--- | :--- | :--- |
| Recovery (%) | **Readiness** | `ReadinessScore` (`0..100`) | Acute autonomic rebound derived from rolling 30-day nocturnal RMSSD and resting heart rate (RHR) deviation. |
| Day Strain (0–21) | **Systemic Load** | `SystemicLoad` (`0.0..21.0`) | Composite cardiovascular + neuromuscular stress index weighted for anaerobic resistance sets and heart-rate zone impulse. |
| Sleep Performance | **Restoration** | `RestorationAudit` | Overnight parasympathetic floor efficiency, measuring duration spent below nocturnal RHR nadir and deep/REM continuity. |
| Health Monitor | **Drift Audit** | `DriftAuditReport` | Multi-variable anomaly check flagging skin temperature elevation, respiratory rate spikes, or sustained HRV suppression. |
| Behavioral Journal | **Protocol Log** | `ProtocolEntry` | Binary daily audit tracking non-zero execution, macro adherence, stimulant timing, and shift-schedule variance. |
| Cloud Sync / Backup | **The Vault** | `VaultRepository` | Local SQLCipher-encrypted Room database with manual deterministic JSON/CSV export and import. |

---

## 3. Target Multi-Module Topology (`io.demonad.monolith`)

Enforce a strict directed acyclic graph (DAG) in Gradle. Lower-level modules must not depend on upper-level modules.

```text
monolith/
├── app/                  # [Android Application] DI wiring (Hilt/Manual), Foreground BLE Service, WorkManager Drift Audits
├── core-ble/             # [Android Library] GATT client, UUID registry, packet framing, ring-buffer sync, reconnect watchdog
├── core-dsp/             # [Pure Kotlin JVM] PPG artifact rejection, R-R interval filtering, SpO2 & skin-temp conversion
├── core-engine/          # [Pure Kotlin JVM] Rolling 30-day baselines, Readiness, Systemic Load, Restoration & Drift math
├── core-vault/           # [Android Library] Room DB entities/DAOs, SQLCipher passphrase management, JSON/CSV Vault exporter
└── ui-obsidian/          # [Android Library] Jetpack Compose OLED brutalist theme, custom Canvas PPG/HRV charts, dashboard
```

### Dependency Rules
* `app` -> depends on `core-ble`, `core-dsp`, `core-engine`, `core-vault`, `ui-obsidian`
* `ui-obsidian` -> depends on `core-engine` (domain models only; zero direct BLE or Room access)
* `core-vault` -> depends on `core-engine`
* `core-ble` -> depends on `core-dsp` (emits validated raw frames)
* `core-engine` -> depends on `core-dsp`
* `core-dsp` -> standard library + `kotlinx-coroutines-core` only

---

## 4. Selective Migration Matrix (`Edge` -> `MONOLITH`)

When inspecting `Demonad112/edge`, apply this triage filter. Extract only battle-tested hardware protocol logic and validated biometric data; discard experimental scaffolding and dead code.

| Category | PORT & REFACTOR (Keep) | LEAVE BEHIND (Drop as Bloat) |
| :--- | :--- | :--- |
| **BLE Protocol & GATT** | Verified service/characteristic UUIDs, handshake/auth byte sequences, historical ring-buffer pull commands, CRC/checksum verification, and packet framing structs. | Hardcoded debug MAC addresses, dead GATT scanning experiments, commented-out bonding hacks, and duplicate service wrappers. |
| **Sensor & DSP Parsing** | Raw byte-to-metric decoders for HR, R-R intervals (ms), 3-axis accelerometer magnitude, skin temperature, and SpO2. | Uncalibrated/experimental FFT stubs, unused filter prototypes, and raw byte dump loggers left in production paths. |
| **Database & Historical Data** | Validated historical biometric records (timestamps, R-R intervals, HR samples, sleep/restoration windows) via a clean one-time JSON/SQLite migration importer. | Legacy Room schema versions (`v1..vN` auto-migration clutter), unused tables, unreferenced DAO queries, and legacy column names. |
| **Scoring & Math** | Proven RMSSD calculation functions, rolling baseline window logic, and HR zone impulse accumulators. | Magic-number heuristic tweaks without unit tests, placeholder mock data generators, and legacy "Strain/Recovery" naming. |
| **UI & Resources** | Reusable custom Compose Canvas path math (if clean) and monochrome vector icons. | Legacy screens, Material3 default color palettes, unused XML layouts, onboarding carousels, and verbose debug overlays. |
| **Build & CI** | Working Gradle version catalog (`libs.versions.toml`) dependency pins and GitHub Actions APK release workflow (updated to `monolith`). | Unused library dependencies, redundant ProGuard rules for removed SDKs, and legacy `edge` package artifacts. |

---

## 5. Phased Agent Execution Plan

Execute these tasks sequentially in the new `monolith` repository. Do not proceed to the next phase until Gradle compilation and unit tests pass for the active phase.

### Phase 1: Clean-Room Repository & Module Scaffold
* **Action:** Initialize the root Gradle project (`io.demonad.monolith`, `minSdk = 26`, `targetSdk = 35`, Kotlin 2.x, Compose BOM, `libs.versions.toml`) with the exact 6-module structure defined in Section 3.
* **Action:** Configure GitHub Actions CI (`.github/workflows/build.yml`) to run `./gradlew testDebugUnitTest assembleDebug` on push.
* **Acceptance Criteria:** `./gradlew tasks` resolves all 6 modules with zero circular dependencies and clean baseline compilation.

### Phase 2: `core-dsp` & `core-engine` (Pure Kotlin Domain & Math)
* **Action:** Port verified R-R interval artifact filtering (e.g., >20% successive interval ectopic beat rejection) and RMSSD computation into `core-dsp`.
* **Action:** Implement deterministic domain models (`ReadinessScore`, `SystemicLoad`, `RestorationAudit`, `DriftAuditReport`, `ProtocolEntry`) and 30-day rolling baseline calculators in `core-engine`.
* **Acceptance Criteria:** 100% of core formulas covered by JUnit5 unit tests using deterministic synthetic biometric fixtures (baseline, acute overreaching, illness drift, and shift-work sleep inversion).

### Phase 3: `core-ble` (Surgical Hardware Ingestion Port)
* **Action:** Extract only the verified GATT UUID constants, packet framing, CRC validation, and historical ring-buffer sync state machine from `Demonad112/edge` into `core-ble`.
* **Action:** Refactor emitted sensor frames to output clean `core-dsp` domain types over Kotlin `SharedFlow` / `StateFlow` with an exponential-backoff reconnect watchdog.
* **Acceptance Criteria:** Zero legacy `Edge` class names or UI callbacks inside `core-ble`; packet parser unit tests pass against captured hex byte payloads from 4.0 and 5.0/MG packets.

### Phase 4: `core-vault` (Encrypted Local Persistence & Legacy Importer)
* **Action:** Build Room entities and DAOs (`BiometricSampleEntity`, `DailyReadinessEntity`, `SystemicLoadEntity`, `RestorationEntity`, `ProtocolLogEntity`) using the Section 2 lexicon.
* **Action:** Implement `VaultExporter` (deterministic JSON/CSV export) and a standalone `EdgeLegacyImporter` utility that reads an exported `Edge` database/JSON snapshot, maps valid historical HR/R-R/sleep data into `MONOLITH` entities, and drops corrupt or incomplete rows.
* **Acceptance Criteria:** Round-trip Room integration tests verify encrypted storage, deterministic export, and clean import of historical `Edge` data without schema bloat.

### Phase 5: `ui-obsidian` & `app` Wiring (OLED Brutalist Console)
* **Action:** Implement the `ObsidianTheme` color/typography tokens (`#050505` Void, `#111111` Basalt, `#DC2626` Crimson, `#F5F5F0` Bone White, `JetBrains Mono` tabular figures).
* **Action:** Build the single-screen primary telemetry console displaying:
  1. Top status bar: BLE link state, battery %, ring-buffer sync progress.
  2. Hero split block: **Readiness (0–100)** + **Systemic Load (0.0–21.0)** gauges.
  3. **Nocturnal Restoration** card: RHR nadir, RMSSD rebound vs. 30-day baseline, and sleep stage blocks.
  4. **Drift Audit** strip: Skin temp delta, respiratory rate, and active anomaly flags.
  5. **Protocol Log** quick-toggle drawer for daily binary execution tracking.
* **Action:** Wire the Android Foreground Service in `app` for continuous background BLE ingestion and periodic `WorkManager` Drift Audits.
* **Acceptance Criteria:** `./gradlew assembleDebug` produces a signed debug APK (`monolith-debug.apk`) that boots directly into the telemetry console with zero external network permissions in `AndroidManifest.xml` (verify `<uses-permission android:name="android.permission.INTERNET" />` is omitted).
