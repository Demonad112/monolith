# MONOLITH // Phased AI Agent Execution Prompts

Use these three sequential prompts in **Claude Code CLI** or **Gemini Tasks** with access to both `Demonad112/edge` (read-only source) and `Demonad112/monolith` (target repository). Do not advance to the next prompt until the current phase compiles cleanly and passes all unit tests.

---

## Prompt 1: Clean-Room Scaffold + Pure Kotlin Core (`Phase 1` & `Phase 2`)

```text
Read MONOLITH_SPEC.md in the root of this repository. You are building MONOLITH // Local Biometric Engine (`io.demonad.monolith`) as a clean-room multi-module Android project.

Execute Phase 1 and Phase 2 strictly according to the spec:
1. Initialize the Gradle multi-module structure (`app`, `core-ble`, `core-dsp`, `core-engine`, `core-vault`, `ui-obsidian`) using Kotlin 2.x, `libs.versions.toml`, `minSdk = 26`, `targetSdk = 35`, and the exact DAG dependency rules in Section 3.
2. Enforce pure Kotlin JVM (`kotlin("jvm")`) for `core-dsp` and `core-engine` with zero `android.*` imports.
3. Inspect `../edge` (read-only) ONLY to extract verified R-R interval artifact filtering and RMSSD math, refactoring all identifiers into the Section 2 Deterministic Lexicon (`ReadinessScore`, `SystemicLoad`, `RestorationAudit`, `DriftAuditReport`, `ProtocolEntry`). Leave all legacy UI, dead experiments, and bloat behind.
4. Write deterministic JUnit5 unit tests in `core-dsp` and `core-engine` covering ectopic beat filtering, 30-day rolling baselines, acute overreaching, illness drift, and shift-work sleep inversion.
5. Configure `.github/workflows/build.yml` for automated CI builds and unit tests.

Verify `./gradlew testDebugUnitTest assembleDebug` passes with zero errors before concluding.
```

---

## Prompt 2: Surgical BLE Ingestion & Encrypted Vault (`Phase 3` & `Phase 4`)

```text
Read MONOLITH_SPEC.md. Phase 1 and Phase 2 are complete. Now execute Phase 3 (`core-ble`) and Phase 4 (`core-vault`):

1. Inspect `../edge` (read-only) to extract ONLY verified GATT service/characteristic UUIDs, handshake/auth byte sequences, historical ring-buffer pull commands, CRC validation, and raw byte-to-metric decoders (HR, R-R ms, 3-axis accelerometer, skin temp, SpO2).
2. Implement `core-ble` around clean Kotlin `StateFlow`/`SharedFlow` streams emitting `core-dsp` domain frames, backed by an exponential-backoff reconnect watchdog. Drop all hardcoded MACs, dead scan hacks, and legacy `Edge` class names.
3. Add packet-parser unit tests in `core-ble` using captured hex byte payloads for 4.0 and 5.0/MG packets.
4. Implement `core-vault` with SQLCipher-encrypted Room entities (`BiometricSampleEntity`, `DailyReadinessEntity`, `SystemicLoadEntity`, `RestorationEntity`, `ProtocolLogEntity`), deterministic JSON/CSV `VaultExporter`, and a standalone `EdgeLegacyImporter` that migrates valid historical records from an `Edge` database/JSON snapshot while dropping corrupt or incomplete rows.

Verify all `core-ble` and `core-vault` tests pass via `./gradlew testDebugUnitTest`.
```

---

## Prompt 3: OLED Brutalist Console & Foreground Wiring (`Phase 5`)

```text
Read MONOLITH_SPEC.md. Execute Phase 5 to implement `ui-obsidian` and wire `app`:

1. Build `ObsidianTheme` in `ui-obsidian` using the exact OLED brutalist palette (`#050505` Void canvas, `#111111` Basalt cards, `1dp` `#222222` borders, `#DC2626` Arterial Crimson traces, `#F5F5F0` Bone White tabular figures with `JetBrains Mono`, `#71717A` Slate metadata).
2. Build the single-screen primary telemetry console (zero onboarding carousels, zero social feeds, zero cloud sync):
   - Top status bar: BLE link state, wearable battery %, ring-buffer sync progress.
   - Hero split block: Readiness (0–100) and Systemic Load (0.0–21.0) gauges.
   - Nocturnal Restoration card: RHR nadir, RMSSD rebound vs. 30-day baseline, and sleep stage blocks.
   - Drift Audit strip: Skin temp delta, respiratory rate, and active anomaly flags.
   - Protocol Log drawer: Binary daily toggles for non-zero execution, macro adherence, stimulant timing, and shift variance.
3. Wire `app` with a Foreground BLE Service for continuous background packet ingestion and periodic `WorkManager` Drift Audits.
4. Audit `app/src/main/AndroidManifest.xml` to ensure `android.permission.INTERNET` is completely absent.

Verify `./gradlew assembleDebug` produces a clean `monolith-debug.apk`.
```
