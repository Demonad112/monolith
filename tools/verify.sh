#!/usr/bin/env bash
# MONOLITH §7 verification. Runs the Gradle build, unit tests and CI gates.
# Exit 0 only when Gradle succeeds, the tests report no failures, and the gates pass.
#
#   tools/verify.sh              full §7 (cold: --no-build-cache --rerun-tasks)
#   tools/verify.sh --warm       reuse Gradle's up-to-date checks (same branch, no switch since last run)
#   tools/verify.sh --tests 'io.demonad.monolith.*'   unit tests matching a filter (implies --warm, skips assemble)

set -uo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
MODE=cold
FILTER=""
while [ $# -gt 0 ]; do
  case "$1" in
    --warm) MODE=warm ;;
    --tests) MODE=filter; FILTER="$2"; shift ;;
    -h|--help) sed -n '2,7p' "$0"; exit 0 ;;
    *) echo "unknown arg: $1" >&2; exit 2 ;;
  esac
  shift
done

[ -n "${ANDROID_HOME:-}" ] && [ -d "$ANDROID_HOME/platforms" ] || {
  echo "ANDROID_HOME missing or empty: the cloud environment's setup script provides the SDK; stop and report." >&2
  exit 3
}

LOG="$(mktemp "${TMPDIR:-/tmp}/monolith-verify.XXXXXX.log")" || exit 3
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

if [ "$gradle_rc" -ne 0 ]; then
  echo "Gradle failed (full log: $LOG)"
  grep -n -A8 'What went wrong' "$LOG" | head -40
fi

python3 - "$RESULTS" <<'PY'
import glob, os, sys, xml.etree.ElementTree as ET
res = sys.argv[1]
total = skip = 0
failures = []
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
        name = f"{tc.get('classname')}.{tc.get('name')}"
        detail = bad.get("message") or bad.text or "failure without details"
        failures.append((name, detail.strip().splitlines()[0][:200] if detail.strip() else ""))
print(f"tests {total}, failed {len(failures)}, skipped {skip}")
for name, detail in failures:
    print(f"  FAILED {name}\n         {detail}")
if total == 0 or total == skip:
    print("no executed tests found"); sys.exit(1)
sys.exit(1 if failures else 0)
PY
tests_rc=$?

gates_rc=0
if [ "$MODE" != filter ]; then
  cd "$ROOT" || exit 3
  for g in check-design-tokens check-vocabulary check-permissions; do
    if bash "ci/$g.sh" >/dev/null 2>&1; then echo "gate $g: ok"; else echo "gate $g: FAIL (run: bash ci/$g.sh)"; gates_rc=1; fi
  done
fi

[ "$gradle_rc" -eq 0 ] && [ "$tests_rc" -eq 0 ] && [ $gates_rc -eq 0 ] && { echo "VERIFY: PASS"; exit 0; }
echo "VERIFY: FAIL"; exit 1
