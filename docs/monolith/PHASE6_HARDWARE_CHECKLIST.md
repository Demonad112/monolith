# MONOLITH Phase 6: hardware validation checklist

BLE, haptics, alarms, widgets and background survival cannot be tested in CI or in the cloud container.
This is the run sheet for a phone with a WHOOP 4.0 and, if available, a WHOOP 5.0/MG. Standard HR
straps are out of scope for now (device scope is WHOOP only, so the Add Device wizard doesn't offer them).

Record each item as **PASS**, **FAIL** (attach a Test Centre bundle) or **N/A** (with the reason).

## 0. Setup

1. Uninstall NOOP, or turn off its "Keep connected in the background". Two apps holding one strap fight
   over the bond.
2. Install the CI artifact `monolith-full-debug-apk` from the merged PR's run:
   `adb install -r app-full-debug.apk`
3. Settings → Test Centre: turn on the domains that match the section you're testing (Connection,
   Sync, Recovery, Sleep, Haptics…). Export a bundle after every FAIL.
4. Settings → Battery: allow "Unrestricted" (vendor battery optimisation kills the FGS otherwise).

## 1. Link and offload

| # | Check | Pass criterion | 4.0 | 5/MG |
|---|---|---|---|---|
| 1.1 | Scan, bond, live HR + RR | Live screen shows HR and RR within 10 s of tapping the strap | | |
| 1.2 | Battery readout | Matches the official app's % within ±5 | | |
| 1.3 | First offload | Covers about 14 days (4.0); 5/MG banks less, so note what it covers | | |
| 1.4 | Overnight Doze | 8 h with screen off; FGS notification still present; night scored in the morning | | |
| 1.5 | Out-of-range reconnect | Walk out of range 5 min, come back: reconnects with no tap | | |
| 1.6 | Bluetooth toggle | BT off then on: reconnects with no tap | | |
| 1.7 | Reboot | Phone reboot: FGS restarts, strap reconnects | | |
| 1.8 | 24 h drain | Phone and strap battery % over 24 h of normal wear (note the numbers) | | |

## 2. Haptics and automations

| # | Check | Pass criterion | 4.0 | 5/MG |
|---|---|---|---|---|
| 2.1 | Buzz patterns | Single, Double, Triple and Long each feel distinct | | |
| 2.2 | Haptic Clock | Buzzes the current time correctly | | |
| 2.3 | Double-tap actions | Buzz back, Haptic Clock, Mark moment and Sleep mark each fire | | |
| 2.4 | Breathe cues | Breathe / Calm / Resonance pace cues land on the inhale/exhale boundary | | |
| 2.5 | Intervals cues | Work/rest transitions buzz | | |
| 2.6 | Live session zone cues | Buzz only on drifting out of today's band | | |
| 2.7 | Notification buzz | Per-app buzz for an enabled app, none for a disabled one | | |
| 2.8 | Call buzz | Phone call and a VoIP call (WhatsApp/Signal) buzz | | |

## 3. Alarms

| # | Check | Pass criterion | 4.0 | 5/MG |
|---|---|---|---|---|
| 3.1 | Firmware smart alarm | Fires inside the wake window with MONOLITH force-stopped | | 5/MG: experimental, note result |
| 3.2 | Backup alarm | Phone alarm fires if the strap alarm doesn't | | |
| 3.3 | Re-armed after reboot | Alarm still set after a reboot | | |
| 3.4 | Re-armed after firing | Strap stays bonded overnight; the alarm buzzes in full, about 5 min later the log shows one arm for the next occurrence, and the Sleep tab card moves to that time. The next morning it fires again | | |

## 4. Bridges, widgets, data

| # | Check | Pass criterion |
|---|---|---|
| 4.1 | HR rebroadcast | A Garmin watch or gym machine pairs to the phone as an HR sensor and shows live HR |
| 4.2 | GPS live workout | Route recorded and drawn on the workout detail |
| 4.3 | Widgets (all 5) | Live HR, Stress, Compact, Full and Coach Brief update from live data within 15 min; Obsidian surfaces in dark mode |
| 4.4 | Health Connect | Reads steps/HRV/sleep; write-back shows MONOLITH as a source |
| 4.5 | `.noopbak` import | Import a backup from NOOP 12.1; 7 days of Readiness and Systemic Load match NOOP's to the integer |
| 4.6 | WHOOP CSV import | History lands; Readiness/Systemic Load/Restoration populate |

## 5. MONOLITH layer (Phases 3–5)

| # | Check | Pass criterion |
|---|---|---|
| 5.1 | Screenshots | Today, Live, Sleep, Strain/Workouts on Obsidian (dark). Save to `docs/monolith/screenshots/` |
| 5.2 | Vocabulary | No "Charge", "Effort", "Rest" (as a score), "Recovery", "Strain", "Journal" or "NOOP" in the UI outside WHOOP comparisons and release notes. Hardcoded Kotlin labels are a known gap (see archive/HANDOFF.md); note each one you see with its screen |
| 5.3 | Language picker | Not shown in Settings → Appearance |
| 5.4 | FormulaTrace | Settings → Today hero → Instruments. Tap the matrix: Readiness score in the drawer rounds to the ring's number; Restoration tab rounds to the Rest ring for a night scored on the phone. An imported day shows the mismatch note instead of a silent second number |
| 5.5 | Contributors link | Drawer → Open contributors opens upstream's Charge breakdown |
| 5.6 | Protocol Log | Four "Protocol · …" questions present in the journal; deleting one and tapping Settings → MONOLITH → Restore brings it back |
| 5.7 | Hypertrophy load | Toggle on + Hypertrophy phase + an imported Hevy CSV: 7-day volume equals the sum of the imported sessions' "volume load" notes |
| 5.8 | Shift-work mode | Toggle on with Daily cycle = Midnight shows the warning; = Sleep shows the OK line; plan days step 1 h/day to the target |

## 6. Data-withheld detector (A2)

On a WHOOP 4.0 the detector can only reach `WITHHELD_UNKNOWN_CAUSE`, and that state draws no MONOLITH
notice: upstream's EmptySyncTracker / clock-lost (#1683 stale-record) banner already covers it. Every
state change writes one always-on strap-log line starting `MONOLITH data-withheld:` (no Test Centre domain
needed). Read the strap log from Settings → Test Centre → export, or the in-app log view.

| # | Check | Pass criterion | 4.0 | 5/MG |
|---|---|---|---|---|
| 6.1 | Silent when healthy | Across a day of normal syncs on a healthy 4.0 (each offload banks rows), no line starting `MONOLITH data-withheld:` appears in the strap log | | N/A: no hardware |
| 6.2 | No MONOLITH notice on the 4.0 | DevicesSheet, the Live tab and ConnectionHelp show no withheld notice, whether or not upstream's banner is showing | | N/A: no hardware |
| 6.3 | One line, no second banner | Only if upstream's empty-sync / clock-lost banner fires during the run: the log shows exactly one `CLEAR -> WITHHELD_UNKNOWN_CAUSE` line for that connection (with `family=WHOOP4`, `emptyStreak>=3`), no repeat of it while the link stays up, and the UI shows only upstream's banner. A `WITHHELD_UNKNOWN_CAUSE -> CLEAR` line on disconnect or after an offload that banks rows is expected. If the banner never fires, record N/A | | N/A: no hardware |

Edge cases for 6.1 and 6.3:
- The detector keys on upstream's empty-offload streak (3+ in a row), not on the #1683 stale-record read.
  A stale-record banner that fires with a streak under 3 correctly logs no detector line; record that as
  PASS with a note, not FAIL.
- Upstream does not reset the streak on disconnect, so after a reconnect the first offload that ends
  empty can log `CLEAR -> WITHHELD_UNKNOWN_CAUSE` again. One line per connection is the bar, not one per day.
- 5/MG `PROBABLY_WITHHELD` and its notice copy are covered by unit tests only (`DataWithheldDetectorTest`,
  `DataWithheldSingleResolverTest`).

**Acceptance:** every row PASS, or logged with a Test Centre bundle and an issue.
