#!/usr/bin/env bash
# Builds the upstream patch for a MONOLITH sync (UPSTREAM.md, "Sync procedure"). Does not touch the working
# tree unless --apply is given. Usage: tools/sync-upstream.sh [--apply] [<new-sha>|<ref>]   (default: main)
set -euo pipefail

UPSTREAM_URL="https://github.com/ryanbr/noop"
EXCLUDES=(':!.github' ':!marketing' ':!README.md')

apply=0
if [[ "${1:-}" == "--apply" ]]; then apply=1; shift; fi
target="${1:-main}"

root="$(git rev-parse --show-toplevel)"
pinned="$(grep -m1 -oE 'Pinned commit \| `[0-9a-f]{7,40}`' "$root/UPSTREAM.md" | grep -oE '[0-9a-f]{7,40}')"
[[ -n "$pinned" ]] || { echo "cannot read pinned commit from UPSTREAM.md" >&2; exit 1; }

work="$(mktemp -d)"
trap 'rm -rf "$work"' EXIT
echo "pinned=$pinned target=$target"
git clone --quiet --filter=blob:none --no-checkout "$UPSTREAM_URL" "$work/up"
cd "$work/up"
git fetch --quiet origin "$target" 2>/dev/null || true
new="$(git rev-parse --verify "origin/$target^{commit}" 2>/dev/null || git rev-parse --verify "$target^{commit}")"
git cat-file -e "$pinned^{commit}" 2>/dev/null || git fetch --quiet --unshallow origin 2>/dev/null || true
git cat-file -e "$pinned^{commit}" || { echo "pinned commit $pinned not found upstream" >&2; exit 1; }

echo "new=$new"
git log --format='%h %ci %s' "$pinned..$new" | tee "$work/log.txt"
if [[ ! -s "$work/log.txt" ]]; then echo "upstream has nothing after $pinned"; exit 0; fi

git diff "$pinned" "$new" -- . "${EXCLUDES[@]}" > "$work/up.patch"
out="$root/up.patch"; cp "$work/up.patch" "$out"
echo "patch: $out ($(wc -l < "$out") lines)  [not committed; delete after use]"
if (( apply )); then
  cd "$root" && git apply --3way "$out"
  echo "applied. Next: resolve conflicts, bump the pinned commit in UPSTREAM.md, run python3 ci/monolith_vocab.py --write, run CI, redo the Phase 6 checklist for any BLE change."
fi
