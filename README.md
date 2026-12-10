# MONOLITH

A personal, offline-first WHOOP 4.0 / 5.0 / MG companion for Android, built on
[NOOP](https://github.com/ryanbr/noop) 12.1. MONOLITH adds its own identity on top of NOOP:
the Obsidian OLED theme, its own vocabulary (Readiness, Systemic Load, Restoration, Drift Audit,
Protocol Log), and formula-trace drawers.

**Status:** v2 Phases 0 to 5 and the five-tab shell are merged. Phase A (hygiene, data-withheld detector) is merged and the
Phase 6 hardware run passed on a WHOOP 4.0 ([results](docs/monolith/PHASE6_RESULTS_4.0.md); 5/MG untested). The tree is upstream NOOP at the commit pinned
in [UPSTREAM.md](UPSTREAM.md) plus MONOLITH code under `io/demonad/monolith/` and a short, tracked list of
upstream-path edits. Current handoff: [docs/monolith/HANDOFF.md](docs/monolith/HANDOFF.md).

## Build

```bash
cd android
./gradlew assembleFullDebug testFullDebugUnitTest
```

JDK 17+, Android SDK platform 35. Output: `android/app/build/outputs/apk/full/debug/`.
Upstream build notes are in [android/README.md](android/README.md).

## License

PolyForm Noncommercial 1.0.0, see [LICENSE](LICENSE) and [NOTICE](NOTICE). Personal use only.
The Edge-derived MONOLITH v1 code is the legacy history ending at commit `80b8a80`. The tag `legacy-edge-final` is meant to point there but has not been pushed yet (see the handoff).
