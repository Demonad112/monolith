# MONOLITH state (2026-12-11)

Repo `Demonad112/monolith`: Android-only fork of `ryanbr/noop`, pinned at upstream `2a1de76`. Hardware:
WHOOP 4.0 + Galaxy S23 Ultra only (5/MG paths are unit-tested only).

Spec: `docs/monolith/MONOLITH_NEXT_STEPS_PLAN.md`. Detail: `docs/monolith/HANDOFF.md` (Handoff 8 on top).

## Done

| Item | PR |
|---|---|
| A1 hygiene | #16 |
| A2 DataWithheldDetector | #17 |
| A3 v22 evidence | skipped (4.0 only) |
| A4 Phase 6 hardware run (PASS) | #18 |
| B0 MetricEnvelope | #19 |
| README fix | #20 (#15 closed, superseded) |
| B1 personal quiet load | #21 |
| B2 Lipponen RR + jitter gate | #22 |
| B4 stage evidence bounds | #23 |
| B3 causal smart-alarm detector | #24 |
| C1 alertness forecast (Shift-Work Mode) | #25 |
| C2 illness CUSUM (Drift Audit) | #26 |
| C3 PRSA deceleration capacity (Vitals) | #28 |
| C4 SRI + IS/IV/L5/M10 (Sleep tab) | #29 |
| C5 CVHR apnea screen (Lab, default off) | #30 |
| D1 percentile-of-you (Vitals) | this PR |

Local Android SDK verified 2026-12-11: §7 checks run in cloud sessions (cold build + tests 7m11s); see HANDOFF "Gotchas".

## Open, in order

1. D2 overreaching conjunction (load ratio x multi-night RHR). Non-causal wording.
2. Phase E, then the always-row (plan §5).

## Addy to-dos

- B3: 7 mornings with the causal alarm ON; compare detector vs legacy vs actual wake.
- B2: tune `JITTER_ACF1_FLOOR` (-0.40).
- Push tag `legacy-edge-final` -> `80b8a80` locally.

## Rules

New code in `io.demonad.monolith.*`, returns `MetricEnvelope`. Clean-room from papers, no AGPL code.
`com.noop.*` edits additive only, each with an `UPSTREAM.md` row. Upstream defaults byte-identical, pinned by
tests. Lab toggles default off. One PR per item, merge commits, §7 verification (CI `android.yml`).

## Resume prompt

```
Repo Demonad112/monolith. Read docs/monolith/STATE.md, then Handoff 8 in docs/monolith/HANDOFF.md and
§5/§7 of docs/monolith/MONOLITH_NEXT_STEPS_PLAN.md. Continue from the first open item (Phase D): engine in
io.demonad.monolith.analytics returning MetricEnvelope, its card, one PR per item, merge on green CI. Then E. Keep tokens low and replies terse.
```
