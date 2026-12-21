package io.demonad.monolith.ble

import android.bluetooth.BluetoothAdapter
import org.junit.Assert.assertEquals
import org.junit.Test

/** BLE audit #7: the process-wide radio listener maps the same states the service's copy did. */
class RadioStateWatcherTest {

    @Test
    fun `turning off and off tear down, on resumes, the rest is ignored`() {
        assertEquals(RadioStateWatcher.Action.RADIO_OFF, RadioStateWatcher.actionFor(BluetoothAdapter.STATE_TURNING_OFF))
        assertEquals(RadioStateWatcher.Action.RADIO_OFF, RadioStateWatcher.actionFor(BluetoothAdapter.STATE_OFF))
        assertEquals(RadioStateWatcher.Action.RADIO_ON, RadioStateWatcher.actionFor(BluetoothAdapter.STATE_ON))
        assertEquals(RadioStateWatcher.Action.NONE, RadioStateWatcher.actionFor(BluetoothAdapter.STATE_TURNING_ON))
        assertEquals(RadioStateWatcher.Action.NONE, RadioStateWatcher.actionFor(BluetoothAdapter.ERROR))
    }
}
