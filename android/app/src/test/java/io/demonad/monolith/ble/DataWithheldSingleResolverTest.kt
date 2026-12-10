package io.demonad.monolith.ble

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * "Is the strap withholding history" is one fact, so it has one evaluator (the client's
 * [DataWithheldMonitor]), one reader (`rememberDataWithheldState`) and one copy resolver
 * (`dataWithheldCopy`). Counting call sites is the weak version; this asserts that nothing else in the
 * app evaluates the detector, reads the client's verdict flow, or builds the copy, and that the three
 * surfaces go through the reader.
 */
class DataWithheldSingleResolverTest {

    private fun srcRoot(): File =
        listOf("src/main/java", "app/src/main/java").map(::File).first { it.isDirectory }

    private val sources: Map<String, String> by lazy {
        val root = srcRoot()
        root.walkTopDown().filter { it.isFile && it.extension == "kt" }
            .associate { it.relativeTo(root).path to it.readText() }
    }

    private fun filesContaining(token: String) = sources.filterValues { it.contains(token) }.keys

    @Test fun oneEvaluatorOneReaderOneCopyResolver() {
        assertEquals(setOf("io/demonad/monolith/ble/DataWithheldMonitor.kt"),
            filesContaining("DataWithheldDetector.evaluate(") - "io/demonad/monolith/ble/DataWithheldDetector.kt")
        assertEquals(setOf("com/noop/ble/WhoopBleClient.kt"), filesContaining("DataWithheldMonitor.verdicts("))
        assertEquals(setOf("io/demonad/monolith/ui/DataWithheld.kt"), filesContaining(".dataWithheld."))
        assertEquals(setOf("io/demonad/monolith/ui/DataWithheld.kt"), filesContaining("R.string.m_withheld_"))
    }

    @Test fun surfacesReadThroughTheResolver() {
        val reader = "rememberDataWithheldState("
        assertTrue(sources.getValue("io/demonad/monolith/ui/MonolithSheets.kt").contains("DataWithheldNotice(vm)"))
        assertTrue(sources.getValue("io/demonad/monolith/ui/MonolithLiveScreen.kt").contains(reader))
        assertTrue(sources.getValue("com/noop/ui/ConnectionHelp.kt").contains(reader))
        // The screens must not re-derive #580's flag for this purpose: only the detector reads it.
        for (f in listOf("io/demonad/monolith/ui/DataWithheld.kt", "io/demonad/monolith/ui/MonolithSheets.kt",
            "io/demonad/monolith/ui/MonolithLiveScreen.kt")) {
            assertTrue("$f must not read historySyncExperimental", !sources.getValue(f).contains("historySyncExperimental"))
        }
    }

    @Test fun offloadHookPublishesUpstreamSignals() {
        val client = sources.getValue("com/noop/ble/WhoopBleClient.kt")
        val hook = client.substringAfter("_withheldSignals.value = io.demonad.monolith.ble.DataWithheldSignals(")
            .substringBefore(")\n")
        for (token in listOf("emptyOffloadStreak = consecutiveEmptyOffloads", "cursorStuck = !trimAdvanced",
            "bankedNothingRaw", "newestRecordStale = staleNewestSeen != null", "family = connectedFamily")) {
            assertTrue("offload hook must publish $token", hook.contains(token))
        }
    }
}
