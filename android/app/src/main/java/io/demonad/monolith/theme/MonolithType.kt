package io.demonad.monolith.theme

import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.noop.R

/**
 * MONOLITH typography: JetBrains Mono (the no-ligature "NL" cut, SIL OFL 1.1, see
 * `docs/monolith/fonts/JetBrainsMono-OFL.txt`) for every numeral, readout and overline. Upstream's
 * `NoopType` reads [numeric] instead of its platform sans for those styles; prose stays in the sans.
 * Monospaced digits are tabular by construction, and `NoopType` still requests `tnum`.
 */
object MonolithType {
    val numeric: FontFamily = FontFamily(
        Font(R.font.jetbrains_mono_regular, FontWeight.Normal),
        Font(R.font.jetbrains_mono_medium, FontWeight.Medium),
        Font(R.font.jetbrains_mono_semibold, FontWeight.SemiBold),
        Font(R.font.jetbrains_mono_bold, FontWeight.Bold),
    )

    /** Chakra Petch (SIL OFL 1.1, `docs/monolith/fonts/ChakraPetch-OFL.txt`): the squared display face for
     *  card titles, pillar names, buttons and tab labels. Always set in caps with open tracking. */
    val display: FontFamily = FontFamily(
        Font(R.font.chakra_petch_medium, FontWeight.Medium),
        Font(R.font.chakra_petch_semibold, FontWeight.SemiBold),
        Font(R.font.chakra_petch_bold, FontWeight.Bold),
    )
}
