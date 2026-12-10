package io.demonad.monolith.alarm

import io.demonad.monolith.alarm.CausalArousalDetector.Baseline
import io.demonad.monolith.alarm.CausalArousalDetector.Epoch
import io.demonad.monolith.alarm.CausalArousalDetector.Reason
import io.demonad.monolith.alarm.CausalArousalDetector.Verdict
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.random.Random

class CausalArousalDetectorTest {
    private val base = Baseline(hrP10 = 52.0, rmssd = 45.0, minutes = 300)
    private val t0 = 1_800_000_000L

    private fun stream(n: Int, seed: Int): List<Epoch> {
        val r = Random(seed)
        return (0 until n).map { i ->
            val rise = i in 20..30
            Epoch(
                endTs = t0 + 30L * i,
                hr = if (r.nextInt(25) == 0) null else 53.0 + r.nextDouble(-2.0, 2.0) + if (rise) 9.0 else 0.0,
                rrMs = List(30) { 1100.0 + r.nextDouble(-20.0, 20.0) },
                motion = r.nextDouble(0.0, 0.1), motionFresh = r.nextBoolean(),
                worn = r.nextInt(40) != 0,
                dataAgeSec = if (r.nextInt(30) == 0) 90 else 2,
            )
        }
    }

    @Test fun prefixInvariance() {
        for (seed in 1..20) {
            val all = stream(60, seed)
            val full = CausalArousalDetector.run(base, all)
            for (k in 0..all.size) {
                assertEquals("seed=$seed k=$k", full.take(k), CausalArousalDetector.run(base, all.take(k)))
            }
        }
    }

    @Test fun eachAbstentionReason() {
        fun one(e: Epoch, b: Baseline? = base) = CausalArousalDetector.run(b, listOf(e)).single()
        assertEquals(Verdict.Abstain(Reason.OFF_WRIST), one(Epoch(t0, 60.0, worn = false)))
        assertEquals(Verdict.Abstain(Reason.STALE), one(Epoch(t0, 60.0, dataAgeSec = 61)))
        assertEquals(Verdict.Abstain(Reason.WARMUP), one(Epoch(t0, 60.0), b = null))
        assertEquals(Verdict.Abstain(Reason.WARMUP), one(Epoch(t0, 60.0), b = base.copy(minutes = 59)))
        assertEquals(Verdict.Abstain(Reason.THIN_COVERAGE), one(Epoch(t0, null)))
    }

    @Test fun noFireOnFlatStream() {
        val flat = (0 until 120).map { Epoch(t0 + 30L * it, 54.0, List(30) { 1100.0 }) }
        assertTrue(CausalArousalDetector.run(base, flat).none { it is Verdict.Aroused })
    }

    @Test fun firesOnlyAfterPersistenceAndConfidenceRisesWithSupport() {
        val up = (0 until 6).map { Epoch(t0 + 30L * it, 62.0) }
        val v = CausalArousalDetector.run(base, up)
        assertTrue(v.take(CausalArousalDetector.PERSIST_EPOCHS - 1).all { it == Verdict.Settled })
        assertEquals(Verdict.Aroused(120, 0.5), v[CausalArousalDetector.PERSIST_EPOCHS - 1])
        // An abstaining epoch resets the run.
        val broken = up.toMutableList().also { it[2] = it[2].copy(worn = false) }
        assertTrue(CausalArousalDetector.run(base, broken).take(5).none { it is Verdict.Aroused })
        val supported = up.map { it.copy(rrMs = List(30) { i -> 1000.0 + (i % 2) * 10.0 }, motion = 0.2, motionFresh = true) }
        assertEquals(1.0, (CausalArousalDetector.run(base, supported)[3] as Verdict.Aroused).confidence, 0.0)
    }

    @Test fun seedBaseline() {
        val hr = (0 until 3600).map { (t0 + it) to (50 + it % 20) }
        val b = CausalArousalDetector.seedBaseline(hr, emptyList())!!
        assertEquals(51.0, b.hrP10, 0.0)
        assertEquals(60, b.minutes)
        assertEquals(null, b.rmssd)
    }

    /** "Never later than the deadline" is the scheduler's contract; the runner must only use that door. */
    @Test fun firesOnlyThroughTheClampingScheduler() {
        val root = generateSequence(File("").absoluteFile) { it.parentFile }.first { File(it, "app/src/main").exists() }
        val runner = File(root, "app/src/main/java/io/demonad/monolith/alarm/CausalAlarmRunner.kt").readText()
        val scheduler = File(root, "app/src/main/java/com/noop/alarm/SmartAlarmScheduler.kt").readText()
        assertEquals(1, Regex("""SmartAlarmScheduler\.advanceTo\(""").findAll(runner).count())
        for (banned in listOf("scheduleExact", "setAlarmClock", "SmartAlarmScheduler.cancel", "AlarmManager", "armStrapAlarm")) {
            assertFalse(banned, runner.contains(banned))
        }
        assertTrue(scheduler.contains("fireAtMs.coerceIn(windowStartMs, deadlineMs)"))
    }
}
