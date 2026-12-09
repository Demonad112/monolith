package io.demonad.monolith.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Systemic Load on the MONOLITH Today and Live tabs is one fact, so it has one resolver
 * ([rememberSystemicLoad]). Counting call sites is the weak version of that test; this asserts the
 * stronger one: no file in the MONOLITH UI layer scores Effort or applies the live/stored rule itself.
 */
class SystemicLoadSingleResolverTest {

    private fun uiDir(): File =
        listOf("src/main/java/io/demonad/monolith/ui", "app/src/main/java/io/demonad/monolith/ui")
            .map(::File).first { it.isDirectory }

    @Test fun onlyTheResolverScoresLoad() {
        val files = uiDir().listFiles { f -> f.extension == "kt" }!!.associate { it.name to it.readText() }
        val scorers = files.filterValues { it.contains("StrainScorer.strain(") || it.contains("StrainScorer.effectiveEffort(") }
        assertEquals(setOf("SystemicLoad.kt"), scorers.keys)
        for (screen in listOf("MonolithTodayScreen.kt", "MonolithLiveScreen.kt")) {
            assertTrue("$screen must read Load through rememberSystemicLoad", files.getValue(screen).contains("rememberSystemicLoad("))
        }
    }
}
