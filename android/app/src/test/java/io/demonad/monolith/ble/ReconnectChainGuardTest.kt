package io.demonad.monolith.ble

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * BLE audit #4, #5, #8, #9: places where the automatic reconnect chain used to end with nothing scheduled.
 * Reads the client source, because each fix is a branch that needs a live radio to reach.
 */
class ReconnectChainGuardTest {

    private fun clientSource(): String {
        val rel = "android/app/src/main/java/com/noop/ble/WhoopBleClient.kt"
        val start = File(System.getProperty("user.dir") ?: ".").absoluteFile
        val f = generateSequence(start) { it.parentFile }.map { File(it, rel) }.firstOrNull { it.isFile }
        assertTrue("WhoopBleClient.kt not found walking up from $start", f != null)
        return f!!.readText()
    }

    @Test
    fun `a GATT throw stops auto-reconnect only for a dead radio or a revoked permission`() {
        val src = clientSource()
        assertTrue(src.contains("teardownAfterGattFailure(stopReconnect = adapter?.isEnabled != true || t is SecurityException)"))
        assertTrue(src.contains("if (stopReconnect) intentionalDisconnect = true"))
        assertEquals("no unconditional set left in the teardown",
            0, Regex("""handler\.removeCallbacks\(drainCccdRetryRunnable\)\s*\n\s*intentionalDisconnect = true""").findAll(src).count())
    }

    @Test
    fun `an automatic rescan that times out re-arms the backoff`() {
        val src = clientSource()
        assertTrue(src.contains("if (systemInitiatedScan && !intentionalDisconnect && !autoReconnectPausedForBondLoop)"))
        assertTrue("only a user Connect resets the backoff", src.contains("if (userInitiated) resetReconnectBackoff()"))
    }

    @Test
    fun `a failed discovery retries once, then drops the link`() {
        val src = clientSource()
        assertTrue(src.contains("onServiceDiscoveryFailed(g)"))
        assertTrue(src.contains("discoveryRetriedThisLink = false"))
    }

    @Test
    fun `a connect that produced no GATT client schedules the next attempt`() {
        assertTrue(clientSource().contains("connectGatt returned no client; retrying"))
    }
}
