package io.demonad.monolith.weather

import io.demonad.monolith.trace.MetricEnvelope
import io.demonad.monolith.weather.WeatherContext.Sky
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WeatherContextTest {
    private val now = 1_765_450_000L

    private fun body(
        time: Long = now - 600, temp: String = "-4.3", feels: String = "-9.8", rh: String = "81",
        wind: String = "14.6", code: String = "73",
    ) = """{"latitude":51.0,"longitude":-114.1,"current_units":{},"current":{"time":$time,"interval":900,
        "temperature_2m":$temp,"relative_humidity_2m":$rh,"apparent_temperature":$feels,
        "weather_code":$code,"wind_speed_10m":$wind}}"""

    @Test fun snapsToTenthOfADegree() {
        assertEquals(51.0, WeatherContext.snap(51.04), 0.0)
        assertEquals(51.1, WeatherContext.snap(51.05), 0.0)
        assertEquals(-114.1, WeatherContext.snap(-114.0712), 0.0)
        assertEquals(-114.1, WeatherContext.snap(-114.05), 0.0)
        assertEquals(0.0, WeatherContext.snap(-0.04), 0.0)
        assertEquals("0.0", WeatherContext.snap(-0.04).toString())
        assertEquals(90.0, WeatherContext.snap(89.99), 0.0)
    }

    @Test fun urlCarriesOnlySnappedCoordinates() {
        val url = WeatherContext.requestUrl(51.044733, -114.071883)
        assertTrue(url.startsWith("https://api.open-meteo.com/v1/forecast?"))
        assertTrue(url, url.contains("latitude=51.0&longitude=-114.1&"))
        assertFalse(url.contains("51.04"))
        assertFalse(url.contains("114.07"))
        assertFalse(url.contains("apikey"))
        assertTrue(url.contains("current=${WeatherContext.CURRENT_VARS}"))
        assertTrue(url.contains("timeformat=unixtime"))
    }

    @Test fun nearbyPointsShareOneRequest() {
        assertEquals(WeatherContext.requestUrl(51.02, -114.08), WeatherContext.requestUrl(51.04, -114.12))
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsOutOfRangeLatitude() {
        WeatherContext.requestUrl(91.0, 0.0)
    }

    @Test fun parsesCurrentConditions() {
        val v = WeatherContext.parse(body(), now) as MetricEnvelope.Value
        assertEquals(-4.3, v.value.tempC, 1e-12)
        assertEquals(-9.8, v.value.feelsLikeC, 1e-12)
        assertEquals(81.0, v.value.humidityPct, 1e-12)
        assertEquals(14.6, v.value.windKmh, 1e-12)
        assertEquals(73, v.value.weatherCode)
        assertEquals(Sky.SNOW, v.value.sky)
        assertEquals(now - 600, v.value.validAtSec)
        assertEquals(WeatherContext.METHOD, v.method)
        assertEquals(600.0, v.evidence.first { it.name == "age" }.value!!, 0.0)
    }

    @Test fun abstainsOnMissingOrNullField() {
        assertEquals(WeatherContext.BAD_RESPONSE, (WeatherContext.parse(body(temp = "null"), now) as MetricEnvelope.Abstain).reason)
        assertEquals(WeatherContext.BAD_RESPONSE, (WeatherContext.parse("""{"current":{"time":$now}}""", now) as MetricEnvelope.Abstain).reason)
    }

    @Test fun abstainsOnMalformedBody() {
        for (b in listOf(null, "", "not json", "{}", """{"current":5}""")) {
            assertEquals(b.toString(), WeatherContext.BAD_RESPONSE, (WeatherContext.parse(b, now) as MetricEnvelope.Abstain).reason)
        }
    }

    @Test fun abstainsWhenStale() {
        val old = WeatherContext.parse(body(time = now - WeatherContext.MAX_AGE_SEC - 1), now)
        assertEquals(WeatherContext.STALE, (old as MetricEnvelope.Abstain).reason)
        assertTrue(WeatherContext.parse(body(time = now - WeatherContext.MAX_AGE_SEC), now) is MetricEnvelope.Value)
    }

    @Test fun cachedReadingExpiresUsingItsObservationTimestamp() {
        val observed = now - WeatherContext.MAX_AGE_SEC
        assertEquals(1L, WeatherContext.remainingCurrentSeconds(observed, now))
        assertEquals(0L, WeatherContext.remainingCurrentSeconds(observed, now + 1))
        assertEquals(0L, WeatherContext.remainingCurrentSeconds(observed, now + 1800))
    }

    @Test fun wmoCodesMapToSky() {
        assertEquals(Sky.CLEAR, WeatherContext.sky(0))
        assertEquals(Sky.CLEAR, WeatherContext.sky(1))
        assertEquals(Sky.PARTLY_CLOUDY, WeatherContext.sky(2))
        assertEquals(Sky.OVERCAST, WeatherContext.sky(3))
        assertEquals(Sky.FOG, WeatherContext.sky(48))
        assertEquals(Sky.DRIZZLE, WeatherContext.sky(57))
        assertEquals(Sky.RAIN, WeatherContext.sky(65))
        assertEquals(Sky.SNOW, WeatherContext.sky(86))
        assertEquals(Sky.SHOWERS, WeatherContext.sky(81))
        assertEquals(Sky.THUNDER, WeatherContext.sky(99))
        assertEquals(Sky.UNKNOWN, WeatherContext.sky(4))
    }

    @Test fun cardIsOffByDefault() {
        assertFalse(WeatherPrefs.DEFAULT_ENABLED)
        assertEquals("monolith.weather.enabled", WeatherPrefs.KEY_ENABLED)
    }
}
