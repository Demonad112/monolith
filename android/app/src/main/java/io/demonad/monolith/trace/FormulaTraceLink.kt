package io.demonad.monolith.trace

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.noop.R
import com.noop.analytics.ChargeBaselines
import com.noop.data.DailyMetric
import com.noop.data.HrSample
import com.noop.ui.NoopType
import com.noop.ui.Palette

/**
 * The FormulaTrace entry under upstream's Rings hero. The rings keep their own taps (Charge breakdown,
 * metric pages); this link opens the same drawer the Instruments hero opens, fed the same values.
 * Draws nothing without a day row.
 */
@Composable
fun FormulaTraceLink(
    day: DailyMetric?,
    days: List<DailyMetric>,
    baselines: ChargeBaselines.Resolved?,
    shownReadiness: Double?,
    shownEffort: Double?,
    shownRestoration: Double?,
    liveEffort: Pair<Double?, String?>?,
    loadHr: (suspend (fromSec: Long, toSec: Long) -> List<HrSample>)?,
    onOpenContributors: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    if (day == null) return
    val context = LocalContext.current
    var open by remember { mutableStateOf(false) }
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
        TextButton(onClick = { open = true }) {
            Text(stringResource(R.string.monolith_trace_open), style = NoopType.footnote, color = Palette.textTertiary)
        }
    }
    if (open) {
        FormulaTraceDrawer(
            day = day,
            baselines = baselines,
            shownReadiness = shownReadiness,
            shownRestoration = shownRestoration,
            onDismiss = { open = false },
            onOpenContributors = onOpenContributors?.let { go -> { open = false; go() } },
            days = days,
            shownEffort = shownEffort,
            liveEffort = liveEffort,
            recomputeEffort = loadHr?.let { read -> { EffortRecompute.forDay(context, day, read) } },
        )
    }
}
