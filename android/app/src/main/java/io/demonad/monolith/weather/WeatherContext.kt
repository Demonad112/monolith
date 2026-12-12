package io.demonad.monolith.weather

import io.demonad.monolith.trace.AbstainReason
import io.demonad.monolith.trace.Evidence
import io.demonad.monolith.trace.MetricEnvelope
import org.json.JSONObject
import java.util.Locale
import kotlin.math.abs
import kotlin.math.floor

/**
 * E2: current weather as context beside the Vitals readouts. Display only: no score, baseline or stored
 * value reads it, and nothing is written to Room or `.noopbak`.
 *
 * Source: Open-Meteo's forecast API (`current=` block), no key. Privacy: the phone's approximate location
 * is snapped to a [GRID_DEG] grid (0.1 degree, about 11 km north-south) before it leaves the device, so
 * the request names a grid cell, not the phone. Pure Kotlin apart from `org.json` (real jar in tests).
 */
object WeatherContext {
    const val METHOD = "open-meteo-current/v1"
    const val ENDPOINT = "https://api.open-meteo.com/v1/forecast"
    const val GRID_DEG = 0.1
    const val CURRENT_VARS = "temperature_2m,relative_humidity_2m,apparent_temperature,weather_code,wind_speed_10m"

    /** A reading older than this is not shown as current. */
    const val MAX_AGE_SEC = 3 * 3600L

    /** Seconds the reading can still be displayed, including the maximum-age boundary. */
    fun remainingCurrentSeconds(validAtSec: Long, nowSec: Long): Long =
        if (validAtSec < nowSec - MAX_AGE_SEC) 0
        else (MAX_AGE_SEC - (nowSec - validAtSec) + 1).coerceAtMost(MAX_AGE_SEC + 1)

    val NO_LOCATION_PERMISSION = AbstainReason("no_location_permission")
    val NO_LOCATION_FIX = AbstainReason("no_location_fix")
    val FETCH_FAILED = AbstainReason("fetch_failed")
    val BAD_RESPONSE = AbstainReason("bad_response")
    val STALE = AbstainReason("stale")

    enum class Sky { CLEAR, PARTLY_CLOUDY, OVERCAST, FOG, DRIZZLE, RAIN, SNOW, SHOWERS, THUNDER, UNKNOWN }

    data class Conditions(
        val tempC: Double,
        val feelsLikeC: Double,
        val humidityPct: Double,
        val windKmh: Double,
        val weatherCode: Int,
        val sky: Sky,
        val validAtSec: Long,
    )

    /** Snaps one coordinate to the [GRID_DEG] grid, half away from zero; -0.0 comes back as 0.0. */
    fun snap(deg: Double): Double {
        val tenths = floor(abs(deg) * 10.0 + 0.5 + 1e-9).toLong()
        return if (deg < 0 && tenths != 0L) -tenths / 10.0 else tenths / 10.0
    }

    /** The one request URL. Only snapped coordinates, formatted with one decimal, appear in it. */
    fun requestUrl(lat: Double, lon: Double): String {
        require(lat.isFinite() && lat in -90.0..90.0 && lon.isFinite() && lon in -180.0..180.0) { "lat=$lat lon=$lon" }
        val la = String.format(Locale.US, "%.1f", snap(lat))
        val lo = String.format(Locale.US, "%.1f", snap(lon))
        return "$ENDPOINT?latitude=$la&longitude=$lo&current=$CURRENT_VARS&wind_speed_unit=kmh&timeformat=unixtime"
    }

    /** WMO weather interpretation code (Open-Meteo's `weather_code`) to a coarse sky class. */
    fun sky(code: Int): Sky = when (code) {
        0, 1 -> Sky.CLEAR
        2 -> Sky.PARTLY_CLOUDY
        3 -> Sky.OVERCAST
        45, 48 -> Sky.FOG
        51, 53, 55, 56, 57 -> Sky.DRIZZLE
        61, 63, 65, 66, 67 -> Sky.RAIN
        71, 73, 75, 77, 85, 86 -> Sky.SNOW
        80, 81, 82 -> Sky.SHOWERS
        95, 96, 99 -> Sky.THUNDER
        else -> Sky.UNKNOWN
    }

    /**
     * Parses an Open-Meteo response body fetched at [nowSec]. Abstains with `bad_response` on a missing or
     * non-finite field, and with `stale` when the reading is more than [MAX_AGE_SEC] old. Never a stand-in
     * number.
     */
    fun parse(body: String?, nowSec: Long): MetricEnvelope<Conditions> {
        val cur = runCatching { JSONObject(body ?: return MetricEnvelope.Abstain(BAD_RESPONSE, METHOD)).getJSONObject("current") }
            .getOrNull() ?: return MetricEnvelope.Abstain(BAD_RESPONSE, METHOD)
        fun num(k: String): Double? = if (cur.has(k) && !cur.isNull(k)) cur.optDouble(k).takeIf { it.isFinite() } else null
        val temp = num("temperature_2m")
        val feels = num("apparent_temperature")
        val rh = num("relative_humidity_2m")
        val wind = num("wind_speed_10m")
        val code = num("weather_code")
        val time = num("time")
        val evidence = listOf(
            Evidence("temperature", temp, "C"),
            Evidence("apparent_temperature", feels, "C"),
            Evidence("relative_humidity", rh, "%"),
            Evidence("wind_speed", wind, "km/h"),
            Evidence("weather_code", code),
            Evidence("age", time?.let { (nowSec - it.toLong()).toDouble() }, "s"),
        )
        if (temp == null || feels == null || rh == null || wind == null || code == null || time == null) {
            return MetricEnvelope.Abstain(BAD_RESPONSE, METHOD, evidence)
        }
        if (remainingCurrentSeconds(time.toLong(), nowSec) == 0L) return MetricEnvelope.Abstain(STALE, METHOD, evidence)
        val c = code.toInt()
        return MetricEnvelope.Value(Conditions(temp, feels, rh, wind, c, sky(c), time.toLong()), METHOD, evidence = evidence)
    }
}
