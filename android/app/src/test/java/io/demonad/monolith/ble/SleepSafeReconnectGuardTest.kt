package io.demonad.monolith.ble

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * BLE audit #1 and #2: the overnight reconnect must not wait on a timer that stops in CPU suspend, and an
 * OEM kill must not end the connection. Both paths need a sleeping phone or a killed process to reach,
 * so this pins the source.
 */
class SleepSafeReconnectGuardTest {

    private fun source(rel: String): String {
        val start = File(System.getProperty("user.dir") ?: ".").absoluteFile
        val f = generateSequence(start) { it.parentFile }.map { File(it, rel) }.firstOrNull { it.isFile }
        assertTrue("$rel not found walking up from $start", f != null)
        return f!!.readText()
    }

    @Test
    fun `a drop with the screen off hands the reconnect to the controller at once`() {
        val src = source("android/app/src/main/java/com/noop/ble/WhoopBleClient.kt")
        assertTrue(src.contains("if (!aclHeld && phoneAsleep()) {"))
        assertTrue(src.contains("scheduleReconnect(0L) { connectToDevice(dev, autoConnect = true) }"))
    }

    @Test
    fun `the connection service is sticky and reconnects on a restart`() {
        val src = source("android/app/src/main/java/com/noop/ble/WhoopConnectionService.kt")
        assertTrue(src.contains("return START_STICKY"))
        assertFalse("the main return is no longer NOT_STICKY",
            src.contains("re-establishes it. Resurrecting would only show"))
        assertTrue(src.contains("val stickyRestart = intent == null"))
        assertTrue(src.contains("ble.reconnectToAddress(saved.first, saved.second)"))
    }
}
