package io.demonad.monolith.backup

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Every UI branch that receives `DataBackup.ImportResult.NeedsRestart` must restart the process, never
 * just tell the user to. The staged backup only lands at the next process start, and the connection
 * service keeps the process alive after the app is swiped away, so a Toast-only branch lets the strap sync
 * into a store the staged file later overwrites ([RestoreRestart]). Source scan: the restart itself
 * (`Runtime.exit`) cannot run in a JVM test.
 */
class RestoreRestartWiringTest {
    private fun uiDir(): File =
        listOf("src/main/java/com/noop/ui", "app/src/main/java/com/noop/ui", "android/app/src/main/java/com/noop/ui")
            .map(::File).first { it.isDirectory }

    /** (file:line, the branch text up to the next `is ` branch or 20 lines) for each NeedsRestart branch. */
    private fun branches(): List<Pair<String, String>> =
        uiDir().walkTopDown().filter { it.extension == "kt" }.flatMap { f ->
            val lines = f.readLines()
            lines.indices.filter { lines[it].contains("ImportResult.NeedsRestart ->") }.map { i ->
                val body = StringBuilder(lines[i])
                for (j in i + 1 until minOf(lines.size, i + 20)) {
                    if (lines[j].trimStart().startsWith("is ")) break
                    body.append('\n').append(lines[j])
                }
                "${f.name}:${i + 1}" to body.toString()
            }
        }.toList()

    @Test
    fun everyNeedsRestartBranchRestartsTheProcess() {
        val all = branches()
        // Settings import, Settings oversize retry, Backup & sync restore.
        assertEquals("NeedsRestart branches in com.noop.ui: ${all.map { it.first }}", 3, all.size)
        for ((where, body) in all) {
            assertTrue(
                "$where handles NeedsRestart without restarting",
                body.contains("RestoreRestart.now(") || body.contains("Runtime.getRuntime().exit(0)"),
            )
        }
    }

    @Test
    fun settingsNoLongerAsksTheUserToCloseTheApp() {
        val settings = File(uiDir(), "SettingsScreen.kt").readText()
        assertTrue(!settings.contains("Fully close and reopen"))
        assertEquals(2, Regex("""RestoreRestart\.now\(""").findAll(settings).count())
    }
}
