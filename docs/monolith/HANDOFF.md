# MONOLITH v2: Handoff (2026-12-07)

Read with `docs/monolith/MONOLITH_V2_PLAN.md` (the approved plan) and `UPSTREAM.md`.

## Where things stand

| Item | State |
|---|---|
| Phase 0 import | Done. Branch `claude/admiring-turing-66ue7w`, draft PR **Demonad112/monolith#1**. |
| Upstream base | `ryanbr/noop` @ `2a1de76` (12.1.0 / versionCode 558). The tracked file list matches upstream `ls-tree`, minus `.github/`, `marketing/` and `README.md` (now `UPSTREAM_README.md`). |
| Source edits | None. `NOTICE` has an added MONOLITH section, which is the only upstream file changed. |
| `main` history | `main` (`869ea20`, `80b8a80`, legacy Edge work) is merged into the branch with `-s ours`. The legacy tree is superseded but kept in history. |
| Tag `legacy-edge-final` → `80b8a80` | **Not on GitHub.** The session proxy refuses tag pushes, and the GitHub MCP has no tag tool. Create it from a local clone: `git fetch origin main && git tag legacy-edge-final 80b8a80 && git push origin legacy-edge-final` |
| CI (`.github/workflows/android.yml`) | Build ✅, unit tests ✅ (all upstream tests pass), **Lint ❌**. Run 47723036031. |
| Merge | Not merged. The user has authorised merging PR #1 once CI is green. |

## The one open blocker: lint step fails on dependency locking

```
Execution failed for task ':app:generateFullDebugAndroidTestLintModel'.
> Could not resolve all files for configuration ':app:fullDebugAndroidTestRuntimeClasspath'.
   > Resolved 'org.jetbrains.kotlin:kotlin-stdlib-common:1.9.24' which is not part of the dependency lock state
```

**Cause:** upstream sets `dependencyLocking { lockAllConfigurations() }` (`android/app/build.gradle.kts:246`) but never runs lint in its own CI. As a result, `android/app/gradle.lockfile` has no lock state for the androidTest and lint configurations that `lintFullDebug` resolves. It is not a code problem. **Reproduced locally** with `./gradlew :app:generateFullDebugAndroidTestLintModel`, same error, so the fix can be verified before pushing.

**Fix (recommended):** regenerate the lock state for those configurations and commit only the lockfile:

1. `cd android && ./gradlew lintFullDebug --write-locks`
2. Check that `git diff app/gradle.lockfile` is **additions only**: new configuration names on existing coordinates, plus any new lint or androidTest coordinates. No version of an existing runtime dependency may change. If one does, stop and investigate.
3. Run `./gradlew lintFullDebug`. If lint now reports real issues in upstream code, add a baseline instead of editing source: set `lint { baseline = file("lint-baseline.xml") }` in `app/build.gradle.kts`, run `./gradlew updateLintBaselineFullDebug`, and commit both. Record `app/build.gradle.kts` as a MONOLITH-touched file in the `UPSTREAM.md` Phase table.
4. Push, wait for CI to pass, then merge PR #1 (merge commit, not squash, so the `-s ours` history to `80b8a80` survives).

**Fallback:** if the lockfile route gets messy, remove the `Lint` step from `android.yml`, which matches upstream CI exactly, and add lint back in Phase 1. State this on the PR.

## Local build environment notes (cloud container)

- No Android SDK is preinstalled. One was installed to the scratchpad (`commandlinetools`, `platforms;android-35`, `build-tools;34.0.0`). A new container needs it reinstalled, then `android/local.properties` with `sdk.dir=<path>` (that file is gitignored).
- JDK 21 is local and CI uses 17. Gradle 8.7 runs fine on 21. One local `:app:javaPreCompileFullDebug` failure was seen while an earlier Gradle run was killed mid-way, probably a stale lock; it did not recur. **CI on JDK 17 is the source of truth.**
- The first local Gradle run spends a long time downloading dependencies. Use `--console=plain` without `-q` so progress shows.

## After PR #1 merges: Phase 1 (from the plan), with concrete targets

| Step | Where |
|---|---|
| `applicationId "io.demonad.monolith"`, versionName `1.0.0`, app label MONOLITH, launcher icon | `android/app/build.gradle.kts:26-30` (keep `namespace = "com.noop"`), `res/values/strings.xml` app_name, `res/mipmap-*` |
| Repoint the update check to `Demonad112/monolith` releases | `android/app/src/main/java/com/noop/update/UpdateCheck.kt` (also `ryanbr/noop` refs in `ui/SettingsScreen.kt`, `ui/AppChangelog.kt`) |
| Remove the AltStore source | `altstore-source.json`, `Tools/update-altstore-source.sh` |
| Drop the `demo` flavor and DemoSeeder wiring | `build.gradle.kts:104-116`, `app/src/demo/`, `data/DemoSeeder.kt` callers: `data/WhoopRepository.kt`, `ui/MainActivity.kt`, `ingest/WhoopCsvImporter.kt` |
| CI permission allowlist gate | New `ci/permissions.allow`, plus a step that diffs the merged manifest for `fullDebug` (`app/build/intermediates/merged_manifest/fullDebug/.../AndroidManifest.xml`; locate it with `find`, don't hardcode the path) |
| Acceptance | MONOLITH and NOOP install side by side, and the merged permissions equal the allowlist. |

Then Phases 2–8 as written in the plan. Every MONOLITH edit to an upstream path gets a row in the `UPSTREAM.md` change table.

## Standing decisions (don't relitigate)

Network allowed; full haptics; Glance widgets, Health Connect, HR rebroadcast and GPS all in; WHOOP 4/5/MG plus standard HR straps only; PolyForm NC, personal use only; rebase on NOOP and rebrand; NOOP layout with the MONOLITH Obsidian skin. The Kotlin package stays `com.noop`. MONOLITH-only code goes in `io/demonad/monolith/`.
