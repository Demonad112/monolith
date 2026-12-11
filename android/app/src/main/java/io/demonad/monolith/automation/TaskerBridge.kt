package io.demonad.monolith.automation

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.noop.NoopApplication
import com.noop.ui.NoopPrefs
import java.security.MessageDigest
import java.security.SecureRandom

/**
 * E1: Tasker (or any automation app) bridge. Both directions default OFF.
 *
 * Inbound: an explicit broadcast to this package, action [ACTION_BUZZ], extra [EXTRA_TOKEN] = this install's
 * token, optional [EXTRA_LOOPS] (1..[MAX_LOOPS], default 1). It runs the existing curated strap buzz
 * (`WhoopBleClient.buzz`, RUN_HAPTICS_PATTERN pattern 2) and nothing else: no other BLE command is reachable
 * from outside. Accepted at most once per [MIN_INTERVAL_MS]. The token is 128 random bits generated on first
 * use, compared in constant time, kept in `noop_prefs` (outside the `.noopbak` whitelist) and can be rotated.
 *
 * Outbound: on a fresh strap DOUBLE_TAP (the same debounced event upstream's double-tap action consumes),
 * broadcast [ACTION_DOUBLE_TAP] with [EXTRA_AT_MS], sent only to [outboundPackage] (Tasker by default), so
 * other apps on the phone do not see it.
 */
object TaskerBridge {
    const val ACTION_BUZZ = "io.demonad.monolith.action.BUZZ"
    const val ACTION_DOUBLE_TAP = "io.demonad.monolith.event.DOUBLE_TAP"
    const val EXTRA_TOKEN = "token"
    const val EXTRA_LOOPS = "loops"
    const val EXTRA_AT_MS = "at_ms"
    const val MAX_LOOPS = 3
    const val MIN_INTERVAL_MS = 1_500L
    const val TASKER_PACKAGE = "net.dinglisch.android.taskerm"

    const val KEY_INBOUND = "monolith.automation.inboundBuzz"
    const val KEY_OUTBOUND = "monolith.automation.outboundDoubleTap"
    const val KEY_TOKEN = "monolith.automation.token"
    const val KEY_OUTBOUND_PACKAGE = "monolith.automation.outboundPackage"

    enum class Verdict { ACCEPT, DISABLED, BAD_TOKEN, RATE_LIMITED }

    data class Decision(val verdict: Verdict, val loops: Int)

    /** Pure gate for one inbound request. [lastAcceptedMs] is the last ACCEPT time, null if none. */
    fun decide(enabled: Boolean, expected: String, given: String?, loops: Int?, nowMs: Long, lastAcceptedMs: Long?): Decision {
        val n = (loops ?: 1).coerceIn(1, MAX_LOOPS)
        if (!enabled) return Decision(Verdict.DISABLED, n)
        if (given == null || expected.isEmpty() || !tokenEquals(expected, given)) return Decision(Verdict.BAD_TOKEN, n)
        if (lastAcceptedMs != null && nowMs - lastAcceptedMs in 0 until MIN_INTERVAL_MS) return Decision(Verdict.RATE_LIMITED, n)
        return Decision(Verdict.ACCEPT, n)
    }

    /** Constant-time comparison so response timing does not leak a token prefix. */
    fun tokenEquals(a: String, b: String): Boolean = MessageDigest.isEqual(a.toByteArray(), b.toByteArray())

    fun newToken(random: SecureRandom = SecureRandom()): String {
        val b = ByteArray(16).also(random::nextBytes)
        return b.joinToString("") { "%02x".format(it) }
    }

    var inboundEnabled by mutableStateOf(false)
        private set
    var outboundEnabled by mutableStateOf(false)
        private set
    var token by mutableStateOf("")
        private set
    var outboundPackage by mutableStateOf(TASKER_PACKAGE)
        private set

    @Volatile
    private var lastAcceptedMs: Long? = null

    fun load(ctx: Context) {
        val p = NoopPrefs.of(ctx.applicationContext)
        inboundEnabled = p.getBoolean(KEY_INBOUND, false)
        outboundEnabled = p.getBoolean(KEY_OUTBOUND, false)
        outboundPackage = p.getString(KEY_OUTBOUND_PACKAGE, null)?.takeIf { it.isNotBlank() } ?: TASKER_PACKAGE
        token = p.getString(KEY_TOKEN, null) ?: ""
    }

    fun setInbound(ctx: Context, on: Boolean) {
        val p = NoopPrefs.of(ctx.applicationContext)
        if (on && token.isEmpty()) rotateToken(ctx)
        inboundEnabled = on
        p.edit().putBoolean(KEY_INBOUND, on).apply()
    }

    fun setOutbound(ctx: Context, on: Boolean) {
        outboundEnabled = on
        NoopPrefs.of(ctx.applicationContext).edit().putBoolean(KEY_OUTBOUND, on).apply()
    }

    fun rotateToken(ctx: Context) {
        token = newToken()
        NoopPrefs.of(ctx.applicationContext).edit().putString(KEY_TOKEN, token).apply()
    }

    /** Called by the inbound receiver. Logs one strap-log line per request, never the token. */
    internal fun handleBuzz(ctx: Context, intent: Intent) {
        load(ctx)
        val now = System.currentTimeMillis()
        val loops = if (intent.hasExtra(EXTRA_LOOPS)) intent.getIntExtra(EXTRA_LOOPS, 1) else null
        val d = decide(inboundEnabled, token, intent.getStringExtra(EXTRA_TOKEN), loops, now, lastAcceptedMs)
        val app = ctx.applicationContext as? NoopApplication ?: return
        if (d.verdict == Verdict.DISABLED) return
        app.ble.externalLog("Automation buzz: ${d.verdict.name.lowercase()} loops=${d.loops}")
        if (d.verdict != Verdict.ACCEPT) return
        lastAcceptedMs = now
        app.ble.buzz(d.loops)
    }

    /** Hook from upstream's double-tap dispatch: one broadcast per fresh DOUBLE_TAP when enabled. */
    @JvmStatic
    fun onDoubleTap(ctx: Context) {
        if (!outboundEnabled) return
        val intent = Intent(ACTION_DOUBLE_TAP)
            .setPackage(outboundPackage)
            .putExtra(EXTRA_AT_MS, System.currentTimeMillis())
        runCatching { ctx.applicationContext.sendBroadcast(intent) }
    }
}

/** Manifest receiver for [TaskerBridge.ACTION_BUZZ]. Exported so automation apps can reach it; the token gates it. */
class TaskerBuzzReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != TaskerBridge.ACTION_BUZZ) return
        TaskerBridge.handleBuzz(context, intent)
    }
}
