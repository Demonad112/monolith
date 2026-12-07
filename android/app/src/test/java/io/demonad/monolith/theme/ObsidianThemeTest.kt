package io.demonad.monolith.theme

import androidx.compose.ui.graphics.Color
import com.noop.ui.AccentColor
import com.noop.ui.AccentPrefs
import com.noop.ui.AppearanceMode
import com.noop.ui.AppearancePrefs
import com.noop.ui.ChartStyle
import com.noop.ui.ChartStylePrefs
import com.noop.ui.DarkTokens
import com.noop.ui.LightTokens
import com.noop.ui.NoopPrefs
import com.noop.ui.Palette
import com.noop.ui.ThemePreset
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class ObsidianThemeTest {
    private val context get() = RuntimeEnvironment.getApplication()
    private val originalTokens = Palette.active

    @Before
    fun freshInstall() {
        context.getSharedPreferences("noop_prefs", 0).edit().clear().commit()
        AccentPrefs.load(context)
        AppearancePrefs.load(context)
        ChartStylePrefs.load(context)
    }

    @After
    fun restore() {
        AccentPrefs.setColor(context, AccentColor.OBSIDIAN)
        Palette.active = originalTokens
    }

    @Test
    fun `a fresh install resolves to the Obsidian preset in dark mode`() {
        assertEquals(AccentColor.OBSIDIAN, AccentPrefs.color)
        assertEquals(AppearanceMode.DARK, AppearancePrefs.mode)
        val preset = ThemePreset.matching(
            AccentPrefs.color,
            ChartStylePrefs.style,
            NoopPrefs.showDayCycleBackground(context),
            NoopPrefs.cardOpacityPercent(context),
        )
        assertEquals(ThemePreset.OBSIDIAN, preset)
        assertSame(ThemePreset.OBSIDIAN, ThemePreset.selectable.first())
    }

    @Test
    fun `Obsidian surfaces carry the MONOLITH palette`() {
        val t = MonolithTheme.tokens(dark = true)
        assertSame(ObsidianTokens, t)
        assertEquals(Color(0xFF000000), t.surfaceBase)
        assertEquals(Color(0xFF0D0F12), t.surfaceRaised)
        assertEquals(Color(0xFF23282E), t.hairline)
        assertEquals(Color(0xFFE10600), t.accent)
        assertEquals(Color(0xFFF4F7FA), t.textPrimary)
        assertEquals(Color(0xFF5C646E), t.textTertiary)
    }

    @Test
    fun `Obsidian keeps upstream data colours`() {
        val o = ObsidianTokens
        val d = DarkTokens
        assertEquals(
            listOf(d.recovery000, d.recovery055, d.recovery100, d.strain100, d.sleepDeep, d.sleepREM,
                d.zone1, d.zone5, d.statusPositive, d.statusCritical, d.chargeColor, d.effortColor,
                d.restColor, d.stressColor),
            listOf(o.recovery000, o.recovery055, o.recovery100, o.strain100, o.sleepDeep, o.sleepREM,
                o.zone1, o.zone5, o.statusPositive, o.statusCritical, o.chargeColor, o.effortColor,
                o.restColor, o.stressColor),
        )
    }

    @Test
    fun `other accents return upstream surfaces and light stays paper`() {
        for (accent in AccentColor.entries.filter { it != AccentColor.OBSIDIAN }) {
            AccentPrefs.setColor(context, accent)
            assertSame("$accent", DarkTokens, MonolithTheme.tokens(dark = true))
        }
        AccentPrefs.setColor(context, AccentColor.OBSIDIAN)
        assertSame(LightTokens, MonolithTheme.tokens(dark = false))
    }

    @Test
    fun `Palette accent is crimson on the void and deeper crimson on paper`() {
        Palette.active = ObsidianTokens
        assertEquals(ObsidianPalette.crimson, Palette.accent)
        assertEquals(ObsidianPalette.crimson, Palette.focusRing)
        Palette.active = LightTokens
        assertEquals(ObsidianPalette.crimsonInk, Palette.accent)
    }

    @Test
    fun `unknown stored accent falls back to Obsidian`() {
        assertEquals(AccentColor.OBSIDIAN, AccentColor.fromStorage("not-a-colour"))
        assertEquals(ChartStyle.TITANIUM, ChartStyle.fromStorage(null))
    }
}
