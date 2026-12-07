package io.demonad.monolith.theme

import androidx.compose.ui.graphics.Color
import com.noop.ui.AccentColor
import com.noop.ui.AccentPrefs
import com.noop.ui.DarkTokens
import com.noop.ui.LightTokens
import com.noop.ui.PaletteTokens

/**
 * MONOLITH Obsidian: an OLED surface set on top of upstream's token system.
 *
 * Obsidian replaces the CHROME (surfaces, hairlines, text, accent, brand ramps) and keeps upstream's
 * DATA colours (recovery, strain, sleep stages, HR zones, status, domain worlds) from [DarkTokens], so a
 * readiness of 30 is still red and a zone 5 is still hot. Every colour here is a token: screens keep
 * reading `Palette.*` and nothing at a call site changes.
 *
 * Obsidian surfaces follow the [AccentColor.OBSIDIAN] chrome accent. Picking Mint, WHOOP Blue or Custom
 * in Settings returns to upstream's surfaces, so the Theme preset picker needs no extra stored value.
 */
object ObsidianPalette {
    // MONOLITH hardware palette (2026-12-07 prototype): pure obsidian, machined silver, gunmetal steel,
    // brushed titanium and peak crimson. Names are kept from Phase 3 so call sites do not move.
    val void = Color(0xFF000000)         // pure obsidian (OLED off)
    val basalt = Color(0xFF0D0F12)       // elevated slate: raised surfaces, sheets
    val border = Color(0xFF23282E)       // gunmetal steel hairline
    val crimson = Color(0xFFE10600)      // peak crimson
    val bone = Color(0xFFF4F7FA)         // bright silver: primary text, readouts
    val slate = Color(0xFF5C646E)        // brushed titanium: tertiary text, inactive tabs

    // Derived steps. Kept here so no screen invents its own.
    val plate = Color(0xFF090B0E)        // insets, card gradient floor
    val borderStrong = Color(0xFF2F353D) // gunmetal highlight: plate rims, pressed edges
    val ash = Color(0xFF8A939E)          // muted silver: secondary text, kickers
    val silver = Color(0xFFDCE2E8)       // machined silver: body text, neutral data fill
    val crimsonHover = Color(0xFFFF2A24) // crimson glow: traces, active indicators
    val crimsonLight = Color(0xFFFF4A44)
    val oxblood = Color(0xFF9E0400)      // crimson CTA gradient floor
    val crimsonMuted = Color(0xFF1B1214) // crimson-tinted plate (logged / active)
    val crimsonGlow = Color(0xFF120809)
    /** Crimson for the light (paper) scheme: the dark-scheme crimson is too bright for body links on white. */
    val crimsonInk = Color(0xFFB91C1C)
    val crimsonInkHover = Color(0xFFDC2626)

    // Plate gradients (the logo's bevels): top-lit steel fading to the floor.
    val plateTop = Color(0xFF15191E)
    val plateMid = Color(0xFF0D0F12)
    val plateFloor = Color(0xFF090B0D)
    val crimsonPlateTop = Color(0xFF1A1214)
    val crimsonPlateFloor = Color(0xFF0E0B0C)
    val buttonTop = Color(0xFF1E2228)
    val buttonFloor = Color(0xFF111418)
    val track = Color(0xFF1E232A)        // ring and bar tracks

    // Hybrid Tactical data tints. Strict Obsidian swaps these for silver steps (see MonolithSkin).
    val optimal = Color(0xFF4ADE80)
    val warn = Color(0xFFE59A38)
    val remTint = Color(0xFF94A3B8)
    val zone4 = Color(0xFFD9483B)
    val lightStrict = Color(0xFF474F59)
}

val ObsidianTokens: PaletteTokens = DarkTokens.copy(
    surfaceBase = ObsidianPalette.void,
    surfaceRaised = ObsidianPalette.basalt,
    surfaceOverlay = ObsidianPalette.basalt,
    surfaceInset = ObsidianPalette.plate,
    hairline = ObsidianPalette.border,
    hairlineStrong = ObsidianPalette.borderStrong,
    textPrimary = ObsidianPalette.bone,
    textSecondary = ObsidianPalette.ash,
    textTertiary = ObsidianPalette.slate,
    glowAmbient = ObsidianPalette.crimsonGlow,
    accent = ObsidianPalette.crimson,
    accentHover = ObsidianPalette.crimsonHover,
    accentMuted = ObsidianPalette.crimsonMuted,
    focusRing = ObsidianPalette.crimson,
    scenicCenter = ObsidianPalette.plate,
    scenicEdge = ObsidianPalette.void,
    scenicStar = ObsidianPalette.slate,
    cardFillTop = ObsidianPalette.basalt,
    cardFillBottom = ObsidianPalette.plate,
    gold = ObsidianPalette.crimson,
    goldLight = ObsidianPalette.crimsonLight,
    goldDeep = ObsidianPalette.oxblood,
    goldDeepText = ObsidianPalette.bone,
    titaniumTop = ObsidianPalette.bone,
    titaniumMid = ObsidianPalette.ash,
    titaniumLow = ObsidianPalette.slate,
    titaniumDeep = ObsidianPalette.borderStrong,
    tipCore = ObsidianPalette.bone,
    heroFill = ObsidianPalette.basalt,
    heroBorder = ObsidianPalette.border,
)

/** The one place that decides which token set a scheme uses. Called by `NoopTheme` and anything that
 *  previews the dark scheme (onboarding swatches), so the two can't disagree. */
object MonolithTheme {
    val obsidianActive: Boolean get() = AccentPrefs.color == AccentColor.OBSIDIAN

    fun darkTokens(): PaletteTokens = if (obsidianActive) ObsidianTokens else DarkTokens

    fun tokens(dark: Boolean): PaletteTokens = if (dark) darkTokens() else LightTokens

    /** Chrome accent for [AccentColor.OBSIDIAN]: crimson on the void, a deeper crimson on paper. */
    fun accent(light: Boolean): Color = if (light) ObsidianPalette.crimsonInk else ObsidianPalette.crimson
    fun accentHover(light: Boolean): Color = if (light) ObsidianPalette.crimsonInkHover else ObsidianPalette.crimsonHover
    fun accentMuted(light: Boolean): Color =
        if (light) ObsidianPalette.crimsonInk.copy(alpha = 0.18f) else ObsidianPalette.crimsonMuted
}
