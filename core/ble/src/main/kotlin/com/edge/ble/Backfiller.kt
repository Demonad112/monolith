package com.edge.ble

import android.content.Context
import com.edge.data.EdgeRepository
import com.edge.protocol.DeviceFamily
import com.edge.protocol.Framing
import com.edge.protocol.HistoricalMeta
import com.edge.protocol.classifyHistoricalMeta
import com.edge.protocol.extractHistoricalStreams
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Historical-offload state machine ported from NOOP's Backfiller.
 *
 * Enforces the local safe-trim invariant on every HISTORY_END chunk:
 *   1. Decode accumulated type-47 records -> persist to Room (durable)
 *   2. Persist `strap_trim` cursor synchronously to SharedPreferences
 *   3. Ack trim to the strap via HISTORICAL_DATA_RESULT (0x01 + 8-byte endData)
 */
class Backfiller(
    private val repository: EdgeRepository,
    private val deviceIdProvider: () -> String,
    private val cursorStore: TrimCursorStore,
    private val ackTrim: (trim: Long, endData: ByteArray) -> Unit,
    private val onChunkCommitted: suspend (chunksCommitted: Int) -> Unit = {},
    private val onComplete: suspend () -> Unit = {},
    var clockRef: ClockRef = ClockRef.identityNow(),
    var family: DeviceFamily = DeviceFamily.WHOOP4,
) {
    @Volatile
    var isBackfilling = false
        private set

    @Volatile
    var chunksCommitted = 0
        private set

    private val mutex = Mutex()
    private val chunkLock = Any()
    private val chunk = ArrayList<ByteArray>()
    private var chunkOpen = false

    fun begin() {
        isBackfilling = true
        chunksCommitted = 0
        synchronized(chunkLock) {
            chunk.clear()
            chunkOpen = true
        }
    }

    suspend fun ingest(frame: ByteArray) {
        mutex.withLock {
            when (val meta = classifyHistoricalMeta(Framing.parseFrame(frame, family))) {
                is HistoricalMeta.Start -> {
                    isBackfilling = true
                    synchronized(chunkLock) {
                        chunk.clear()
                        chunkOpen = true
                    }
                }
                is HistoricalMeta.End -> finishChunk(meta.trim, frame)
                is HistoricalMeta.Complete -> {
                    isBackfilling = false
                    synchronized(chunkLock) {
                        chunk.clear()
                        chunkOpen = false
                    }
                    onComplete()
                }
                is HistoricalMeta.Other -> synchronized(chunkLock) {
                    if (chunkOpen) chunk.add(frame)
                }
            }
        }
    }

    private suspend fun finishChunk(trim: Long, endFrame: ByteArray) {
        val endData = endData(endFrame) ?: return
        val frames = synchronized(chunkLock) {
            val snapshot = ArrayList(chunk)
            chunk.clear()
            snapshot
        }

        if (frames.isNotEmpty()) {
            val ref = clockRef
            val decoded = extractHistoricalStreams(frames, ref.device, ref.wall, family)
            try {
                repository.persistHistoricalBatch(deviceIdProvider(), decoded)
            } catch (_: Throwable) {
                return
            }
        }

        try {
            cursorStore.set(STRAP_TRIM_CURSOR, trim)
        } catch (_: Throwable) {
            return
        }

        chunksCommitted++
        ackTrim(trim, endData)
        onChunkCommitted(chunksCommitted)
    }

    fun timeoutFired() {
        isBackfilling = false
        synchronized(chunkLock) {
            chunk.clear()
            chunkOpen = false
        }
    }

    companion object {
        const val STRAP_TRIM_CURSOR = "strap_trim"

        fun endData(frame: ByteArray): ByteArray? {
            if (frame.size < 25) return null
            return frame.copyOfRange(17, 25)
        }
    }
}

data class ClockRef(val device: Int, val wall: Int) {
    companion object {
        fun identityNow(): ClockRef {
            val now = (System.currentTimeMillis() / 1000L).toInt()
            return ClockRef(device = now, wall = now)
        }
    }
}

interface TrimCursorStore {
    suspend fun set(name: String, value: Long)
    suspend fun get(name: String): Long?
}

class PrefsTrimCursorStore(context: Context) : TrimCursorStore {
    private val prefs = context.applicationContext
        .getSharedPreferences("monolith_backfill_cursors", Context.MODE_PRIVATE)

    override suspend fun set(name: String, value: Long) {
        prefs.edit().putLong(name, value).commit()
    }

    override suspend fun get(name: String): Long? =
        if (prefs.contains(name)) prefs.getLong(name, 0L) else null
}
