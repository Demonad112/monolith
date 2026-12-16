package io.demonad.monolith.ui

import com.noop.R
import com.noop.analytics.ChargeBaselines
import com.noop.data.DailyMetric
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/**
 * Y2: readiness says when its baseline is seeded by imported nights, and says nothing otherwise. The copy is
 * rendered from the English resource file (unit tests do not merge Android resources).
 */
class ReadinessSeedCopyTest {
    private val strings: Map<String, String> by lazy {
        var dir: File? = File(System.getProperty("user.dir")).absoluteFile
        var res: File? = null
        while (dir != null && res == null) {
            res = listOf("android/app/src/main/res/values", "app/src/main/res/values", "src/main/res/values")
                .map { File(dir, it) }.firstOrNull { File(it, "monolith_ui_strings.xml").isFile }
            dir = dir.parentFile
        }
        requireNotNull(res) { "res/values not found from user.dir" }
        listOf("monolith_ui_strings.xml", "monolith_strings.xml").flatMap { name ->
            val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(File(res, name))
            val nodes = doc.getElementsByTagName("string")
            (0 until nodes.length).map { i ->
                val e = nodes.item(i) as org.w3c.dom.Element
                e.getAttribute("name") to e.textContent.replace("\\'", "'").replace("\\\"", "\"")
            }
        }.toMap()
    }

    private fun name(id: Int): String =
        R.string::class.java.fields.first { it.getInt(null) == id }.name

    private fun text(id: Int, vararg args: Any): String = String.format(strings.getValue(name(id)), *args)

    private fun history(seeded: Boolean, own: Int, imported: Int) =
        ChargeBaselines.History(emptyList(), emptyList(), seededByImport = seeded, ownValidNights = own, importedNights = imported)

    private val scored = DailyMetric(deviceId = "my-whoop", day = "2026-12-15", recovery = 64.0)

    private fun render(state: MonolithReadouts.ReadinessState): List<String> {
        return MonolithReadouts.seedCopy(state).map { text(it.res, *it.args.toTypedArray()) }
    }

    @Test fun seedFromResolverHistory() {
        assertEquals(MonolithReadouts.Seed(importedNights = 9, ownNights = 3, ownTarget = 14),
            MonolithReadouts.seed(history(seeded = true, own = 3, imported = 9)))
    }

    @Test fun seededCopy() {
        val state = MonolithReadouts.readinessState(scored, emptyList(), MonolithReadouts.seed(history(true, own = 3, imported = 9)))
        assertTrue(state.seeded)
        val lines = render(state)
        assertEquals("Compared against 9 imported nights until 14 own nights (3 so far).", lines[0])
        assertTrue(lines[1], lines[1].contains("Recalibrate") && lines[1].contains("restarts from tonight"))
        assertTrue(lines[1], lines[1].contains(text(R.string.m_lab_ownbase_toggle)))
    }

    /** Pin: no seed line when the resolver says the history is not seeded (handed off, no import, Y1 Lab on). */
    @Test fun noSeedLineWhenNotSeeded() {
        for (h in listOf(null, history(false, own = 14, imported = 0), history(false, own = 2, imported = 0), history(false, own = 2, imported = 5))) {
            assertNull("$h", MonolithReadouts.seed(h))
            val state = MonolithReadouts.readinessState(scored, emptyList(), MonolithReadouts.seed(h))
            assertFalse(state.seeded)
            assertTrue(render(state).isEmpty())
        }
        assertTrue(render(MonolithReadouts.ReadinessState.Building).isEmpty())
    }
}
