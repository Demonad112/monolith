# Parity policy

Source: `UPSTREAM.md` (what MONOLITH ships) and `AGENTS.md` (the upstream parity contract).

1. **MONOLITH ships Android only.** There is no MONOLITH iOS or macOS app.
2. **`io.demonad.monolith.*` is Android-only with no Swift twin.** The upstream rule "change the twin in the
   same PR" does not apply to code that exists only in MONOLITH. Such code must not write stored values that
   cross the `.noopbak` boundary, and must not add keys to the `.noopbak` whitelist.
3. **Swift stays in the tree as a test oracle** (`Strand/`, `Packages/`, `Tools/`): `DecoderOracleTest`,
   `SchemaOracleTest`, `GermanLocalizationTest` and the source-guard tests read it. Do not delete it.
4. **Edits to `com.noop.analytics` or `com.noop.protocol`** must do one of:
   - update the Swift twin in the same PR (as row 8 did for `ReadinessEngine`), with an oracle literal; or
   - record an explicit exemption in the `UPSTREAM.md` row: "Android-only, no twin", plus why.
5. **Default output stays byte-identical.** An upstream hook is additive: new parameters default to the old
   behaviour, and a test pins that. Scoring changes sit behind a `monolith.lab.*` toggle, default off.
6. **Every edit to an upstream path gets a row in `UPSTREAM.md` in the same PR.**
