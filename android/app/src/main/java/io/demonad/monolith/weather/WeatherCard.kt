package io.demonad.monolith.weather

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.noop.R
import io.demonad.monolith.trace.MetricEnvelope
import io.demonad.monolith.ui.EnvelopeCard
import java.util.Locale

/** E2 (default off): current weather at your approximate location, on the Vitals tab. Context only. */
@Composable
fun WeatherCard() {
    if (!WeatherPrefs.enabled) return
    val context = LocalContext.current
    val env by produceState<MetricEnvelope<WeatherContext.Conditions>?>(null, WeatherSource.epoch) {
        value = runCatching { WeatherSource.now(context) }.getOrNull()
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
