#!/usr/bin/env python3
"""MONOLITH vocabulary overlay generator and gate (Phase 4).

Upstream NOOP's English strings live in android/app/src/main/res/values/strings.xml and are synced
verbatim. MONOLITH renames its user-facing vocabulary by OVERRIDING those strings by name from the
`full` flavor source set (android/app/src/full/res/values/monolith_vocab.xml), which Android resource
merging prefers over `main`. Upstream's file is never edited, so a sync never conflicts on it.

The overlay is GENERATED from upstream's file by the rules below, so after an upstream sync the
overlay is regenerated rather than hand-merged:

    python3 ci/monolith_vocab.py --write     # regenerate the overlay
    python3 ci/monolith_vocab.py --check     # CI: overlay up to date + no banned terms left

Mapping (NOOP term -> MONOLITH term). NOOP already renamed WHOOP's Recovery / Strain / Sleep
performance to Charge / Effort / Rest, so those are what the strings actually say:

    Charge / Recovery        -> Readiness
    Effort / Strain          -> Systemic Load
    Rest (the sleep score)   -> Restoration
    Health Monitor / Illness -> Drift Audit
    Journal                  -> Protocol Log
    Backup (the feature)     -> The Vault
    NOOP (the app's name)    -> MONOLITH

Comparisons with WHOOP's own product terms ("WHOOP's Recovery %", "Day Strain") and physiological
terms ("heart-rate recovery", "rest interval", "resting HR") are protected and keep their wording.
Upstream's release notes (l10n_app_changelog_*) are upstream history and are left as written.
"""
from __future__ import annotations

import argparse
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
MAIN = ROOT / "android/app/src/main/res/values/strings.xml"
OVERLAY = ROOT / "android/app/src/full/res/values/monolith_vocab.xml"
FLAVOR_DIR = ROOT / "android/app/src/full/res/values"

# Upstream release notes: NOOP's own history, credits included. Not rewritten, not gated.
SKIP_KEY_PREFIXES = ("l10n_app_changelog_",)

# Keys whose term means something else in context (an interval's rest period, heart-rate recovery
# after exercise, a data-recovery tip). Left exactly as upstream wrote them.
SKIP_KEYS = {
    "l10n_intervals_screen_rest_b79e5f48",          # interval rest period
    "l10n_workouts_screen_recovery_trend_516",      # heart-rate recovery trend
}

# Phrases that keep their wording wherever they appear. Matched case-sensitively, before any rule.
PROTECTED = [
    r"WHOOP['’]s Recovery, Strain and Sleep",
    r"WHOOP['’]s Recovery(?: %)?",
    r"WHOOP['’]s Day Strain",
    r"Day-Strain",
    r"Day Strain",
    r"[Hh]eart[- ][Rr]ate [Rr]ecovery",
    r"recovery inhale",
    r"For recovery:",
    r"as recovery",
    r"bank the recovery",
    r"Rest HR",
    r"Charge it\b",
    r"Charge your\b",
    r"Charge before\b",
    r"the NOOP project",
    r"into NOOP on Android or Mac",
    r"[Bb]est[- ]effort",
    r"decode effort",
    r"high-intensity effort",
    r"effort zone",
    r"effort session",
]

# Ordered (pattern, replacement) rules, applied after protection. Case-sensitive on purpose:
# lower-case "charge" is battery charging and lower-case "rest" is ordinary English.
RULES: list[tuple[str, str]] = [
    # Feature names first, so the generic word rules below do not split them.
    (r"\bHealth Monitor\b", "Drift Audit"),
    (r"\bIllness early-warning\b", "Drift Audit early-warning"),
    (r"\bIllness heads-up\b", "Drift Audit heads-up"),
    (r"\bBackup &amp; Sync\b", "The Vault"),
    (r"\bBackup &amp; restore\b", "The Vault"),
    (r"\bBackup folder\b", "Vault folder"),
    (r"\bBackup time\b", "Vault backup time"),
    (r"\bLog journal\b", "Log protocol"),
    (r"\blog your journal\b", "log your protocol"),
    (r"\bLog today\\'s journal\b", "Log today\\'s protocol"),
    # Articles that change with the new noun.
    (r"\ban Effort\b", "a Systemic Load"),
    (r"\bAn Effort\b", "A Systemic Load"),
    # Scores.
    (r"\bCharge\b", "Readiness"),
    (r"\bRecovery\b", "Readiness"),
    (r"\brecovery\b", "readiness"),
    (r"\bEffort\b", "Systemic Load"),
    (r"\bStrain\b", "Systemic Load"),
    (r"\bstrain\b", "systemic load"),
    (r"\bRest\b", "Restoration"),
    (r"\bJournal\b", "Protocol Log"),
    (r"\bjournal\b", "protocol log"),
    (r"\bNOOP\b", "MONOLITH"),
]

# Upstream credit kept in the explainers (plan Phase 4: MONOLITH wording, upstream credits intact).
# Appended after translation, so the credit itself is never rewritten.
APPEND = {
    "l10n_how_noop_works_screen_noop_never_shows_you_a_number_d1db9958":
        " MONOLITH is built on NOOP by NoopApp (PolyForm Noncommercial 1.0.0). The methods described"
        " here are NOOP\\'s, unchanged; MONOLITH renames them and shows their working.",
    "scoring_guide_intro_body":
        " The three formulas are NOOP\\'s, by NoopApp. MONOLITH renames Charge, Effort and Rest to"
        " Readiness, Systemic Load and Restoration without changing the math.",
}

# The gate: these must not survive in the MERGED English resources outside protected phrases and
# skipped keys. Lower-case "effort" and "rest" are ordinary English and are not gated.
BANNED = re.compile(r"\b(Charge|Recovery|recovery|Effort|Strain|strain|Journal|journal|Health Monitor|NOOP)\b")

STRING_RE = re.compile(r'(<string name="([^"]+)"([^>]*)>)(.*?)(</string>)', re.S)


def parse_strings(text: str) -> dict[str, tuple[str, str, str]]:
    """name -> (attrs, body, full element). Only <string>; no plurals/arrays carry these terms."""
    return {m.group(2): (m.group(3), m.group(4), m.group(0)) for m in STRING_RE.finditer(text)}


def _mask(body: str) -> tuple[str, list[str]]:
    saved: list[str] = []

    def keep(m: re.Match) -> str:
        saved.append(m.group(0))
        return f"\x00{len(saved) - 1}\x00"

    for p in PROTECTED:
        body = re.sub(p, keep, body)
    return body, saved


def _unmask(body: str, saved: list[str]) -> str:
    return re.sub(r"\x00(\d+)\x00", lambda m: saved[int(m.group(1))], body)


def translate(name: str, body: str) -> str:
    if name in SKIP_KEYS or name.startswith(SKIP_KEY_PREFIXES):
        return body
    masked, saved = _mask(body)
    for pattern, repl in RULES:
        masked = re.sub(pattern, repl, masked)
    return _unmask(masked, saved) + APPEND.get(name, "")


def build_overlay(main_text: str) -> str:
    out = [
        '<?xml version="1.0" encoding="utf-8"?>',
        "<!-- GENERATED by ci/monolith_vocab.py from upstream res/values/strings.xml. Do not edit by hand:",
        "     change the rules in ci/monolith_vocab.py and regenerate with its write flag.",
        "     The `full` flavor source set overrides main by name, so upstream strings.xml stays untouched. -->",
        "<resources>",
    ]
    flavor_names = flavor_owned_names()
    for name, (attrs, body, _) in parse_strings(main_text).items():
        if name in flavor_names:
            continue  # another full-flavor file (e.g. app_name) already owns this key
        new = translate(name, body)
        if new != body:
            out.append(f'    <string name="{name}"{attrs}>{new}</string>')
    out.append("</resources>")
    return "\n".join(out) + "\n"


def flavor_owned_names() -> set[str]:
    names: set[str] = set()
    for f in sorted(FLAVOR_DIR.glob("*.xml")):
        if f.name == OVERLAY.name:
            continue
        names |= set(parse_strings(f.read_text(encoding="utf-8")))
    return names


def merged_strings() -> dict[str, str]:
    """English resources as the full variant sees them: main, then every full-flavor values file."""
    merged = {n: body for n, (_, body, _) in parse_strings(MAIN.read_text(encoding="utf-8")).items()}
    for f in sorted(FLAVOR_DIR.glob("*.xml")):
        merged.update({n: body for n, (_, body, _) in parse_strings(f.read_text(encoding="utf-8")).items()})
    return merged


def banned_hits(merged: dict[str, str]) -> list[str]:
    hits = []
    for name, body in merged.items():
        if name in SKIP_KEYS or name.startswith(SKIP_KEY_PREFIXES):
            continue
        if name in APPEND and body.endswith(APPEND[name]):
            body = body[: -len(APPEND[name])]
        masked, _ = _mask(body)
        for m in BANNED.finditer(masked):
            hits.append(f"{name}: '{m.group(0)}' in: {body[:120]}")
    return hits


def main() -> int:
    ap = argparse.ArgumentParser()
    g = ap.add_mutually_exclusive_group(required=True)
    g.add_argument("--write", action="store_true")
    g.add_argument("--check", action="store_true")
    args = ap.parse_args()

    expected = build_overlay(MAIN.read_text(encoding="utf-8"))
    if args.write:
        OVERLAY.write_text(expected, encoding="utf-8")
        n = expected.count("<string ")
        print(f"Wrote {OVERLAY.relative_to(ROOT)} ({n} overrides).")
        return 0

    ok = True
    import xml.dom.minidom
    try:
        xml.dom.minidom.parseString(expected.encode("utf-8"))
    except Exception as e:  # aapt rejects what a strict XML parser rejects ("--" in comments, etc.)
        print(f"::error::generated overlay is not well-formed XML: {e}", file=sys.stderr)
        ok = False
    current = OVERLAY.read_text(encoding="utf-8") if OVERLAY.exists() else ""
    if current != expected:
        print("::error::monolith_vocab.xml is stale against upstream strings.xml (an upstream sync or a "
              "rule change). Run: python3 ci/monolith_vocab.py --write", file=sys.stderr)
        ok = False
    hits = banned_hits(merged_strings())
    if hits:
        print("::error::NOOP vocabulary left in the merged English resources. Add a rule, a protected "
              "phrase, or a skip key in ci/monolith_vocab.py:", file=sys.stderr)
        for h in hits:
            print("  " + h, file=sys.stderr)
        ok = False
    if ok:
        print(f"Vocabulary: overlay current; no NOOP terms in {len(merged_strings())} merged English strings.")
    return 0 if ok else 1


if __name__ == "__main__":
    sys.exit(main())
