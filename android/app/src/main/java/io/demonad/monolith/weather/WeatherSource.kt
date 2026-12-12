package io.demonad.monolith.weather

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.os.CancellationSignal
import android.os.SystemClock
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import com.noop.ui.NoopPrefs
import io.demonad.monolith.trace.MetricEnvelope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume

/** E2 switch: `monolith.weather.enabled` in `noop_prefs`, default OFF, outside the `.noopbak` whitelist. */
object WeatherPrefs {
    const val KEY_ENABLED = "monolith.weather.enabled"
    const val DEFAULT_ENABLED = false

    var enabled by mutableStateOf(DEFAULT_ENABLED)
        private set

    fun load(ctx: Context) {
        enabled = NoopPrefs.of(ctx.applicationContext).getBoolean(KEY_ENABLED, DEFAULT_ENABLED)
    }

    fun setEnabled(ctx: Context, on: Boolean) {
        enabled = on
        NoopPrefs.of(ctx.applicationContext).edit().putBoolean(KEY_ENABLED, on).apply()
        if (!on) WeatherSource.clear()
    }
}

/**
 * E2 Android side: approximate location (COARSE is enough; FINE is never asked for here), one Open-Meteo
 * GET with snapped coordinates, and a 30-minute in-memory cache so recomposition does not refetch.
 * Nothing is persisted.
 */
object WeatherSource {
    internal const val REFRESH_SEC = 30 * 60L
    private val maxFixAgeNanos = TimeUnit.HOURS.toNanos(6)
    private const val FIX_TIMEOUT_MS = 10_000L
    private const val HTTP_TIMEOUT_MS = 10_000

    private data class Cached(val reading: MetricEnvelope.Value<WeatherContext.Conditions>, val fetchedAtMs: Long)

    @Volatile private var cached: Cached? = null

    /** Bumped on every [clear] so the card re-reads after a permission answer or a toggle. */
    var epoch by mutableIntStateOf(0)
        private set

    fun clear() {
        cached = null
        epoch++
    }

    fun hasLocationPermission(ctx: Context): Boolean =
        listOf(Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION).any {
            ContextCompat.checkSelfPermission(ctx, it) == PackageManager.PERMISSION_GRANTED
        }

    suspend fun now(ctx: Context): MetricEnvelope<WeatherContext.Conditions> {
        val app = ctx.applicationContext
        if (!hasLocationPermission(app)) {
            return MetricEnvelope.Abstain(WeatherContext.NO_LOCATION_PERMISSION, WeatherContext.METHOD)
        }
        val nowSec = System.currentTimeMillis() / 1000L
        cached?.let { entry ->
            val ageMs = SystemClock.elapsedRealtime() - entry.fetchedAtMs
            val validFor = WeatherContext.remainingCurrentSeconds(entry.reading.value.validAtSec, nowSec)
            if (ageMs < REFRESH_SEC * 1000L && validFor > 0) return entry.reading
        }
        val loc = location(app) ?: return MetricEnvelope.Abstain(WeatherContext.NO_LOCATION_FIX, WeatherContext.METHOD)
        val body = fetch(WeatherContext.requestUrl(loc.latitude, loc.longitude))
            ?: return MetricEnvelope.Abstain(WeatherContext.FETCH_FAILED, WeatherContext.METHOD)
        return WeatherContext.parse(body, System.currentTimeMillis() / 1000L).also {
            if (it is MetricEnvelope.Value) cached = Cached(it, SystemClock.elapsedRealtime())
        }
    }

    /** Newest last-known fix from any enabled provider, else one fresh network fix on Android 11+. */
    @SuppressLint("MissingPermission")
    private suspend fun location(ctx: Context): Location? {
        val lm = ctx.getSystemService(LocationManager::class.java) ?: return null
        val providers = runCatching { lm.getProviders(true) }.getOrDefault(emptyList())
        val last = providers.mapNotNull { p -> runCatching { lm.getLastKnownLocation(p) }.getOrNull() }
            .filter(::isFreshFix)
            .maxByOrNull { it.elapsedRealtimeNanos }
        if (last != null) return last
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val provider = listOf(LocationManager.NETWORK_PROVIDER, LocationManager.FUSED_PROVIDER, LocationManager.PASSIVE_PROVIDER)
                .firstOrNull { it in providers }
            if (provider != null) {
                val fresh = withTimeoutOrNull(FIX_TIMEOUT_MS) {
                    suspendCancellableCoroutine<Location?> { cont ->
                        val cancel = CancellationSignal()
                        cont.invokeOnCancellation { cancel.cancel() }
                        val ok = runCatching {
                            lm.getCurrentLocation(provider, cancel, ContextCompat.getMainExecutor(ctx)) { l ->
                                if (cont.isActive) cont.resume(l)
                            }
                        }.isSuccess
                        if (!ok && cont.isActive) cont.resume(null)
                    }
                }
                if (fresh != null && isFreshFix(fresh)) return fresh
            }
        }
        return null
    }

    private fun isFreshFix(fix: Location): Boolean =
        SystemClock.elapsedRealtimeNanos() - fix.elapsedRealtimeNanos in 0L until maxFixAgeNanos

    private suspend fun fetch(url: String): String? = withContext(Dispatchers.IO) {
        runCatching {
            val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = HTTP_TIMEOUT_MS
                readTimeout = HTTP_TIMEOUT_MS
                setRequestProperty("Accept", "application/json")
            }
            try {
                if (conn.responseCode != 200) null else conn.inputStream.bufferedReader().use { it.readText() }
            } finally {
                conn.disconnect()
            }
        }.getOrNull()
    }
}

/**
 * Turns the card on and, when no location permission is held, asks for approximate location only
 * (COARSE). The card shows `no_location_permission` if the user declines.
 */
@Composable
fun rememberEnableWeather(): (Boolean) -> Unit {
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { WeatherSource.clear() }
    return { on ->
        WeatherPrefs.setEnabled(context, on)
        if (on && !WeatherSource.hasLocationPermission(context)) launcher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
    }
}
