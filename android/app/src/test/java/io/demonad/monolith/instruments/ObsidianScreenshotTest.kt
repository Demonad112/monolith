package io.demonad.monolith.instruments

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import com.noop.data.DailyMetric
import com.noop.ui.AccentColor
import com.noop.ui.AccentPrefs
import com.noop.ui.AppearanceMode
import com.noop.ui.AppearancePrefs
import com.noop.ui.Metrics
import com.noop.ui.NoopCard
import com.noop.ui.NoopTheme
import com.noop.ui.NoopType
import com.noop.ui.Palette
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper
import java.io.File
import java.time.LocalDate
import kotlin.math.sin

/**
 * Renders MONOLITH instruments and core upstream components on Obsidian to PNGs for review. Opt-in
 * (MONOLITH_SCREENSHOTS=1) because it asserts nothing and writes files: run it locally with
 * `MONOLITH_SCREENSHOTS=1 ./gradlew testFullDebugUnitTest --tests '*ObsidianScreenshotTest'`.
 * Output: android/app/build/monolith-screenshots/.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w400dp-h1400dp-xhdpi")
class ObsidianScreenshotTest {

    private fun fixture(hrvDip: Boolean, loadSpike: Boolean): List<DailyMetric> {
        val start = LocalDate.parse("2026-10-01")
        return (0 until 60).map { i ->
            val hrv = 58.0 + 8.0 * sin(i / 3.0) - (if (hrvDip && i >= 57) 25.0 else 0.0)
            val strain = 38.0 + 6.0 * sin(i / 2.0) + (if (loadSpike && i >= 50) (i - 49) * 4.5 else 0.0)
            DailyMetric(deviceId = "w", day = start.plusDays(i.toLong()).toString(), avgHrv = hrv,
                restingHr = 52, recovery = if (hrvDip) 31.0 else 74.0, strain = strain)
        }
    }

    private fun shoot(name: String, accent: AccentColor, mode: AppearanceMode, hrvDip: Boolean, loadSpike: Boolean) {
        val outDir = File("build/monolith-screenshots").apply { mkdirs() }
        val ctrl = Robolectric.buildActivity(ComponentActivity::class.java).setup()
        val activity = ctrl.get()
        AccentPrefs.setColor(activity, accent)
        AppearancePrefs.set(activity, mode)
        TrainingPhasePrefs.set(activity, TrainingPhase.HYPERTROPHY)
        val days = fixture(hrvDip, loadSpike)
        val last = days.last()
        activity.setContent {
            NoopTheme {
                Column(
                    Modifier.fillMaxSize().background(Palette.surfaceBase).padding(Metrics.space16),
                    verticalArrangement = Arrangement.spacedBy(Metrics.space12),
                ) {
                    Text("TODAY", style = NoopType.overline, color = Palette.textSecondary)
                    InstrumentHero(days = days, day = last.day, readiness = last.recovery, effort = last.strain)
                    LoadManometer(strain = last.strain, acwr = PhaseSpace.reading(days, last.day).acwr, phase = TrainingPhase.HYPERTROPHY)
                    NoopCard {
                        Column(verticalArrangement = Arrangement.spacedBy(Metrics.space6)) {
                            Text("Upstream NoopCard on Obsidian", style = NoopType.headline, color = Palette.textPrimary)
                            Text("Body text in the platform sans.", style = NoopType.body, color = Palette.textSecondary)
                            Row(horizontalArrangement = Arrangement.spacedBy(Metrics.space16), modifier = Modifier.fillMaxWidth()) {
                                Text("72", style = NoopType.display(56f), color = Palette.textPrimary)
                                Text("58 ms", style = NoopType.tileValue, color = Palette.accent)
                                Text("14.2", style = NoopType.tileValue, color = Palette.strainColor(64.0))
                            }
                        }
                    }
                }
            }
        }
        repeat(5) { ShadowLooper.idleMainLooper() }
        val root: View = activity.window.decorView
        val bmp = Bitmap.createBitmap(root.width, root.height, Bitmap.Config.ARGB_8888)
        root.draw(Canvas(bmp))
        File(outDir, "$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        ctrl.pause().stop().destroy()
    }

    @Test
    fun render() {
        assumeTrue("set MONOLITH_SCREENSHOTS=1 to render", System.getenv("MONOLITH_SCREENSHOTS") == "1")
        shoot("obsidian-primed", AccentColor.OBSIDIAN, AppearanceMode.DARK, hrvDip = false, loadSpike = false)
        shoot("obsidian-burnout", AccentColor.OBSIDIAN, AppearanceMode.DARK, hrvDip = true, loadSpike = true)
        shoot("mint-dark-primed", AccentColor.MINT, AppearanceMode.DARK, hrvDip = false, loadSpike = false)
        shoot("obsidian-light", AccentColor.OBSIDIAN, AppearanceMode.LIGHT, hrvDip = false, loadSpike = true)
        AccentPrefs.setColor(org.robolectric.RuntimeEnvironment.getApplication(), AccentColor.OBSIDIAN)
        AppearancePrefs.set(org.robolectric.RuntimeEnvironment.getApplication(), AppearanceMode.DARK)
    }
}
