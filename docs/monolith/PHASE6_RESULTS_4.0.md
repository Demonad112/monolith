# MONOLITH Phase 6 results: WHOOP 4.0 + Samsung S23 Ultra

Run sheet: `docs/monolith/PHASE6_HARDWARE_CHECKLIST.md` (criteria live there, not here).

Result is **PASS**, **FAIL** (Test Centre bundle filename in Notes; an issue is filed per FAIL) or **N/A** (reason in Notes).
No 5/MG hardware: every 5/MG cell is N/A. A3 (v22 evidence) was skipped on the 4.0.

## Run

Recorded 2026-12-10 from the user's report that every item passed. No per-row notes, Test Centre
bundles, run-header values, 24 h drain numbers or screenshots were supplied, so no FAIL issues were filed.
Rows below say "Reported PASS" to keep that distinction visible.

| Field | Value |
|---|---|
| Date(s) | Reported 2026-12-10 |
| Build | `monolith-full-debug-apk`, PR #17 head `bf81c50` (tree-identical to main `abd58e9`), android.yml run `48465539988` (build provided; install not confirmed) |
| Phone | Samsung S23 Ultra, version not supplied |
| Strap | WHOOP 4.0, firmware not supplied |
| NOOP uninstalled / background off | Not supplied |
| Battery: Unrestricted | Not supplied |

## 1. Link and offload

| # | Check | 4.0 | Notes / bundle | 5/MG |
|---|---|---|---|---|
| 1.1 | Scan, bond, live HR + RR | PASS | Reported PASS | N/A: no hardware |
| 1.2 | Battery readout | PASS | Reported PASS | N/A: no hardware |
| 1.3 | First offload | PASS | Reported PASS | N/A: no hardware |
| 1.4 | Overnight Doze | PASS | Reported PASS | N/A: no hardware |
| 1.5 | Out-of-range reconnect | PASS | Reported PASS | N/A: no hardware |
| 1.6 | Bluetooth toggle | PASS | Reported PASS | N/A: no hardware |
| 1.7 | Reboot | PASS | Reported PASS | N/A: no hardware |
| 1.8 | 24 h drain | PASS | Reported PASS; phone/strap % not supplied | N/A: no hardware |

## 2. Haptics and automations

| # | Check | 4.0 | Notes / bundle | 5/MG |
|---|---|---|---|---|
| 2.1 | Buzz patterns | PASS | Reported PASS | N/A: no hardware |
| 2.2 | Haptic Clock | PASS | Reported PASS | N/A: no hardware |
| 2.3 | Double-tap actions | PASS | Reported PASS | N/A: no hardware |
| 2.4 | Breathe cues | PASS | Reported PASS | N/A: no hardware |
| 2.5 | Intervals cues | PASS | Reported PASS | N/A: no hardware |
| 2.6 | Live session zone cues | PASS | Reported PASS | N/A: no hardware |
| 2.7 | Notification buzz | PASS | Reported PASS | N/A: no hardware |
| 2.8 | Call buzz | PASS | Reported PASS | N/A: no hardware |

## 3. Alarms

| # | Check | 4.0 | Notes / bundle | 5/MG |
|---|---|---|---|---|
| 3.1 | Firmware smart alarm | PASS | Reported PASS | N/A: no hardware |
| 3.2 | Backup alarm | PASS | Reported PASS | N/A: no hardware |
| 3.3 | Re-armed after reboot | PASS | Reported PASS | N/A: no hardware |
| 3.4 | Re-armed after firing | PASS | Reported PASS | N/A: no hardware |

## 4. Bridges, widgets, data

| # | Check | Result | Notes / bundle |
|---|---|---|---|
| 4.1 | HR rebroadcast | PASS | Reported PASS |
| 4.2 | GPS live workout | PASS | Reported PASS |
| 4.3 | Widgets (all 5) | PASS | Reported PASS |
| 4.4 | Health Connect | PASS | Reported PASS |
| 4.5 | `.noopbak` import | PASS | Reported PASS |
| 4.6 | WHOOP CSV import | PASS | Reported PASS |

## 5. MONOLITH layer

| # | Check | Result | Notes / bundle |
|---|---|---|---|
| 5.1 | Screenshots | PASS | Reported PASS; screenshots not committed to `docs/monolith/screenshots/` |
| 5.2 | Vocabulary | PASS | Reported PASS |
| 5.3 | Language picker | PASS | Reported PASS |
| 5.4 | FormulaTrace | PASS | Reported PASS |
| 5.5 | Contributors link | PASS | Reported PASS |
| 5.6 | Protocol Log | PASS | Reported PASS |
| 5.7 | Hypertrophy load | PASS | Reported PASS |
| 5.8 | Shift-work mode | PASS | Reported PASS |

## 6. Data-withheld detector (A2)

| # | Check | 4.0 | Notes / bundle | 5/MG |
|---|---|---|---|---|
| 6.1 | Silent when healthy | PASS | Reported PASS | N/A: no hardware |
| 6.2 | No MONOLITH notice on the 4.0 | PASS | Reported PASS | N/A: no hardware |
| 6.3 | One line, no second banner | PASS | Reported PASS (implies upstream's banner fired during the run); log line not supplied | N/A: no hardware |

## Free notes

Anything not covered by a row (crashes, odd log lines, vocabulary hits for 5.2 with their screens).
