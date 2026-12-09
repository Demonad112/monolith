package io.demonad.monolith

/**
 * MONOLITH wording for text that upstream hardcodes in Kotlin instead of `strings.xml`.
 *
 * The string overlay (`ci/monolith_vocab.py`) renames NOOP's terms in resources; literals in Kotlin
 * never reach it. [label] applies the SAME protected phrases and rules, in the same order, so a
 * hardcoded "Charge" reads "Readiness" exactly as `R.string.…charge…` does. `MonolithVocabTest` checks
 * this against every entry of the generated overlay, so the two cannot drift apart silently.
 *
 * Use it only at DISPLAY call sites. Upstream also uses some of these words as keys (Insights outcome
 * names, Compare categories, Lab Book signals, InsightsHub labels); those keep the upstream value and
 * are mapped where they are drawn.
 */
object MonolithVocab {

    private val protected = listOf(
        "WHOOP['’]s Recovery, Strain and Sleep",
        "WHOOP['’]s Recovery(?: %)?",
        "WHOOP['’]s Day Strain",
        "Day-Strain",
        "Day Strain",
        "[Hh]eart[- ][Rr]ate [Rr]ecovery",
        "recovery inhale",
        "For recovery:",
        "as recovery",
        "bank the recovery",
        "Rest HR",
        "Charge it\\b",
        "Charge your\\b",
        "Charge before\\b",
        "the NOOP project",
        "into NOOP on Android or Mac",
        "[Bb]est[- ]effort",
        "decode effort",
        "high-intensity effort",
        "effort zone",
        "effort session",
    ).map(::Regex)

    private val rules = listOf(
        "\\bHealth Monitor\\b" to "Drift Audit",
        "\\bIllness early-warning\\b" to "Drift Audit early-warning",
        "\\bIllness heads-up\\b" to "Drift Audit heads-up",
        "\\bBackup & Sync\\b" to "The Vault",
        "\\bBackup & restore\\b" to "The Vault",
        "\\bBackup folder\\b" to "Vault folder",
        "\\bBackup time\\b" to "Vault backup time",
        "\\bLog journal\\b" to "Log protocol",
        "\\blog your journal\\b" to "log your protocol",
        "\\bLog today's journal\\b" to "Log today's protocol",
        "\\ban Effort\\b" to "a Systemic Load",
        "\\bAn Effort\\b" to "A Systemic Load",
        "\\bCharge\\b" to "Readiness",
        "\\bRecovery\\b" to "Readiness",
        "\\brecovery\\b" to "readiness",
        "\\bEffort\\b" to "Systemic Load",
        "\\bStrain\\b" to "Systemic Load",
        "\\bstrain\\b" to "systemic load",
        "\\bRest\\b" to "Restoration",
        "\\bJournal\\b" to "Protocol Log",
        "\\bjournal\\b" to "protocol log",
        "\\bNOOP\\b" to "MONOLITH",
    ).map { (p, r) -> Regex(p) to r }

    private val placeholder = Regex("\u0000(\\d+)\u0000")

    /** [text] with NOOP's vocabulary replaced by MONOLITH's, protected phrases left as written. */
    fun label(text: String): String {
        val saved = mutableListOf<String>()
        var s = text
        for (p in protected) {
            s = p.replace(s) { m -> saved.add(m.value); "\u0000${saved.size - 1}\u0000" }
        }
        for ((p, r) in rules) s = p.replace(s, Regex.escapeReplacement(r))
        return placeholder.replace(s) { m -> saved[m.groupValues[1].toInt()] }
    }
}
