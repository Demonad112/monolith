package io.demonad.monolith.ble

import android.bluetooth.BluetoothAdapter
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.core.content.ContextCompat

/**
 * MONOLITH (BLE audit #7): listens for the Bluetooth radio turning off and on for the whole life of the
 * process. Upstream registers this listener only inside `WhoopConnectionService`, so with "Keep connected
 * in background" off (or the foreground service refused) a radio off left the orphaned link up (#314) and
 * a radio on never resumed. Both client handlers are idempotent, so the service's own copy, when it also
 * runs, is harmless; [active] lets the service skip it anyway.
 */
object RadioStateWatcher {

    /** True once the process-wide receiver is registered. */
    @Volatile
    var active: Boolean = false
        private set

    /** Pure mapping of `EXTRA_STATE` to the client call, so it unit-tests without a Context. */
    enum class Action { RADIO_OFF, RADIO_ON, NONE }

    fun actionFor(state: Int): Action = when (state) {
        BluetoothAdapter.STATE_TURNING_OFF, BluetoothAdapter.STATE_OFF -> Action.RADIO_OFF
        BluetoothAdapter.STATE_ON -> Action.RADIO_ON
        else -> Action.NONE
    }

    /** Register once on the application context. Never throws; a failure leaves the service's copy in charge. */
    @Synchronized
    fun register(appContext: Context, onRadioOff: () -> Unit, onRadioOn: () -> Unit) {
        if (active) return
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                if (intent?.action != BluetoothAdapter.ACTION_STATE_CHANGED) return
                when (actionFor(intent.getIntExtra(BluetoothAdapter.EXTRA_STATE, BluetoothAdapter.ERROR))) {
                    Action.RADIO_OFF -> onRadioOff()
                    Action.RADIO_ON -> onRadioOn()
                    Action.NONE -> Unit
                }
            }
        }
        runCatching {
            ContextCompat.registerReceiver(
                appContext,
                receiver,
                IntentFilter(BluetoothAdapter.ACTION_STATE_CHANGED),
                ContextCompat.RECEIVER_NOT_EXPORTED,
            )
        }.onSuccess { active = true }
    }
}
