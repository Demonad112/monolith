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
    val void = Color(0xFF050505)
    val basalt = Color(0xFF111111)
    val border = Color(0xFF222222)
    val crimson = Color(0xFFDC2626)
    val bone = Color(0xFFF5F5F0)
    val slate = Color(0xFF71717A)

    // Derived steps between the six named colours. Kept here so no screen invents its own.
    val plate = Color(0xFF0A0A0A)        // between void and basalt: insets, card gradient floor
    val borderStrong = Color(0xFF2E2E2E)
    val ash = Color(0xFFA1A1AA)          // secondary text, between bone and slate
    val crimsonHover = Color(0xFFEF4444)
    val crimsonLight = Color(0xFFF87171)
    val oxblood = Color(0xFF991B1B)
    val crimsonMuted = Color(0xFF2A0A0A)
    val crimsonGlow = Color(0xFF1A0505)
    /** Crimson for the light (paper) scheme: #DC2626 is too bright for body links on white. */
    val crimsonInk = Color(0xFFB91C1C)
    val crimsonInkHover = Color(0xFFDC2626)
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
