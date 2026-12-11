package io.demonad.monolith.automation

import io.demonad.monolith.automation.TaskerBridge.Verdict
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class TaskerBridgeTest {
    private val tok = "0123456789abcdef0123456789abcdef"

    private fun d(enabled: Boolean = true, given: String? = tok, loops: Int? = null, now: Long = 10_000, last: Long? = null) =
        TaskerBridge.decide(enabled, tok, given, loops, now, last)

    @Test fun disabledByDefaultRefusesEvenAValidToken() {
        assertEquals(Verdict.DISABLED, d(enabled = false).verdict)
    }

    @Test fun wrongMissingOrEmptyTokenIsRefused() {
        assertEquals(Verdict.BAD_TOKEN, d(given = "nope").verdict)
        assertEquals(Verdict.BAD_TOKEN, d(given = null).verdict)
        assertEquals(Verdict.BAD_TOKEN, TaskerBridge.decide(true, "", "", null, 0, null).verdict)
        assertEquals(Verdict.BAD_TOKEN, d(given = tok.uppercase()).verdict)
    }

    @Test fun validTokenAccepts() {
        assertEquals(Verdict.ACCEPT, d().verdict)
    }

    @Test fun rateLimitIsOneAndAHalfSeconds() {
        assertEquals(Verdict.RATE_LIMITED, d(now = 11_499, last = 10_000).verdict)
        assertEquals(Verdict.ACCEPT, d(now = 11_500, last = 10_000).verdict)
        // A clock that stepped backwards does not lock the bridge out.
        assertEquals(Verdict.ACCEPT, d(now = 5_000, last = 10_000).verdict)
    }

    @Test fun loopsClampToOneToThree() {
        assertEquals(1, d(loops = null).loops)
        assertEquals(1, d(loops = 0).loops)
        assertEquals(1, d(loops = -4).loops)
        assertEquals(3, d(loops = 255).loops)
        assertEquals(2, d(loops = 2).loops)
    }

    @Test fun tokensAre128BitHexAndDistinct() {
        val a = TaskerBridge.newToken()
        val b = TaskerBridge.newToken()
        assertTrue(a.matches(Regex("[0-9a-f]{32}")))
        assertNotEquals(a, b)
        assertFalse(TaskerBridge.tokenEquals(a, b))
    }

    /** The bridge reaches the strap through the curated buzz only; no other BLE command. */
    @Test fun inboundPathCallsOnlyTheCuratedBuzz() {
        val root = generateSequence(File("").absoluteFile) { it.parentFile }.first { File(it, "app/src/main").exists() }
        val src = File(root, "app/src/main/java/io/demonad/monolith/automation/TaskerBridge.kt").readText()
        val bleCalls = Regex("""ble\.(\w+)\(""").findAll(src).map { it.groupValues[1] }.toSet()
        assertEquals(setOf("buzz", "externalLog"), bleCalls)
    }
}
