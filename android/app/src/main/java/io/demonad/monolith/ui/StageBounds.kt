package io.demonad.monolith.ui

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.noop.NoopApplication
import com.noop.R
import com.noop.analytics.SleepStagerV2
import com.noop.ble.PuffinExperiment
import com.noop.data.WhoopRepository
import io.demonad.monolith.analytics.SleepStageBounds
import io.demonad.monolith.theme.MonolithText
import io.demonad.monolith.theme.ObsidianPalette
import io.demonad.monolith.trace.MetricEnvelope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.roundToInt

/**
 * B4: the ONE resolver for stage evidence bounds, read by the Sleep tab and the Restoration trace so the
 * two cannot show different bounds for the same night. Re-runs Sleep V2's posteriors over the stored
 * session's own staged window and abstains unless they reproduce the stored stage minutes.
 */
object StageBoundsResolver {
    suspend fun forWakeDay(context: Context, dayKey: String): MetricEnvelope<Map<String, SleepStageBounds.Bound>> =
        withContext(Dispatchers.Default) {
            val v2 = PuffinExperiment.from(context).experimentalSleepV2
            if (!v2) return@withContext SleepStageBounds.evaluate(false, emptyList(), emptyMap())
            val app = context.applicationContext as NoopApplication
            val strap = app.sourceCoordinator.activeDeviceId.value ?: app.activeDeviceId
            val repo = WhoopRepository.from(context)
            val zone = ZoneId.systemDefault()
            val wake = LocalDate.parse(dayKey)
            val all = runCatching {
                repo.sleepSessionsMerged(strap, wake.minusDays(1).atStartOfDay(zone).toEpochSecond(),
                    wake.plusDays(1).atStartOfDay(zone).toEpochSecond())
            }.getOrDefault(emptyList())
            val session = MonolithReadouts.sessionForWakeDay(all, dayKey, zone, { it.startTs }, { it.endTs })
            val segs = parseSegments(session?.stagesJSON)
            if (segs.isEmpty()) return@withContext SleepStageBounds.evaluate(true, emptyList(), emptyMap())
            val start = segs.minOf { it.start }
            val end = segs.maxOf { it.end }
            val lo = start - 600; val hi = end + 600
            val epochs = runCatching {
                SleepStagerV2.stageSessionPosteriors(start, end,
                    repo.gravitySamplesUnion(strap, lo, hi), repo.hrSamplesUnion(strap, lo, hi), repo.rrIntervalsUnion(strap, lo, hi))
            }.getOrDefault(emptyList())
            val stored = segs.groupBy { it.stage }.mapValues { (_, v) -> v.sumOf { (it.end - it.start) / 60.0 } }
            SleepStageBounds.evaluate(true, epochs, stored)
        }
}

@Composable
fun rememberStageBounds(dayKey: String?): MetricEnvelope<Map<String, SleepStageBounds.Bound>>? {
    val context = LocalContext.current
    val v by produceState<MetricEnvelope<Map<String, SleepStageBounds.Bound>>?>(null, dayKey) {
        value = dayKey?.let { runCatching { StageBoundsResolver.forWakeDay(context, it) }.getOrNull() }
    }
    return v
}

/** `[lo–hi min]` per stage, or nothing when the bounds abstain. */
@Composable
fun StageBoundsRows(env: MetricEnvelope<Map<String, SleepStageBounds.Bound>>?) {
    val b = (env as? MetricEnvelope.Value)?.value ?: return
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(stringResource(R.string.m_bounds_title), style = MonolithText.monoSmall, color = ObsidianPalette.ash)
        for (s in SleepStageBounds.STAGES) {
            val x = b.getValue(s)
            Text(
                stringResource(R.string.m_bounds_row, stageLabel(s), x.lo.roundToInt(), x.hi.roundToInt()),
                style = MonolithText.monoSmall, color = ObsidianPalette.slate,
            )
        }
        Text(stringResource(R.string.m_bounds_note), style = MonolithText.monoSmall, color = ObsidianPalette.slate)
    }
}

@Composable
private fun stageLabel(stage: String): String = when (stage) {
    "wake" -> stringResource(R.string.m_stage_awake)
    "rem" -> stringResource(R.string.m_stage_rem)
    "light" -> stringResource(R.string.m_stage_light)
    else -> stringResource(R.string.m_stage_deep)
}
