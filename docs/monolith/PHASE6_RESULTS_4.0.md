# MONOLITH Phase 6 results: WHOOP 4.0 + Samsung S23 Ultra

Run sheet: `docs/monolith/PHASE6_HARDWARE_CHECKLIST.md` (criteria live there, not here).

Result is **PASS**, **FAIL** (Test Centre bundle filename in Notes; an issue is filed per FAIL) or **N/A** (reason in Notes).
No 5/MG hardware: every 5/MG cell is N/A. A3 (v22 evidence) was skipped on the 4.0.

## Run

| Field | Value |
|---|---|
| Date(s) | |
| Build | `monolith-full-debug-apk`, commit `<sha>`, android.yml run `<id>` |
| Phone | Samsung S23 Ultra, One UI / Android `<version>` |
| Strap | WHOOP 4.0, firmware `<version>` |
| NOOP uninstalled / background off | |
| Battery: Unrestricted | |

## 1. Link and offload

| # | Check | 4.0 | Notes / bundle | 5/MG |
|---|---|---|---|---|
| 1.1 | Scan, bond, live HR + RR |  |  | N/A: no hardware |
| 1.2 | Battery readout |  |  | N/A: no hardware |
| 1.3 | First offload |  |  | N/A: no hardware |
| 1.4 | Overnight Doze |  |  | N/A: no hardware |
| 1.5 | Out-of-range reconnect |  |  | N/A: no hardware |
| 1.6 | Bluetooth toggle |  |  | N/A: no hardware |
| 1.7 | Reboot |  |  | N/A: no hardware |
| 1.8 | 24 h drain |  |  | N/A: no hardware |

## 2. Haptics and automations

| # | Check | 4.0 | Notes / bundle | 5/MG |
|---|---|---|---|---|
| 2.1 | Buzz patterns |  |  | N/A: no hardware |
| 2.2 | Haptic Clock |  |  | N/A: no hardware |
| 2.3 | Double-tap actions |  |  | N/A: no hardware |
| 2.4 | Breathe cues |  |  | N/A: no hardware |
| 2.5 | Intervals cues |  |  | N/A: no hardware |
| 2.6 | Live session zone cues |  |  | N/A: no hardware |
| 2.7 | Notification buzz |  |  | N/A: no hardware |
| 2.8 | Call buzz |  |  | N/A: no hardware |

## 3. Alarms

| # | Check | 4.0 | Notes / bundle | 5/MG |
|---|---|---|---|---|
| 3.1 | Firmware smart alarm |  |  | N/A: no hardware |
| 3.2 | Backup alarm |  |  | N/A: no hardware |
| 3.3 | Re-armed after reboot |  |  | N/A: no hardware |
| 3.4 | Re-armed after firing |  |  | N/A: no hardware |

## 4. Bridges, widgets, data

| # | Check | Result | Notes / bundle |
|---|---|---|---|
| 4.1 | HR rebroadcast |  |  |
| 4.2 | GPS live workout |  |  |
| 4.3 | Widgets (all 5) |  |  |
| 4.4 | Health Connect |  |  |
| 4.5 | `.noopbak` import |  |  |
| 4.6 | WHOOP CSV import |  |  |

## 5. MONOLITH layer

| # | Check | Result | Notes / bundle |
|---|---|---|---|
| 5.1 | Screenshots |  |  |
| 5.2 | Vocabulary |  |  |
| 5.3 | Language picker |  |  |
| 5.4 | FormulaTrace |  |  |
| 5.5 | Contributors link |  |  |
| 5.6 | Protocol Log |  |  |
| 5.7 | Hypertrophy load |  |  |
| 5.8 | Shift-work mode |  |  |

## 6. Data-withheld detector (A2)

| # | Check | 4.0 | Notes / bundle | 5/MG |
|---|---|---|---|---|
| 6.1 | Silent when healthy |  |  | N/A: no hardware |
| 6.2 | No MONOLITH notice on the 4.0 |  |  | N/A: no hardware |
| 6.3 | One line, no second banner |  |  | N/A: no hardware |

## Free notes

Anything not covered by a row (crashes, odd log lines, vocabulary hits for 5.2 with their screens).
