package io.demonad.monolith

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * [MonolithVocab.label] must word things exactly as the generated string overlay does. Oracle: every
 * `<string>` in `app/src/full/res/values/monolith_vocab.xml` is ci/monolith_vocab.py applied to the
 * upstream string of the same name, so applying [MonolithVocab.label] to that upstream string must give
 * the overlay's text. The two keys that get an appended credit are compared without it.
 */
class MonolithVocabTest {

    private val stringRe = Regex("""<string name="([^"]+)"[^>]*>(.*?)</string>""", RegexOption.DOT_MATCHES_ALL)

    private fun appRoot(): File =
        listOf(File("src"), File("app/src"), File("android/app/src")).first { it.isDirectory }.parentFile
            ?: File(".")

    private fun parse(f: File) = stringRe.findAll(f.readText()).associate { it.groupValues[1] to it.groupValues[2] }

    // Plain text as Kotlin literals hold it.
    private fun plain(xml: String) = xml.replace("\\'", "'").replace("&amp;", "&")

    private val appended = setOf(
        "l10n_how_noop_works_screen_noop_never_shows_you_a_number_d1db9958",
        "scoring_guide_intro_body",
    )

    @Test fun matchesTheGeneratedOverlayOnEveryEntry() {
        val root = appRoot()
        val upstream = parse(File(root, "src/main/res/values/strings.xml"))
        val overlay = parse(File(root, "src/full/res/values/monolith_vocab.xml"))
        assertTrue("overlay looks empty", overlay.size > 200)
        var checked = 0
        for ((name, expectedXml) in overlay) {
            if (name in appended) continue
            val source = upstream[name] ?: continue
            assertEquals(name, plain(expectedXml), MonolithVocab.label(plain(source)))
            checked++
        }
        assertTrue("checked $checked", checked > 200)
    }

    @Test fun labelsAndProtectedPhrases() {
        assertEquals("Readiness", MonolithVocab.label("Charge"))
        assertEquals("Systemic Load", MonolithVocab.label("Effort"))
        assertEquals("Systemic Load", MonolithVocab.label("Strain"))
        assertEquals("Restoration", MonolithVocab.label("Rest"))
        assertEquals("Readiness", MonolithVocab.label("Recovery"))
        assertEquals("MONOLITH", MonolithVocab.label("NOOP"))
        assertEquals("Open MONOLITH to connect", MonolithVocab.label("Open NOOP to connect"))
        assertEquals("Day Strain", MonolithVocab.label("Day Strain"))
        assertEquals("Rest HR", MonolithVocab.label("Rest HR"))
        assertEquals("Charge your strap", MonolithVocab.label("Charge your strap"))
        assertEquals("HRV ↔ Readiness", MonolithVocab.label("HRV ↔ Charge"))
        // Lower-case "rest" and "effort" are ordinary English.
        assertEquals("the rest of the effort", MonolithVocab.label("the rest of the effort"))
    }
}
