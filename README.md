# MONOLITH // Local Biometric Engine

**Package:** `io.demonad.monolith`  
**Subtitle:** Autonomic & Hypertrophy Load Telemetry  
**Tagline:** *Raw sensor truth. Zero cloud. Zero rent.*

---

## Overview

MONOLITH is a 100% offline, local-first Android biometric and central nervous system (CNS) telemetry engine engineered for WHOOP 4.0 and WHOOP 5.0 / MG strap hardware. Built as a clean-room evolution of the proven protocol and deterministic math core from `Demonad112/edge` (commit `b52d617`), MONOLITH strips away demo flavors, external widget/Health Connect integrations, and consumer-wearable bloat in favor of an OLED brutalist console, hypertrophy-weighted load scoring, transparent `FormulaTrace` audits, and a local WAL-mode SQLite database (`The Vault`).

## Architectural Guarantees

* **Zero-Network Guarantee:** `android.permission.INTERNET` is strictly excluded from all source sets and manifests, enforced automatically via GitHub Actions CI manifest inspection.
* **Pure Kotlin Domain Core:** `core-dsp` and `core-engine` compile as pure Kotlin JVM modules (`kotlin("jvm")`) with zero `android.*` dependencies.
* **Clean-Room Shell Status:** Legacy code from `Demonad112/edge` is excluded from this repository until surgical extraction begins via [`AGENT_PROMPTS.md`](./AGENT_PROMPTS.md).

## Documentation & Execution Guides

* [`MONOLITH_SPEC.md`](./MONOLITH_SPEC.md) — Complete architectural mandate, pinned toolchain versions, deterministic anti-WHOOP lexicon, 6-module Gradle DAG, surgical extraction matrix (`Edge` `b52d617` -> `MONOLITH`), and 5-phase execution plan.
* [`AGENT_PROMPTS.md`](./AGENT_PROMPTS.md) — Three sequential, copy-paste-ready prompts for AI coding agents (Claude Code CLI / Gemini Tasks).

## Planned Module Topology (`io.demonad.monolith`)

```text
monolith/
├── app/          # Android Application: MonolithAppContainer (Manual DI), Foreground BLE Service, WorkManager Watchdog
├── core-ble/     # Android Library: GATT client (MTU 247, CCCD queues), CLIENT_HELLO, ring-buffer offload, reconnect watchdog
├── core-dsp/     # Pure Kotlin JVM: Reassembler, CRC8/CRC16-Modbus/CRC32 framing, Whoop4/5 parsers, R-R ectopic filter, RMSSD
├── core-engine/  # Pure Kotlin JVM: 60-day rolling baselines, Readiness, hypertrophy Systemic Load, Restoration, Drift Audit, FormulaTrace
├── core-vault/   # Android Library: WAL-mode Room DB, JSON/CSV/SQLite Vault exporter, WHOOP .zip & Edge DB legacy importer
└── ui-obsidian/  # Android Library: Jetpack Compose OLED brutalist console (#050505 Void, #DC2626 Crimson), FormulaTrace drawer
```
