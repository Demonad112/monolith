#!/usr/bin/env bash
# MONOLITH §7 verification with failure triage. Runs the Gradle build + unit tests and the three CI gates,
# then sorts test failures into KNOWN local-only noise (see docs/monolith/STATE.md §Gotchas) and REAL ones.
# Exit 0 only when the build, the gates, and every non-noise test pass.
#
#   tools/verify.sh              full §7 (cold: --no-build-cache --rerun-tasks)
#   tools/verify.sh --warm       reuse Gradle's up-to-date checks (same branch, no switch since last run)
#   tools/verify.sh --tests 'io.demonad.monolith.*'   unit tests matching a filter (implies --warm, skips assemble)
#
# Known noise, matched per failing testcase:
#   - Robolectric fetching android-all(-instrumented) from Maven Central and getting HTTP 429 / timeouts
#   - StrapLogArchiveTest permission cases (the cloud container runs as root, so chmod-denied paths are writable)
set -uo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
MODE=cold
FILTER=""
while [ $# -gt 0 ]; do
  case "$1" in
    --warm) MODE=warm ;;
    --tests) MODE=filter; FILTER="$2"; shift ;;
    -h|--help) sed -n 2,13p "$0"; exit 0 ;;
    *) echo "unknown arg: $1" >&2; exit 2 ;;
  esac
  shift
done

[ -n "${ANDROID_HOME:-}" ] && [ -d "$ANDROID_HOME/platforms" ] || {
  echo "ANDROID_HOME missing or empty: the cloud environment's setup script provides the SDK; stop and report." >&2
  exit 3
}

LOG="${TMPDIR:-/tmp}/monolith-verify.log"
RESULTS="$ROOT/android/app/build/test-results/testFullDebugUnitTest"
cd "$ROOT/android" || exit 3
rm -rf "$RESULTS"

case "$MODE" in
  cold)   ARGS=(--no-build-cache --rerun-tasks --continue assembleFullDebug testFullDebugUnitTest) ;;
  warm)   ARGS=(--continue assembleFullDebug testFullDebugUnitTest) ;;
  filter) ARGS=(--continue testFullDebugUnitTest --tests "$FILTER") ;;
esac

echo "gradle ${ARGS[*]}  (log: $LOG)"
start=$(date +%s)
./gradlew "${ARGS[@]}" >"$LOG" 2>&1
gradle_rc=$?
echo "gradle exit $gradle_rc in $(( $(date +%s) - start ))s"

# A non-test Gradle failure (compile, KSP, resources) is always real.
if [ $gradle_rc -ne 0 ] && ! grep -q "There were failing tests\|tests completed, .* failed" "$LOG"; then
  echo "BUILD FAILED (not a test failure):"
  grep -n -A12 "What went wrong" "$LOG" | head -40
  grep -n "^e: " "$LOG" | head -20
  exit 1
fi

python3 - "$RESULTS" <<'PY'
import glob, os, re, sys, xml.etree.ElementTree as ET
res = sys.argv[1]
NOISE = [
    (re.compile(r"429|Too Many Requests|Failed to fetch maven artifact|android-all(-instrumented)?.*(download|fetch|resolve)|"
                r"Unable to resolve artifact.*android-all|SocketTimeoutException|Connection reset", re.I | re.S), "robolectric-fetch"),
]
STRAPLOG = "StrapLogArchiveTest"
total = fail = skip = 0
known, real = [], []
for f in glob.glob(os.path.join(res, "*.xml")):
    root = ET.parse(f).getroot()
    for tc in root.iter("testcase"):
        total += 1
        if tc.find("skipped") is not None:
            skip += 1
            continue
        bad = tc.find("failure")
        if bad is None:
            bad = tc.find("error")
        if bad is None:
            continue
        fail += 1
        name = f"{tc.get('classname')}.{tc.get('name')}"
        text = (bad.get("message") or "") + "\n" + (bad.text or "")
        why = next((tag for rx, tag in NOISE if rx.search(text)), None)
        if why is None and STRAPLOG in (tc.get("classname") or ""):
            why = "root-container"
        first = text.strip().splitlines()[0][:200] if text.strip() else "?"
        (known if why else real).append((name, why or first))
print(f"tests {total}, failed {fail} (known noise {len(known)}, real {len(real)}), skipped {skip}")
for n, w in known:
    print(f"  noise [{w}] {n}")
for n, w in real:
    print(f"  REAL {n}\n       {w}")
if total == 0:
    print("no test results found"); sys.exit(1)
sys.exit(1 if real else 0)
PY
tests_rc=$?

gates_rc=0
if [ "$MODE" != filter ]; then
  cd "$ROOT" || exit 3
  for g in check-design-tokens check-vocabulary check-permissions; do
    if bash "ci/$g.sh" >/dev/null 2>&1; then echo "gate $g: ok"; else echo "gate $g: FAIL (run: bash ci/$g.sh)"; gates_rc=1; fi
  done
fi

[ $tests_rc -eq 0 ] && [ $gates_rc -eq 0 ] && { echo "VERIFY: PASS"; exit 0; }
echo "VERIFY: FAIL"; exit 1
