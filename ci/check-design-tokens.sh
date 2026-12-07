#!/usr/bin/env bash
# Design-token gate for MONOLITH's own layer (android/app/src/main/java/io/demonad/monolith/).
# Upstream's rule is "design system is law": UI reads Palette / NoopType / Metrics, never literals.
# Colour literals may live only in io/demonad/monolith/theme/, the token definitions themselves.
# Upstream files are not scanned: they are synced as-is, and their own tokens are upstream's concern.
#
# Usage: ci/check-design-tokens.sh   (from anywhere; no build needed)
set -euo pipefail
root="$(cd "$(dirname "$0")/.." && pwd)"
layer="$root/android/app/src/main/java/io/demonad/monolith"

# Color(0x…), Color(red=…), Color.Red/White/…, and android.graphics.Color.parseColor.
pattern='Color\(\s*(0x|red\s*=|[0-9])|Color\.(Red|Green|Blue|White|Black|Gray|DarkGray|LightGray|Yellow|Cyan|Magenta)\b|parseColor\('

hits="$(grep -rnE "$pattern" "$layer" --include='*.kt' | grep -v "^$layer/theme/" || true)"
if [[ -n "$hits" ]]; then
  echo "::error::Hardcoded colours outside io/demonad/monolith/theme/. Use Palette.* or add a token:" >&2
  echo "$hits" | sed "s|^$root/||" >&2
  exit 1
fi
echo "Design tokens: no hardcoded colours in the MONOLITH layer outside theme/."
