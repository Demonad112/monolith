package io.demonad.monolith.ble

import com.noop.ble.LiveState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.stateIn

/**
 * Runs [DataWithheldDetector] over the BLE client's live state and offload signals, once per process,
 * inside the client (so the transition line lands in the strap log whether or not a screen is open).
 * Screens read the result through `rememberDataWithheldState`, never by evaluating the detector themselves.
 */
object DataWithheldMonitor {
    fun verdicts(
        live: StateFlow<LiveState>,
        signals: StateFlow<DataWithheldSignals>,
        log: (String) -> Unit,
        scope: CoroutineScope,
    ): StateFlow<DataWithheldVerdict> {
        val transitions = DataWithheldTransitions()
        return combine(live, signals) { l, s ->
            val inputs = DataWithheldDetector.inputs(l, s)
            val verdict = DataWithheldDetector.evaluate(inputs)
            transitions.step(inputs, verdict)?.let(log)
            verdict
        }.distinctUntilChanged().stateIn(scope, SharingStarted.Eagerly, DataWithheldVerdict.CLEAR)
    }
}
