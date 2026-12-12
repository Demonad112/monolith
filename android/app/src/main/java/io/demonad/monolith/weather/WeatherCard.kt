package io.demonad.monolith.weather

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.noop.R
import io.demonad.monolith.trace.MetricEnvelope
import io.demonad.monolith.ui.EnvelopeCard
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay

/** E2 (default off): current weather at your approximate location, on the Vitals tab. Context only. */
@Composable
fun WeatherCard() {
    if (!WeatherPrefs.enabled) return
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val env by produceState<MetricEnvelope<WeatherContext.Conditions>?>(null, WeatherSource.epoch, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            try {
                while (true) {
                    value = null
                    val reading = try {
                        WeatherSource.now(context)
                    } catch (cancel: CancellationException) {
                        throw cancel
                    } catch (_: Exception) {
                        MetricEnvelope.Abstain(WeatherContext.FETCH_FAILED, WeatherContext.METHOD)
                    }
                    val untilRefreshSec = if (reading is MetricEnvelope.Value) {
                        val nowSec = System.currentTimeMillis() / 1000L
                        minOf(WeatherSource.REFRESH_SEC, WeatherContext.remainingCurrentSeconds(reading.value.validAtSec, nowSec))
                    } else {
                        5 * 60L
                    }
                    if (untilRefreshSec > 0) value = reading
                    delay(untilRefreshSec.coerceAtLeast(1) * 1000L)
                }
            } finally {
                value = null
            }
        }
    }
    val line = (env as? MetricEnvelope.Value)?.value?.let {
        stringResource(
            R.string.m_wx_line,
            fmt(it.tempC), fmt(it.feelsLikeC), stringResource(skyLabel(it.sky)),
            String.format(Locale.US, "%.0f", it.humidityPct), String.format(Locale.US, "%.0f", it.windKmh),
        )
    }
    EnvelopeCard(stringResource(R.string.m_wx_title), env, line, stringResource(R.string.m_wx_note))
}

private fun fmt(c: Double): String = String.format(Locale.US, "%.0f", c).let { if (it == "-0") "0" else it }

private fun skyLabel(sky: WeatherContext.Sky): Int = when (sky) {
    WeatherContext.Sky.CLEAR -> R.string.m_wx_clear
    WeatherContext.Sky.PARTLY_CLOUDY -> R.string.m_wx_partly
    WeatherContext.Sky.OVERCAST -> R.string.m_wx_overcast
    WeatherContext.Sky.FOG -> R.string.m_wx_fog
    WeatherContext.Sky.DRIZZLE -> R.string.m_wx_drizzle
    WeatherContext.Sky.RAIN -> R.string.m_wx_rain
    WeatherContext.Sky.SNOW -> R.string.m_wx_snow
    WeatherContext.Sky.SHOWERS -> R.string.m_wx_showers
    WeatherContext.Sky.THUNDER -> R.string.m_wx_thunder
    WeatherContext.Sky.UNKNOWN -> R.string.m_wx_unknown
}
