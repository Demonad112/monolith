#!/usr/bin/env python3
"""Exercise verify.sh's exit status with controlled Gradle and JUnit fixtures."""
import os
from pathlib import Path
import shutil
import subprocess
import tempfile
import unittest


VERIFIER = Path(__file__).with_name("verify.sh")


class VerifyExitStatusTest(unittest.TestCase):
    def check(self, gradle_status, results, expected, gradle_log=""):
        with tempfile.TemporaryDirectory(prefix="monolith-verify-test-") as directory:
            root = Path(directory)
            for path in ("tools", "ci", "sdk/platforms", "android"):
                (root / path).mkdir(parents=True)
            shutil.copyfile(VERIFIER, root / "tools/verify.sh")
            for gate in ("check-design-tokens", "check-vocabulary", "check-permissions"):
                (root / f"ci/{gate}.sh").write_text("exit 0\n")
            wrapper = root / "android/gradlew"
            report = ""
            if results is not None:
                report = f"""mkdir -p app/build/test-results/testFullDebugUnitTest
cat >app/build/test-results/testFullDebugUnitTest/TEST.xml <<'XML'
<testsuite>{results}</testsuite>
XML
"""
            wrapper.write_text(f"""#!/usr/bin/env bash
{report}
cat <<'LOG'
{gradle_log}
LOG
exit {gradle_status}
""")
            wrapper.chmod(0o755)

            result = subprocess.run(
                ["bash", str(root / "tools/verify.sh")],
                env={**os.environ, "ANDROID_HOME": str(root / "sdk"), "TMPDIR": directory},
                capture_output=True, text=True, check=False,
            )
            self.assertEqual(expected, result.returncode, result.stdout + result.stderr)

    def test_success_with_executed_and_skipped_tests(self):
        self.check(0, '<testcase name="ok"/><testcase name="skip"><skipped/></testcase>', 0)

    def test_assembly_failure_cannot_be_hidden_by_test_failure(self):
        self.check(
            1,
            '<testcase classname="com.noop.ui.StrapLogArchiveTest" name="archive">'
            '<failure message="Expected data to reach disk"/></testcase>',
            1,
            "There were failing tests.\nExecution failed for task ':app:packageFullDebug'.",
        )

    def test_assertion_containing_429_is_a_failure(self):
        self.check(1, '<testcase><failure message="Expected 429, got 428"/></testcase>',
                   1, "There were failing tests.")

    def test_archive_assertion_is_a_failure(self):
        self.check(1, '<testcase classname="com.noop.ui.StrapLogArchiveTest">'
                   '<failure message="Missing archived data"/></testcase>',
                   1, "There were failing tests.")

    def test_failing_reports_are_rejected_even_when_gradle_exits_zero(self):
        self.check(0, '<testcase><failure message="assertion failed"/></testcase>', 1)

    def test_missing_or_skipped_only_reports_are_rejected(self):
        for results in (None, '<testcase><skipped/></testcase>'):
            with self.subTest(results=results):
                self.check(0, results, 1)


if __name__ == "__main__":
    unittest.main()
