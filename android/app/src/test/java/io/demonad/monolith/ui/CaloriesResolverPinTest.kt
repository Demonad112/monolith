package io.demonad.monolith.ui

import com.noop.data.AppleDaily
import com.noop.ui.CaloriesResolver
import com.noop.ui.CaloriesResolver.Source
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * X4: upstream Today's `caloriesByDay` now calls [CaloriesResolver]. These pin that the values it shows are
 * unchanged: [upstreamInline] is upstream's pre-X4 block (`TodayScreen.kt` at `2a1de76`, #616) copied as the
 * oracle, fed the same rows the resolver reads.
 */
class CaloriesResolverPinTest {

    /** Upstream's #616 block, verbatim apart from taking the three query results as arguments. */
    private fun upstreamInline(onDevice: Map<String, Double>, apple: List<AppleDaily>, hc: List<AppleDaily>): Map<String, Double> {
        val imported = LinkedHashMap<String, Double>()
        for (r in apple + hc) {
            r.activeKcal?.takeIf { it > 0 }?.let { imported.putIfAbsent(r.day, it) }
        }
        return (onDevice.keys + imported.keys)
            .mapNotNull { day -> (imported[day] ?: onDevice[day])?.let { day to it } }.toMap()
    }

    private fun resolver(onDevice: Map<String, Double>, apple: List<AppleDaily>, hc: List<AppleDaily>) =
        CaloriesResolver.merge(onDevice, listOf(
            Source.APPLE_HEALTH to apple.map { it.day to it.activeKcal },
            Source.HEALTH_CONNECT to hc.map { it.day to it.activeKcal },
        ))

    private fun a(day: String, kcal: Double?) = AppleDaily(deviceId = "apple-health", day = day, activeKcal = kcal)
    private fun h(day: String, kcal: Double?) = AppleDaily(deviceId = "health-connect", day = day, activeKcal = kcal)

    private val fixtures = listOf(
        Triple(emptyMap(), emptyList(), emptyList()),
        Triple(mapOf("2026-12-01" to 310.0, "2026-12-02" to 0.0), emptyList(), emptyList()),
        Triple(emptyMap(), listOf(a("2026-12-01", 90.0)), listOf(h("2026-12-01", 99.0), h("2026-12-02", 143.0))),
        Triple(
            mapOf("2026-12-05" to 410.0, "2026-12-06" to 380.0, "2026-12-07" to 222.0, "2026-12-08" to -5.0),
            listOf(a("2026-12-05", 0.0), a("2026-12-06", null), a("2026-12-06", 120.0), a("2026-12-09", -1.0)),
            listOf(h("2026-12-05", 150.0), h("2026-12-06", 130.0), h("2026-12-07", 0.0), h("2026-12-10", 75.5)),
        ),
    )

    @Test fun upstreamTodayValuesAreUnchanged() {
        for ((onDevice, apple, hc) in fixtures) {
            val expected = upstreamInline(onDevice, apple, hc)
            val actual = resolver(onDevice, apple, hc).mapValues { it.value.kcal }
            assertEquals(expected, actual)
            // Same iteration order too (the sparkline sorts, but nothing else should notice the swap).
            assertEquals(expected.keys.toList(), actual.keys.toList())
        }
    }

    @Test fun sourceNamesTheWinningRow() {
        val (onDevice, apple, hc) = fixtures[3]
        val r = resolver(onDevice, apple, hc)
        assertEquals(CaloriesResolver.Reading(150.0, Source.HEALTH_CONNECT), r["2026-12-05"])
        assertEquals(CaloriesResolver.Reading(120.0, Source.APPLE_HEALTH), r["2026-12-06"])
        assertEquals(CaloriesResolver.Reading(222.0, Source.STRAP_ESTIMATE), r["2026-12-07"])
        // Upstream keeps a non-positive on-device value (only imports are filtered); so does the resolver.
        assertEquals(CaloriesResolver.Reading(-5.0, Source.STRAP_ESTIMATE), r["2026-12-08"])
    }

    @Test fun bothTodaysReadTheOneResolver() {
        val root = generateSequence(File("").absoluteFile) { it.parentFile }
            .first { File(it, "app/src/main/java").isDirectory }
        val upstream = File(root, "app/src/main/java/com/noop/ui/TodayScreen.kt").readText()
        val monolith = File(root, "app/src/main/java/io/demonad/monolith/ui/DailyCalories.kt").readText()
        val resolver = File(root, "app/src/main/java/com/noop/ui/CaloriesResolver.kt").readText()
        assertTrue(upstream.contains("CaloriesResolver.byDay(viewModel.repo, viewModel.activeStrapId)"))
        assertTrue(monolith.contains("CaloriesResolver.byDay(vm.repo, vm.activeStrapId)"))
        // No second copy of the merge in either screen.
        assertFalse(upstream.contains("imported.putIfAbsent(r.day"))
        assertFalse(monolith.contains("appleDaily("))
        // Same queries as upstream's block.
        assertTrue(resolver.contains("""resolvedSeries("active_kcal", "my-whoop", "0000-00-00", "9999-99-99","""))
        assertTrue(resolver.contains("""appleDaily(deviceId, "0000-01-01", "9999-12-31")"""))
        assertTrue(resolver.indexOf("\"apple-health\"") < resolver.indexOf("\"health-connect\""))
    }
}
