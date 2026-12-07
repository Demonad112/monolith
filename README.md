# MONOLITH

A personal, offline-first WHOOP 4.0 / 5.0 / MG companion for Android, built on
[NOOP](https://github.com/ryanbr/noop) 12.1. MONOLITH adds its own identity on top of NOOP:
the Obsidian OLED theme, its own vocabulary (Readiness, Systemic Load, Restoration, Drift Audit,
Protocol Log), and formula-trace drawers.

**Status: Phase 0 of the [v2 plan](docs/monolith/MONOLITH_V2_PLAN.md).** The tree is an
unmodified import of upstream NOOP at the commit pinned in [UPSTREAM.md](UPSTREAM.md). It
builds and behaves exactly like NOOP 12.1 (same `applicationId`, so it replaces NOOP if
installed over it). MONOLITH branding starts in Phase 1.

## Build

```bash
cd android
./gradlew assembleFullDebug testFullDebugUnitTest
```

JDK 17+, Android SDK platform 35. Output: `android/app/build/outputs/apk/full/debug/`.
Upstream build notes are in [android/README.md](android/README.md).

## License

PolyForm Noncommercial 1.0.0, see [LICENSE](LICENSE) and [NOTICE](NOTICE). Personal use only.
The Edge-derived MONOLITH v1 code is preserved at tag `legacy-edge-final`.
