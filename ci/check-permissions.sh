#!/usr/bin/env bash
# Permission allowlist gate. Diffs the permissions in the merged fullDebug manifest (app + every
# library) against ci/permissions.allow. Any added or removed permission fails the build until the
# allowlist is updated in the same PR, so permission creep is always a reviewed change.
#
# Usage: ci/check-permissions.sh            (after ./gradlew assembleFullDebug or processFullDebugManifest)
#        ci/check-permissions.sh --print    (print the current set, to seed or update the allowlist)
set -euo pipefail
root="$(cd "$(dirname "$0")/.." && pwd)"
allow="$root/ci/permissions.allow"

# AGP's intermediate layout differs between versions, so locate the file instead of hardcoding it.
manifest="$(find "$root/android/app/build/intermediates" -path '*merged_manifest*' -path '*fullDebug*' \
  -name AndroidManifest.xml 2>/dev/null | LC_ALL=C sort | head -n1)"
if [[ -z "$manifest" ]]; then
  echo "::error::merged fullDebug manifest not found; run ./gradlew assembleFullDebug first" >&2
  exit 2
fi

# Parse the XML: a grep misses <uses-permission> elements that span lines. The app's own
# package-prefixed permissions (e.g. DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION) are normalised to
# ${applicationId} so the list holds across debug/release id suffixes.
current="$(python3 - "$manifest" <<'PY'
import sys, xml.etree.ElementTree as ET
A = "{http://schemas.android.com/apk/res/android}"
root = ET.parse(sys.argv[1]).getroot()
pkg = root.get("package", "")
names = set()
for tag in ("uses-permission", "uses-permission-sdk-23"):
    for el in root.iter(tag):
        n = el.get(A + "name")
        if not n:
            continue
        if pkg and n.startswith(pkg + "."):
            n = "${applicationId}" + n[len(pkg):]
        names.add(n)
print("\n".join(sorted(names)))
PY
)"
if [[ -z "$current" ]]; then
  echo "::error::no <uses-permission> found in $manifest; refusing to pass an empty set" >&2
  exit 2
fi

if [[ "${1:-}" == "--print" ]]; then
  printf '%s\n' "$current"
  exit 0
fi

expected="$(grep -vE '^\s*(#|$)' "$allow" | sed -E 's/\s+$//' | LC_ALL=C sort -u)"

if diff -u <(printf '%s\n' "$expected") <(printf '%s\n' "$current") > /tmp/permissions.diff; then
  echo "Permission allowlist OK: $(printf '%s\n' "$current" | wc -l) permissions match ci/permissions.allow"
  echo "Manifest: ${manifest#$root/}"
else
  echo "::error::Merged manifest permissions differ from ci/permissions.allow (- allowlist, + manifest):" >&2
  cat /tmp/permissions.diff >&2
  exit 1
fi
