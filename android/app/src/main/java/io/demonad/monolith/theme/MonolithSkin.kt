package io.demonad.monolith.theme

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.noop.ui.NoopPrefs

/**
 * How MONOLITH screens colour DATA.
 *
 * - [HYBRID] (Hybrid Tactical, default): legible tints for sleep stages and states, green for optimal,
 *   amber for caution, crimson for threshold breaches.
 * - [STRICT] (Strict Obsidian): silver steps only; crimson is the single colour left, kept for breaches.
 */
enum class PaletteMode { HYBRID, STRICT }

/**
 * The MONOLITH skin: palette mode, data tints and the shell switch. Snapshot-backed so a Settings change
 * recomposes without a relaunch. Every colour comes from [ObsidianPalette]; nothing here is a literal.
 */
object MonolithSkin {
    private const val KEY_MODE = "monolith.paletteMode"
    private const val KEY_SHELL = "monolith.shell.enabled"
    private const val KEY_SPLASH = "monolith.splash.enabled"

    var mode by mutableStateOf(PaletteMode.HYBRID)
        internal set

    /** True: the MONOLITH five-tab shell (Today · Sleep · Vitals · Live · Coach). False: upstream's bar. */
    var shellEnabled by mutableStateOf(true)
        private set

    /** Show the brand lockup for a moment on cold start. */
    var splashEnabled by mutableStateOf(true)
        private set

    fun load(ctx: Context) {
        val p = NoopPrefs.of(ctx.applicationContext)
        mode = runCatching { PaletteMode.valueOf(p.getString(KEY_MODE, null) ?: "") }.getOrDefault(PaletteMode.HYBRID)
        shellEnabled = p.getBoolean(KEY_SHELL, true)
        splashEnabled = p.getBoolean(KEY_SPLASH, true)
    }

    fun setMode(ctx: Context, value: PaletteMode) {
        mode = value
        NoopPrefs.of(ctx.applicationContext).edit().putString(KEY_MODE, value.name).apply()
    }

    fun setShellEnabled(ctx: Context, value: Boolean) {
        shellEnabled = value
        NoopPrefs.of(ctx.applicationContext).edit().putBoolean(KEY_SHELL, value).apply()
    }

    fun setSplashEnabled(ctx: Context, value: Boolean) {
        splashEnabled = value
        NoopPrefs.of(ctx.applicationContext).edit().putBoolean(KEY_SPLASH, value).apply()
    }

    private val strict get() = mode == PaletteMode.STRICT

    // Data tints (prototype: --optimal-tint, --warn-tint, --rem-tint, --deep-tint, --light-tint).
    val optimal: Color get() = if (strict) ObsidianPalette.silver else ObsidianPalette.optimal
    val warn: Color get() = if (strict) ObsidianPalette.ash else ObsidianPalette.warn
    val critical: Color get() = ObsidianPalette.crimsonHover
    val stageDeep: Color get() = if (strict) ObsidianPalette.bone else ObsidianPalette.silver
    val stageRem: Color get() = if (strict) ObsidianPalette.ash else ObsidianPalette.remTint
    val stageLight: Color get() = if (strict) ObsidianPalette.lightStrict else ObsidianPalette.slate
    val stageAwake: Color get() = ObsidianPalette.crimsonHover

    /** HR zone 1..5 fills, cool to hot. Zone 5 is always crimson. */
    fun zone(z: Int): Color = when (z.coerceIn(1, 5)) {
        1 -> ObsidianPalette.slate
        2 -> ObsidianPalette.silver
        3 -> warn
        4 -> if (strict) ObsidianPalette.bone else ObsidianPalette.zone4
        else -> ObsidianPalette.crimsonHover
    }

    /** Readiness ring tint by score band, matching upstream's state words. */
    fun readinessTint(score: Double): Color = when {
        score >= 70 -> optimal
        score >= 50 -> warn
        else -> critical
    }

    // Surfaces
    val plateBrush: Brush get() = Brush.linearGradient(
        0f to ObsidianPalette.plateTop, 0.52f to ObsidianPalette.plateMid, 1f to ObsidianPalette.plateFloor,
    )
    val crimsonPlateBrush: Brush get() = Brush.linearGradient(
        0f to ObsidianPalette.crimsonPlateTop, 0.6f to ObsidianPalette.crimsonPlateFloor, 1f to ObsidianPalette.plateFloor,
    )
    val buttonBrush: Brush get() = Brush.verticalGradient(listOf(ObsidianPalette.buttonTop, ObsidianPalette.buttonFloor))
    val ctaBrush: Brush get() = Brush.verticalGradient(listOf(ObsidianPalette.crimson, ObsidianPalette.oxblood))
    val barBrush: Brush get() = Brush.verticalGradient(listOf(ObsidianPalette.plateMid, ObsidianPalette.void))
    val thresholdBrush: Brush get() = Brush.horizontalGradient(
        0f to Color.Transparent, 0.25f to ObsidianPalette.crimson, 0.5f to ObsidianPalette.crimsonHover,
        0.75f to ObsidianPalette.crimson, 1f to Color.Transparent,
    )
}

/** MONOLITH text roles. Display = Chakra Petch caps; readouts = JetBrains Mono. */
object MonolithText {
    val kicker = TextStyle(fontFamily = MonolithType.numeric, fontSize = 9.5.sp, letterSpacing = 0.12.em, fontWeight = FontWeight.Medium)
    val cardTitle = TextStyle(fontFamily = MonolithType.display, fontSize = 13.sp, letterSpacing = 0.08.em, fontWeight = FontWeight.Bold)
    val pillarName = TextStyle(fontFamily = MonolithType.display, fontSize = 10.5.sp, letterSpacing = 0.1.em, fontWeight = FontWeight.Bold)
    val button = TextStyle(fontFamily = MonolithType.display, fontSize = 11.sp, letterSpacing = 0.06.em, fontWeight = FontWeight.SemiBold)
    val tab = TextStyle(fontFamily = MonolithType.display, fontSize = 9.5.sp, letterSpacing = 0.08.em, fontWeight = FontWeight.SemiBold)
    val wordmark = TextStyle(fontFamily = MonolithType.display, fontSize = 14.sp, letterSpacing = 0.12.em, fontWeight = FontWeight.Bold)
    val mono = TextStyle(fontFamily = MonolithType.numeric, fontSize = 10.sp, fontWeight = FontWeight.Normal)
    val monoSmall = TextStyle(fontFamily = MonolithType.numeric, fontSize = 9.sp, fontWeight = FontWeight.Normal)
    val readoutSmall = TextStyle(fontFamily = MonolithType.numeric, fontSize = 15.sp, fontWeight = FontWeight.Bold)
    val readout = TextStyle(fontFamily = MonolithType.numeric, fontSize = 20.sp, fontWeight = FontWeight.Bold)
    val readoutLarge = TextStyle(fontFamily = MonolithType.numeric, fontSize = 30.sp, fontWeight = FontWeight.Bold)
    val body = TextStyle(fontSize = 12.sp, lineHeight = 18.sp)
}
