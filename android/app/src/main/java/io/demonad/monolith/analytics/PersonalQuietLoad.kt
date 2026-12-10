package io.demonad.monolith.analytics

import com.noop.analytics.StrainScorer
import com.noop.data.HrSample
import io.demonad.monolith.trace.AbstainReason
import io.demonad.monolith.trace.Evidence
import io.demonad.monolith.trace.MetricEnvelope
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.exp

/**
 * B1 personal quiet load (Lab toggle `monolith.lab.personalQuietLoad`, Banister Effort only).
 *
 * Upstream's Banister recipe subtracts one population constant, 10% HRR, from every sample. This engine
 * replaces that constant with the wearer's own quiet waking %HRR, `q`, and splits the day in two:
 * - living block (h < [EXERCISE_HRR]): `max(0, sum d * (rate(h) - rate(q)))`, so quiet minutes may offset
 *   other living minutes;
 * - exercise block (h >= [EXERCISE_HRR]): `sum d * (rate(h) - rate(q))`, never debited by the living block.
 * `rate(h) = a * h * e^(b*h)` per minute with StrainScorer's own sex coefficient pair, and the net is
 * mapped with StrainScorer's own Banister log denominator, so the 0-100 axis means the same thing.
 * Samples inside a sleep window contribute nothing. Pure: no Android, no clock.
 */
object PersonalQuietLoad {
    const val METHOD = "personal-quiet-load/v1"
    const val EXERCISE_HRR = 0.40
    const val MIN_WAKING_MINUTES = 240
    const val BASELINE_DAYS = 28
    const val NEED_DAYS = 3
    const val TRUSTED_DAYS = 7

    fun rate(h: Double, c: StrainScorer.BanisterCoefficients): Double =
        if (h > 0) c.scale * h * exp(c.b * h) else 0.0

    private fun inSleep(ts: Long, sleep: List<LongRange>) = sleep.any { ts in it }

    /**
     * Median per-minute %HRR (fraction) over worn waking minutes. Null when fewer than
     * [MIN_WAKING_MINUTES] waking minutes carry HR, or when the median is at or above [EXERCISE_HRR].
     */
    fun dailyQuietWakingHrr(hr: List<HrSample>, restingHR: Double, maxHR: Double, sleep: List<LongRange>): Double? {
        val reserve = maxHR - restingHR
        if (reserve <= 0) return null
        val minutes = HashMap<Long, DoubleArray>()
        for (s in hr) {
            if (inSleep(s.ts, sleep)) continue
            val acc = minutes.getOrPut(Math.floorDiv(s.ts, 60L)) { DoubleArray(2) }
            acc[0] += s.bpm.toDouble(); acc[1] += 1.0
        }
        if (minutes.size < MIN_WAKING_MINUTES) return null
        val hrr = minutes.values.map { (it[0] / it[1] - restingHR) / reserve }.sorted()
        val q = median(hrr)
        return if (q < EXERCISE_HRR) q else null
    }

    /** `q` for [day]: the median of the daily values in the [BASELINE_DAYS] days before it. */
    fun personalQuiet(history: Map<String, Double>, day: String): MetricEnvelope<Double> {
        val d = LocalDate.parse(day)
        val from = d.minusDays(BASELINE_DAYS.toLong()).toString()
        val prior = history.filter { (k, _) -> k >= from && k < day }.values.sorted()
        return MetricEnvelope.gateOnBaseline(
            METHOD, have = prior.size, need = NEED_DAYS, trustedAt = TRUSTED_DAYS,
            evidence = listOf(Evidence("baseline_days", prior.size.toDouble(), "days")),
        ) { median(prior) }
    }

    data class Net(val living: Double, val exercise: Double) {
        val net: Double get() = living + exercise
    }

    fun netTrimp(
        hr: List<HrSample>, restingHR: Double, hrReserve: Double, durations: List<Double>,
        c: StrainScorer.BanisterCoefficients, q: Double, sleep: List<LongRange>,
    ): Net {
        val rq = rate(q, c)
        var living = 0.0
        var exercise = 0.0
        for (i in hr.indices) {
            if (inSleep(hr[i].ts, sleep)) continue
            val h = (hr[i].bpm - restingHR) / hrReserve
            val v = durations[i] * (rate(h, c) - rq)
            if (h >= EXERCISE_HRR) exercise += v else living += v
        }
        return Net(living.coerceAtLeast(0.0), exercise)
    }

    internal fun median(sorted: List<Double>): Double {
        val n = sorted.size
        return if (n % 2 == 1) sorted[n / 2] else (sorted[n / 2 - 1] + sorted[n / 2]) / 2.0
    }
}

/** What the Load tab shows for one scored day: `q`, its baseline depth, both blocks and the net. */
data class PersonalQuietTrace(
    val day: String,
    val q: MetricEnvelope<Double>,
    val net: PersonalQuietLoad.Net?,
)

/** Persistence for the daily quiet values (day -> %HRR fraction). */
interface QuietHrrStore {
    fun all(): Map<String, Double>
    fun put(day: String, value: Double?)
}

/**
 * The installed [StrainScorer.BanisterDailyHook]. The daily pass calls [observeDay] with the day's sleep
 * windows before scoring; [trimp] then scores that day with the personal `q`, or returns null (upstream's
 * recipe) while `q` abstains or the day's sleep windows are not known yet.
 */
class PersonalQuietHook(private val store: QuietHrrStore, private val zone: ZoneId) : StrainScorer.BanisterDailyHook {
    private val sleepByDay = ConcurrentHashMap<String, List<LongRange>>()
    private val traces = ConcurrentHashMap<String, PersonalQuietTrace>()

    override fun observeDay(day: String, dayHr: List<HrSample>, sleepWindows: List<LongRange>, restingHR: Double, maxHR: Double) {
        sleepByDay[day] = sleepWindows
        store.put(day, PersonalQuietLoad.dailyQuietWakingHrr(dayHr, restingHR, maxHR, sleepWindows))
    }

    override fun trimp(
        hr: List<HrSample>, restingHR: Double, hrReserve: Double, durations: List<Double>,
        c: StrainScorer.BanisterCoefficients,
    ): Double? {
        if (hr.isEmpty()) return null
        val day = Instant.ofEpochSecond(hr[hr.size / 2].ts).atZone(zone).toLocalDate().toString()
        val sleep = sleepByDay[day]
        val q = PersonalQuietLoad.personalQuiet(store.all(), day)
        if (sleep == null) {
            traces[day] = PersonalQuietTrace(day, MetricEnvelope.Abstain(AbstainReason.WARMUP, PersonalQuietLoad.METHOD), null)
            return null
        }
        val qv = (q as? MetricEnvelope.Value)?.value
        if (qv == null) {
            traces[day] = PersonalQuietTrace(day, q, null)
            return null
        }
        val net = PersonalQuietLoad.netTrimp(hr, restingHR, hrReserve, durations, c, qv, sleep)
        traces[day] = PersonalQuietTrace(day, q, net)
        return net.net
    }

    fun traceFor(day: String): PersonalQuietTrace? = traces[day]
}
