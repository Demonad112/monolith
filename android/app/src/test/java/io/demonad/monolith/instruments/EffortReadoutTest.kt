package io.demonad.monolith.instruments

import com.noop.ui.EffortScale
import com.noop.ui.UnitFormatter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Z3: the instruments print Effort on the user's display scale, through the same helper as the Today
 * pillar and the Live session rows, so the tension rail and the ring beside it show one number.
 */
class EffortReadoutTest {
    @Test
    fun followsTheDisplayScale() {
        assertEquals("68.0", effortReadout(68.0, EffortScale.HUNDRED))
        assertEquals("14.3", effortReadout(68.0, EffortScale.WHOOP))
        for (v in listOf(0.0, 12.34, 50.0, 99.95, 100.0)) {
            for (s in EffortScale.entries) assertEquals(UnitFormatter.effortDisplay(v, s), effortReadout(v, s))
        }
    }

    @Test
    fun noValueStaysNoValue() {
        assertNull(effortReadout(null, EffortScale.WHOOP))
        assertNull(effortReadout(Double.NaN, EffortScale.HUNDRED))
    }

    @Test
    fun everyTensionBarCallerPassesTheScale() {
        val root = listOf("src/main/java/io/demonad/monolith", "app/src/main/java/io/demonad/monolith",
            "android/app/src/main/java/io/demonad/monolith").map(::File).first { it.isDirectory }
        // Each call site (not the declaration) up to the end of its argument list.
        val calls = root.walkTopDown().filter { it.extension == "kt" }.flatMap { f ->
            val text = f.readText()
            Regex("""(?<!fun )\b(DualRailTensionBars|LoadManometer)\(""").findAll(text).map { m ->
                var depth = 0
                var end = m.range.last
                while (end < text.length) {
                    when (text[end]) { '(' -> depth++; ')' -> { depth--; if (depth == 0) break } }
                    end++
                }
                "${f.name}:${m.value}" to text.substring(m.range.first, end + 1)
            }
        }.toList()
        // Live tab and the Today instruments hero; LoadManometer has no caller yet.
        assertEquals("callers: ${calls.map { it.first }}", 2, calls.size)
        for ((where, call) in calls) assertTrue("$where must pass effortScale", call.contains("effortScale ="))
    }
}
