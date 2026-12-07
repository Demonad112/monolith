#!/usr/bin/env bash
# Vocabulary gate (MONOLITH Phase 4). Fails when:
#  - android/app/src/full/res/values/monolith_vocab.xml no longer matches what ci/monolith_vocab.py
#    generates from upstream strings.xml (an upstream sync changed English strings: regenerate), or
#  - a NOOP term (Charge, Recovery, Effort, Strain, Journal, Health Monitor, NOOP) survives in the
#    merged English resources outside the protected phrases listed in the script.
# Needs python3 only; no build.
set -euo pipefail
exec python3 "$(cd "$(dirname "$0")" && pwd)/monolith_vocab.py" --check
