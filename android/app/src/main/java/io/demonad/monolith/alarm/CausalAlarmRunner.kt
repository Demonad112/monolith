package io.demonad.monolith.alarm

import android.content.Context
import com.noop.alarm.SmartAlarmScheduler
import com.noop.alarm.SmartAlarmStore
import com.noop.ble.WhoopBleClient
import com.noop.data.WhoopRepository
import io.demonad.monolith.lab.MonolithLab
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Runs [CausalArousalDetector] inside the smart-alarm wake window while `monolith.lab.causalAlarm` is on.
 * Inert (no reads, no logs, no sync) while it is off, so the service behaves exactly as upstream.
 *
 * - At window start - [SEED_LEAD_MIN] it asks for one normal offload through `WhoopBleClient.syncNow`
 *   (the same gated request a manual sync makes; no new command), so tonight's HR/RR is in Room.
 * - At window entry it seeds the night's baseline from Room and starts the detector.
 * - Every 30 s it folds the live HR/RR/wear of that epoch (plus stored gravity when fresh) and, on the
 *   first AROUSED verdict, asks `SmartAlarmScheduler.advanceTo` for an earlier wake.
 * - While it has no baseline or abstains, [suppressLegacy] is false and upstream's watcher stays live.
 * Always-on log lines record seed, baseline, verdict changes, fire time, and when the legacy watcher
 * would have fired, which is the 7-morning comparison evidence.
 */
class CausalAlarmRunner(
    private val context: Context,
    private val ble: WhoopBleClient,
    private val repo: WhoopRepository,
    private val activeStrap: () -> String,
    private val log: (String) -> Unit,
) {
    private val lock = Any()
    private val hr = ArrayList<Int>()
    private val rr = ArrayList<Double>()
    private var worn = true
    private var lastSampleMs = 0L
    private var lastRrSeq = -1L

    @Volatile private var detector: CausalArousalDetector.State? = null
    @Volatile private var last: CausalArousalDetector.Verdict? = null
    private var seededFor = 0L
    private var windowFor = 0L
    private var fired = false
    private var jobs: List<Job> = emptyList()

    fun start(scope: CoroutineScope) {
        stop()
        jobs = listOf(
            scope.launch {
                ble.state.collect { s ->
                    if (!MonolithLab.causalAlarm || detector == null) return@collect
                    synchronized(lock) {
                        s.heartRate?.takeIf { it > 0 }?.let { hr.add(it); lastSampleMs = System.currentTimeMillis() }
                        if (s.rrSeq != lastRrSeq) { lastRrSeq = s.rrSeq; s.rr.forEach { rr.add(it.toDouble()) } }
                        worn = s.worn
                    }
                }
            },
            scope.launch {
                while (isActive) {
                    runCatching { tick() }.onFailure { log("Smart alarm (causal): tick failed, legacy watcher live - ${it.javaClass.simpleName}") }
                    delay(CausalArousalDetector.EPOCH_SEC * 1000)
                }
            },
        )
    }

    fun stop() {
        jobs.forEach { it.cancel() }
        jobs = emptyList()
    }

    /**
     * Called by the service only when upstream's watcher wants to fire. True: the causal detector owns
     * tonight's decision, so the legacy fire is logged and not acted on. False: legacy fires as upstream.
     */
    fun suppressLegacy(): Boolean {
        if (!MonolithLab.causalAlarm || detector == null) return false
        val v = last
        val owns = v != null && v !is CausalArousalDetector.Verdict.Abstain
        log("Smart alarm (causal): legacy watcher fired at ${System.currentTimeMillis() / 1000}" +
            if (owns) " - not acted on, causal detector owns tonight" else " - acted on, causal detector abstaining")
        return owns
    }

    private suspend fun tick() {
        if (!MonolithLab.causalAlarm) { endWindow(null); return }
        val store = SmartAlarmStore.from(context)
        val ws = store.scheduledWindowStartMs
        val dl = store.scheduledDeadlineMs
        val now = System.currentTimeMillis()
        if (!store.enabled || dl <= 0L) { endWindow("alarm no longer armed"); return }
        if (now in (ws - SEED_LEAD_MIN * 60_000L) until ws && seededFor != ws) {
            seededFor = ws
            log("Smart alarm (causal): pre-window seed, requesting a normal offload")
            ble.syncNow()
        }
        if (now in ws until dl) {
            if (windowFor != ws) beginWindow(ws)
            stepEpoch(now, store)
        } else if (windowFor != 0L && now >= dl) {
            endWindow("deadline reached")
        }
    }

    private suspend fun beginWindow(ws: Long) {
        windowFor = ws
        fired = false
        val strap = activeStrap()
        val from = ws / 1000 - SEED_SPAN_H * 3600
        val to = ws / 1000
        val hrRows = runCatching { repo.hrSamplesUnion(strap, from, to) }.getOrDefault(emptyList())
        val rrRows = runCatching { repo.rrIntervalsUnion(strap, from, to) }.getOrDefault(emptyList())
        val b = CausalArousalDetector.seedBaseline(hrRows.map { it.ts to it.bpm }, rrRows.map { it.ts to it.rrMs })
        synchronized(lock) { hr.clear(); rr.clear() }
        detector = CausalArousalDetector.start(b)
        last = null
        log("Smart alarm (causal): window opened, baseline " +
            (b?.let { "hrP10=${it.hrP10.toInt()} rmssd=${it.rmssd?.toInt() ?: "nil"} minutes=${it.minutes}" } ?: "none") +
            " from ${hrRows.size} HR / ${rrRows.size} RR stored")
    }

    private suspend fun stepEpoch(nowMs: Long, store: SmartAlarmStore) {
        val s = detector ?: return
        val (bpm, beats, w, lastMs) = synchronized(lock) {
            val out = Quad(hr.toList(), rr.toList(), worn, lastSampleMs); hr.clear(); rr.clear(); out
        }
        val endTs = nowMs / 1000
        val motion = runCatching {
            repo.gravitySamplesUnion(activeStrap(), endTs - CausalArousalDetector.EPOCH_SEC, endTs)
        }.getOrDefault(emptyList())
        val epoch = CausalArousalDetector.Epoch(
            endTs = endTs,
            hr = if (bpm.isEmpty()) null else bpm.average(),
            rrMs = beats,
            motion = motionOf(motion.map { Triple(it.x, it.y, it.z) }),
            motionFresh = motion.isNotEmpty(),
            worn = w,
            dataAgeSec = if (lastMs == 0L) Long.MAX_VALUE else (nowMs - lastMs) / 1000,
        )
        val (next, v) = runCatching { CausalArousalDetector.step(s, epoch) }.getOrElse { return }
        detector = next
        val prev = last
        last = v
        if (prev == null || prev::class != v::class || (v is CausalArousalDetector.Verdict.Abstain && prev != v)) {
            log("Smart alarm (causal): verdict ${describe(v)}")
        }
        if (v is CausalArousalDetector.Verdict.Aroused && !fired) {
            fired = true
            val permitted = SmartAlarmScheduler.canScheduleExact(context)
            log("Smart alarm (causal): detector fired at $endTs, run ${v.runSec}s conf ${v.confidence}, asking to advance the wake" +
                if (permitted) "" else " - IGNORED, exact alarms are not permitted")
            SmartAlarmScheduler.advanceTo(context, store, nowMs)
        }
    }

    private fun endWindow(why: String?) {
        if (windowFor != 0L && why != null) {
            log("Smart alarm (causal): window ended ($why), detector ${if (fired) "fired" else "never fired"}")
        }
        windowFor = 0L
        detector = null
        last = null
    }

    private data class Quad(val a: List<Int>, val b: List<Double>, val c: Boolean, val d: Long)

    companion object {
        const val SEED_LEAD_MIN = 45L
        const val SEED_SPAN_H = 6L

        /** Mean absolute change of the gravity vector between consecutive samples (g); null with < 2. */
        fun motionOf(g: List<Triple<Double, Double, Double>>): Double? {
            if (g.size < 2) return null
            var sum = 0.0
            for (i in 1 until g.size) {
                val dx = g[i].first - g[i - 1].first; val dy = g[i].second - g[i - 1].second; val dz = g[i].third - g[i - 1].third
                sum += kotlin.math.sqrt(dx * dx + dy * dy + dz * dz)
            }
            return sum / (g.size - 1)
        }

        fun describe(v: CausalArousalDetector.Verdict): String = when (v) {
            is CausalArousalDetector.Verdict.Aroused -> "AROUSED run=${v.runSec}s conf=${v.confidence}"
            CausalArousalDetector.Verdict.Settled -> "SETTLED"
            is CausalArousalDetector.Verdict.Abstain -> "ABSTAIN ${v.reason}"
        }
    }
}
