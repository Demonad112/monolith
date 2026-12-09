package com.noop.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The strap alarm slot has ONE resolver, [resolveStrapAlarmSlot], and both the firmware write
 * (`AppViewModel.reconcileStrapAlarm`) and the MONOLITH alarm card read its result through
 * `AppViewModel.strapAlarmSlot`. The behaviour test pins what it resolves; the source test fails if any
 * other code resolves a strap-alarm time by itself, which is how a card and the strap came to disagree.
 */
class StrapAlarmSlotResolverTest {

    @Test fun resolvesTheEarliestRequestAndItsOwner() {
        val now = java.util.Calendar.getInstance().apply {
            set(2026, java.util.Calendar.DECEMBER, 7, 22, 0, 0); set(java.util.Calendar.MILLISECOND, 0)
        }.timeInMillis
        fun slot(smart: Boolean, buzz: Boolean) = resolveStrapAlarmSlot(
            smartEnabled = smart, smartMinutes = 7 * 60, smartWeekdays = emptySet(), smartOverrides = emptyMap(),
            buzzEnabled = buzz, phoneMinutes = 6 * 60 + 15, phoneWeekdays = emptySet(), phoneOverrides = emptyMap(),
            nowMs = now,
        )
        assertNull(slot(smart = false, buzz = false))
        val smartOnly = slot(smart = true, buzz = false)!!
        assertFalse(smartOnly.fromBuzz)
        val both = slot(smart = true, buzz = true)!!
        assertTrue(both.fromBuzz)
        assertEquals(45 * 60L, smartOnly.epochSec - both.epochSec)
        // Smart alarm off, Buzz on: the slot is still armed, by the Buzz companion.
        assertTrue(slot(smart = false, buzz = true)!!.fromBuzz)
    }

    @Test fun rearmLandsJustAfterTheSlotFiresAndNeverLaterThanDaily() {
        val now = 1_800_000_000_000L
        val grace = STRAP_ALARM_REFIRE_GRACE_MS
        val daily = STRAP_ALARM_REARM_INTERVAL_MS
        // Armed for an hour from now: wait the hour plus the grace, then re-arm to the next occurrence.
        assertEquals(3_600_000L + grace, strapAlarmRearmDelayMs(now / 1000 + 3600, now))
        // Fired a minute ago: re-arm once the grace has run out.
        assertEquals(grace - 60_000L, strapAlarmRearmDelayMs(now / 1000 - 60, now))
        // Long past (the slot could not move forward): a short floor, not a tight loop or a negative delay.
        assertEquals(1_000L, strapAlarmRearmDelayMs(now / 1000 - 3600, now))
        // A slot days away, or no slot at all, keeps the daily cadence.
        assertEquals(daily, strapAlarmRearmDelayMs(now / 1000 + 3 * 86_400, now))
        assertEquals(daily, strapAlarmRearmDelayMs(null, now))
    }

    @Test fun noOtherCodeResolvesTheSlot() {
        val sources = mainSources()
        // Every call that turns alarm settings into a strap fire time must sit inside the one resolver.
        val resolvers = listOf("nextSmartAlarmEpochSec(", "earliestStrapAlarmEpochSec(")
        for ((path, text) in sources) {
            val code = text.lineSequence().filterNot { it.trimStart().let { l -> l.startsWith("*") || l.startsWith("//") || l.startsWith("/**") } }
                .joinToString("\n")
            val outside = if (path.endsWith("com/noop/ui/AppViewModel.kt")) {
                code.substringBefore("internal fun resolveStrapAlarmSlot(") +
                    code.substringAfter("internal fun resolveStrapAlarmSlot(").substringAfter("\n}\n")
            } else code
            for (r in resolvers) {
                val hits = Regex(Regex.escape(r)).findAll(outside).count() -
                    Regex("fun " + Regex.escape(r)).findAll(outside).count()
                assertEquals("$path resolves the strap alarm slot itself via $r; read AppViewModel.strapAlarmSlot", 0, hits)
            }
        }
        val vm = sources.getValue(sources.keys.single { it.endsWith("com/noop/ui/AppViewModel.kt") })
        val reconcile = vm.substringAfter("private fun reconcileStrapAlarm() {").substringBefore("\n    }\n")
        assertTrue("reconcileStrapAlarm must publish the slot it arms", "_strapAlarmSlot.value = slot" in reconcile)
        assertTrue("reconcileStrapAlarm must arm the published slot", "ble.armStrapAlarm(slot.epochSec)" in reconcile)
        val card = sources.getValue(sources.keys.single { it.endsWith("io/demonad/monolith/ui/MonolithSleepScreen.kt") })
            .substringAfter("private fun StrapAlarmCard(").substringBefore("\n}\n")
        assertTrue("StrapAlarmCard must read AppViewModel.strapAlarmSlot", "vm.strapAlarmSlot" in card)
    }

    private fun mainSources(): Map<String, String> {
        var root = java.io.File(System.getProperty("user.dir") ?: ".").canonicalFile
        repeat(4) {
            val dir = java.io.File(root, "android/app/src/main/java")
            if (dir.isDirectory) {
                return dir.walkTopDown().filter { it.isFile && it.extension == "kt" }
                    .associate { it.invariantSeparatorsPath to it.readText() }
            }
            root = root.parentFile ?: root
        }
        error("android/app/src/main/java not found - this test must not pass by default")
    }
}
