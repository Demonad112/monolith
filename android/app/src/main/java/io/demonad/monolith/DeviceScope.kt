package io.demonad.monolith

/**
 * MONOLITH device scope. MONOLITH targets WHOOP straps (4.0, 5.0 / MG) only for now. Upstream NOOP's
 * other sources (generic 0x180D heart-rate straps, FTMS gym equipment, and the experimental Oura,
 * Amazfit / Zepp, Mi Band and Garmin tier) stay in the tree so upstream syncs merge cleanly, but are
 * gated off here.
 *
 * Flip [NON_WHOOP_DEVICES] to `true` to restore upstream's full device list. Nothing is deleted, so
 * that is the only change needed.
 */
object DeviceScope {
    /** Off: the Add Device wizard offers only WHOOP, and a non-WHOOP registry row (for example one
     *  restored from a `.noopbak`) is never connected. */
    const val NON_WHOOP_DEVICES: Boolean = false
}
