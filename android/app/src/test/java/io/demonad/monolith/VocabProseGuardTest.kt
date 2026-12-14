package io.demonad.monolith

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Ratchet for NOOP vocabulary hardcoded in `com.noop.ui` Kotlin (P1). The string overlay
 * (`ci/check-vocabulary.sh`) only sees resources; this scans the Kotlin string literals and counts the
 * ones [MonolithVocab.label] would still change, i.e. display text that would read "Charge", "Effort",
 * "NOOP" etc. on screen.
 *
 * Not counted:
 * - literals inside `MonolithVocab.label(...)` (already worded);
 * - arguments of log/diagnostic calls (`diag(`, `log(`, `externalLog(`, `Log.x(`);
 * - key-like literals (lower case, no spaces: pref keys, metric ids, Test Centre tags);
 * - [excludedFiles]: the changelog (history, upstream's words) and the strap-log export (bug reports
 *   go upstream and name NOOP on purpose).
 *
 * The floor (33, P1 2026-12-14) is literals that must keep upstream's text:
 * - keys mapped where they are drawn: `CompareCatalog` categories (19), `InsightsHubScreen` outcome
 *   enum + `outcomeKeyFor` (6), `InsightsScreen` `outcomeName` (2);
 * - `CoachPrompts.SUGGESTIONS` (1): `CoachCardTest` pins it equal to the analytics prompt list;
 * - Test Centre "Last Charge breakdown" (1): `TestCentreLiveReadoutsTest` pins the label;
 * - other senses of the word (4): interval "Rest" periods, HR zone 1 "Recovery", illness "Rest up",
 *   Stress "recovery-focused day".
 * The count must equal [PINNED]: a new unwrapped literal fails, and so does wrapping one without
 * lowering the pin.
 */
class VocabProseGuardTest {

    private companion object {
        const val PINNED = 33
        val excludedFiles = setOf("AppChangelog.kt", "LogExport.kt")
        val logCalls = setOf("diag", "log", "externalLog")
        val keyLike = Regex("^[a-z][a-z0-9_.\\-]*$")
        const val HOLE = '\u0001'
    }

    data class Lit(val file: String, val line: Int, val text: String, val callers: List<String>)

    private fun uiDir(): File =
        listOf("src/main/java/com/noop/ui", "app/src/main/java/com/noop/ui", "android/app/src/main/java/com/noop/ui")
            .map(::File).first { it.isDirectory }

    /** Kotlin string literals of [src] with the callee chain of every enclosing `(`; templates become [HOLE]. */
    internal fun literals(file: String, src: String): List<Lit> {
        val out = mutableListOf<Lit>()
        val stack = ArrayDeque<String>()
        var i = 0
        var line = 1
        val n = src.length
        while (i < n) {
            val c = src[i]
            when {
                src.startsWith("//", i) -> { val j = src.indexOf('\n', i); i = if (j < 0) n else j }
                src.startsWith("/*", i) -> {
                    val j = src.indexOf("*/", i + 2).let { if (it < 0) n else it + 2 }
                    line += src.substring(i, j).count { it == '\n' }; i = j
                }
                c == '\n' -> { line++; i++ }
                c == '\'' -> i = if (src[i + 1] == '\\') src.indexOf('\'', i + 3) + 1 else i + 3
                c == '(' -> { stack.addLast(calleeBefore(src, i)); i++ }
                c == ')' -> { stack.removeLastOrNull(); i++ }
                c == '"' -> {
                    val (end, text) = readString(src, i)
                    out += Lit(file, line, text, stack.toList())
                    line += src.substring(i, end).count { it == '\n' }
                    i = end
                }
                else -> i++
            }
        }
        return out
    }

    private fun calleeBefore(src: String, open: Int): String {
        var k = open - 1
        while (k >= 0 && (src[k] == ' ' || src[k] == '\t')) k--
        val end = k + 1
        while (k >= 0 && (src[k].isLetterOrDigit() || src[k] == '_' || src[k] == '.')) k--
        return src.substring(k + 1, end)
    }

    /** Reads the literal starting at [start]; returns (index after it, text with templates as [HOLE]). */
    private fun readString(src: String, start: Int): Pair<Int, String> {
        val raw = src.startsWith("\"\"\"", start)
        val quote = if (raw) "\"\"\"" else "\""
        var j = start + quote.length
        val sb = StringBuilder()
        while (true) {
            if (src.startsWith(quote, j)) {
                if (raw) while (src.startsWith("\"", j + 3)) { sb.append('"'); j++ }
                return j + quote.length to sb.toString()
            }
            val c = src[j]
            when {
                c == '\\' && !raw -> { sb.append(src, j, j + 2); j += 2 }
                c == '$' && src[j + 1] == '{' -> {
                    var depth = 0
                    var k = j + 1
                    while (true) {
                        val ch = src[k]
                        if (ch == '"') { k = readString(src, k).first; continue }
                        if (ch == '{') depth++
                        if (ch == '}' && --depth == 0) break
                        k++
                    }
                    sb.append(HOLE); j = k + 1
                }
                c == '$' && (src[j + 1].isLetter() || src[j + 1] == '_') -> {
                    var k = j + 1
                    while (src[k].isLetterOrDigit() || src[k] == '_') k++
                    sb.append(HOLE); j = k
                }
                else -> { sb.append(c); j++ }
            }
        }
    }

    private fun counted(l: Lit): Boolean {
        if (MonolithVocab.label(l.text) == l.text) return false
        if (keyLike.matches(l.text)) return false
        if (l.callers.any { it == "MonolithVocab.label" }) return false
        if (l.callers.any { it.substringAfterLast('.') in logCalls || it.startsWith("Log.") }) return false
        return true
    }

    private fun remaining(): List<Lit> =
        uiDir().walkTopDown()
            .filter { it.isFile && it.extension == "kt" && it.name !in excludedFiles }
            .sortedBy { it.path }
            .flatMap { f -> literals(f.name, f.readText()).filter(::counted) }
            .toList()

    @Test fun displayLiteralCountSitsAtThePin() {
        val left = remaining()
        val listing = left.joinToString("\n") { "  ${it.file}:${it.line} \"${it.text.replace(HOLE, '$')}\"" }
        assertEquals(
            "NOOP-term display literals in com.noop.ui. Wrap new ones in MonolithVocab.label(...); " +
                "after wrapping, lower PINNED to the new count.\n$listing\n",
            PINNED, left.size,
        )
    }

    @Test fun scannerSeesTemplatesCallersAndKeys() {
        val src = """
            val a = Text("Charge ${'$'}{x.y("z")} today")
            val b = MonolithVocab.label(if (k) "Rest" else "Effort")
            diag("NOOP sync")
            val c = "recovery"
            // "Strain" in a comment
        """.trimIndent()
        val lits = literals("T.kt", src)
        assertEquals(listOf("Charge $HOLE today", "Rest", "Effort", "NOOP sync", "recovery"), lits.map { it.text })
        assertEquals(listOf("Charge $HOLE today"), lits.filter(::counted).map { it.text })
        assertTrue(lits[2].callers.contains("MonolithVocab.label"))
    }
}
