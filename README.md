# MONOLITH // Local Biometric Engine

**Package:** `io.demonad.monolith`  
**Subtitle:** Autonomic & Hypertrophy Load Telemetry  
**Tagline:** *Raw sensor truth. Zero cloud. Zero rent.*

---

## Overview

MONOLITH is a self-contained, local-first Android biometric and central nervous system (CNS) telemetry engine designed to ingest raw Bluetooth Low Energy (BLE) wearable sensor packets, compute deterministic recovery and resistance-training load metrics on-device, and store all historical telemetry in an encrypted local database (`The Vault`) with zero cloud dependencies or recurring subscriptions.

## Repository Status: Clean-Room Shell

This repository is initialized as a clean-room shell containing the architecture specification and phased agent execution prompts. Legacy code from `Demonad112/edge` is intentionally excluded until surgical extraction begins in Phase 2/3.

* [`MONOLITH_SPEC.md`](./MONOLITH_SPEC.md) — Full architectural mandate, deterministic anti-WHOOP lexicon, 6-module Gradle DAG, selective migration matrix, and phased execution plan.
* [`AGENT_PROMPTS.md`](./AGENT_PROMPTS.md) — Sequential, copy-paste-ready execution prompts for AI coding agents (Claude Code CLI / Gemini Tasks).

## Planned Module Topology

```text
monolith/
├── app/          # Android Application: Foreground BLE Service, WorkManager Drift Audits, DI wiring
├── core-ble/     # Android Library: GATT client, UUID registry, packet framing, ring-buffer sync watchdog
├── core-dsp/     # Pure Kotlin JVM: PPG artifact rejection, R-R interval filtering, SpO2 & skin-temp math
├── core-engine/  # Pure Kotlin JVM: Rolling 30-day baselines, Readiness, Systemic Load, Restoration & Drift math
├── core-vault/   # Android Library: SQLCipher-encrypted Room DB, JSON/CSV Vault exporter, Edge legacy importer
└── ui-obsidian/  # Android Library: Jetpack Compose OLED brutalist console (#050505 Void, #DC2626 Crimson)
```
