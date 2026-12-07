package com.edge.ble

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.bluetooth.BluetoothAdapter
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.edge.data.EdgeRepository
import com.edge.data.db.EdgeDatabase
import com.edge.protocol.BatterySample
import com.edge.protocol.CommandNumber
import com.edge.protocol.DeviceFamily
import com.edge.protocol.HrSample
import com.edge.protocol.RrInterval
import com.edge.protocol.Streams
import com.edge.protocol.extractStreams
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

object BleRuntimeBridge {
    private val _status = MutableStateFlow(BleTelemetryStatus())
    val status: StateFlow<BleTelemetryStatus> = _status.asStateFlow()

    private val _liveHrBpm = MutableStateFlow<Int?>(null)
    val liveHrBpm: StateFlow<Int?> = _liveHrBpm.asStateFlow()

    private val _liveBatteryPct = MutableStateFlow<Int?>(null)
    val liveBatteryPct: StateFlow<Int?> = _liveBatteryPct.asStateFlow()

    internal fun updateStatus(s: BleTelemetryStatus) {
        _status.value = s
    }

    internal fun updateLiveHr(bpm: Int) {
        _liveHrBpm.value = bpm
    }

    internal fun updateLiveBattery(pct: Int) {
        _liveBatteryPct.value = pct
    }
}

class WhoopSyncService : Service() {

    companion object {
        const val CHANNEL_ID = "monolith_ble_sync"
        const val NOTIFICATION_ID = 4050
        const val EXTRA_MAC_ADDRESS = "extra_mac_address"
        const val EXTRA_FAMILY = "extra_family"
        private const val WATCHDOG_WORK_NAME = "monolith_ble_watchdog"
        private const val PREFS_NAME = "monolith_ble_prefs"
        private const val RECOMPUTE_INTERVAL_MS = 10_000L
        private const val BACKFILL_IDLE_TIMEOUT_MS = 30_000L

        fun savePairedStrap(context: Context, macAddress: String, family: DeviceFamily?) {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
                .putString("paired_mac", macAddress)
                .putString("paired_family", family?.name)
                .apply()
        }

        fun getPairedMac(context: Context): String? =
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getString("paired_mac", null)

        fun start(context: Context, macAddress: String, family: DeviceFamily? = null) {
            savePairedStrap(context, macAddress, family)
            val intent = Intent(context, WhoopSyncService::class.java).apply {
                putExtra(EXTRA_MAC_ADDRESS, macAddress)
                if (family != null) putExtra(EXTRA_FAMILY, family.name)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
            scheduleWatchdog(context)
        }

        fun scheduleWatchdog(context: Context) {
            val request = PeriodicWorkRequestBuilder<SyncWatchdogWorker>(15, TimeUnit.MINUTES).build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                WATCHDOG_WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request,
            )
        }
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private lateinit var gattClient: WhoopGattClient
    private lateinit var repository: EdgeRepository
    private lateinit var backfiller: Backfiller
    private val backfillChannel = Channel<ByteArray>(Channel.UNLIMITED)
    private var backfillTimeoutJob: Job? = null
    private var lastRecomputeEpochMs = 0L

    override fun onCreate() {
        super.onCreate()
        ensureChannel()
        gattClient = WhoopGattClient(this)
        repository = EdgeRepository(EdgeDatabase.build(this))
        backfiller = Backfiller(
            repository = repository,
            deviceIdProvider = { gattClient.status.value.deviceAddress ?: "whoop-ble" },
            cursorStore = PrefsTrimCursorStore(this),
            ackTrim = { _, endData ->
                val ackPayload = ByteArray(1 + endData.size)
                ackPayload[0] = 0x01
                System.arraycopy(endData, 0, ackPayload, 1, endData.size)
                gattClient.sendCommand(CommandNumber.HISTORICAL_DATA_RESULT, ackPayload)
            },
            onChunkCommitted = {
                val deviceId = gattClient.status.value.deviceAddress ?: "whoop-ble"
                repository.recomputeToday(deviceId)
            },
            onComplete = {
                backfillTimeoutJob?.cancel()
                gattClient.setBackfilling(false)
                val deviceId = gattClient.status.value.deviceAddress ?: "whoop-ble"
                repository.recomputeToday(deviceId)
            },
        )

        // Single-consumer ordered drain so START / type-47 / END chunks never reorder
        serviceScope.launch {
            for (rawFrame in backfillChannel) {
                backfiller.family = gattClient.status.value.family ?: DeviceFamily.WHOOP4
                backfiller.clockRef = ClockRef.identityNow()
                backfiller.ingest(rawFrame)
                gattClient.setBackfilling(backfiller.isBackfilling)
                if (backfiller.isBackfilling) {
                    resetBackfillTimeout()
                }
            }
        }

        serviceScope.launch {
            gattClient.status.collect { st ->
                BleRuntimeBridge.updateStatus(st)
                if (st.state == BleConnectionState.DISCONNECTED) {
                    backfillTimeoutJob?.cancel()
                    backfiller.timeoutFired()
                }
                updateServiceNotification(st, BleRuntimeBridge.liveHrBpm.value)
            }
        }

        serviceScope.launch {
            gattClient.rawFrames.collect { rawFrame ->
                backfillChannel.trySend(rawFrame)
            }
        }

        serviceScope.launch {
            gattClient.liveSamples.collect { sample ->
                val deviceId = gattClient.status.value.deviceAddress ?: "whoop-ble"
                val tsSec = (sample.epochMs / 1000L).toInt()
                val streams = Streams()
                sample.hrBpm?.let { bpm ->
                    BleRuntimeBridge.updateLiveHr(bpm)
                    streams.hr.add(HrSample(tsSec, bpm))
                    updateServiceNotification(gattClient.status.value, bpm)
                }
                for (rr in sample.rrIntervalsMs) {
                    streams.rr.add(RrInterval(tsSec, rr))
                }
                sample.batteryPct?.let { pct ->
                    BleRuntimeBridge.updateLiveBattery(pct)
                    streams.battery.add(BatterySample(ts = tsSec, soc = pct.toDouble(), mv = null))
                }
                persistAndMaybeRecompute(deviceId, streams)
            }
        }

        serviceScope.launch {
            gattClient.frames.collect { frame ->
                val nowSec = (System.currentTimeMillis() / 1000L).toInt()
                val streams = extractStreams(listOf(frame), deviceClockRef = nowSec, wallClockRef = nowSec)
                val deviceId = gattClient.status.value.deviceAddress ?: "whoop-ble"
                streams.hr.lastOrNull()?.let {
                    BleRuntimeBridge.updateLiveHr(it.bpm)
                    updateServiceNotification(gattClient.status.value, it.bpm)
                }
                streams.battery.lastOrNull()?.soc?.roundToInt()?.coerceIn(0, 100)?.let {
                    BleRuntimeBridge.updateLiveBattery(it)
                }
                persistAndMaybeRecompute(deviceId, streams)
            }
        }
    }

    private fun resetBackfillTimeout() {
        backfillTimeoutJob?.cancel()
        backfillTimeoutJob = serviceScope.launch {
            delay(BACKFILL_IDLE_TIMEOUT_MS)
            if (backfiller.isBackfilling) {
                backfiller.timeoutFired()
                gattClient.setBackfilling(false)
            }
        }
    }

    private suspend fun persistAndMaybeRecompute(deviceId: String, streams: Streams) {
        if (streams.hr.isEmpty() && streams.rr.isEmpty() && streams.battery.isEmpty()) return
        repository.persistLiveStreams(deviceId, streams)

        val nowMs = System.currentTimeMillis()
        if (nowMs - lastRecomputeEpochMs >= RECOMPUTE_INTERVAL_MS) {
            lastRecomputeEpochMs = nowMs
            repository.recordDeviceSync(
                deviceId = deviceId,
                family = gattClient.status.value.family?.name ?: "WHOOP",
                macAddress = deviceId,
                name = gattClient.status.value.deviceName ?: "WHOOP Strap",
            )
            repository.recomputeToday(deviceId)
        }
    }

    private fun updateServiceNotification(st: BleTelemetryStatus, liveHr: Int?) {
        val nm = getSystemService(NotificationManager::class.java)
        val hrPart = liveHr?.let { "$it BPM • " } ?: ""
        val label = when (st.state) {
            BleConnectionState.BACKFILLING -> "${hrPart}Backfilling history (${backfiller.chunksCommitted} chunks) • ${st.packetsReceived} pkts"
            BleConnectionState.STREAMING -> "${hrPart}Connected (${st.family?.name ?: "WHOOP"}) • ${st.packetsReceived} pkts"
            BleConnectionState.CONNECTING -> "Reconnecting to ${st.deviceAddress ?: "WHOOP"}…"
            else -> "BLE ${st.state.name}"
        }
        nm.notify(NOTIFICATION_ID, buildNotification(label))
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val notification = buildNotification("WHOOP telemetry link active")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }

        val mac = intent?.getStringExtra(EXTRA_MAC_ADDRESS) ?: getPairedMac(this)
        val fam = intent?.getStringExtra(EXTRA_FAMILY)?.let { runCatching { DeviceFamily.valueOf(it) }.getOrNull() }
        if (!mac.isNullOrBlank()) {
            gattClient.connect(mac, fam)
        }
        return START_STICKY
    }

    override fun onDestroy() {
        backfillTimeoutJob?.cancel()
        backfillChannel.close()
        gattClient.disconnect()
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val mgr = getSystemService(NotificationManager::class.java)
            val channel = NotificationChannel(
                CHANNEL_ID,
                "MONOLITH BLE Telemetry Sync",
                NotificationManager.IMPORTANCE_MIN,
            ).apply {
                description = "Persistent silent notification keeping WHOOP BLE sync alive through Doze."
                setShowBadge(false)
            }
            mgr.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(statusText: String): Notification {
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_data_bluetooth)
            .setContentTitle("MONOLITH Telemetry")
            .setContentText(statusText)
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .build()
    }
}

class SyncWatchdogWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val mac = WhoopSyncService.getPairedMac(applicationContext)
        if (!mac.isNullOrBlank()) {
            WhoopSyncService.start(applicationContext, mac)
        }
        return Result.success()
    }
}

class BootCompletedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
            val mac = WhoopSyncService.getPairedMac(context)
            if (!mac.isNullOrBlank()) {
                WhoopSyncService.start(context, mac)
            }
        }
    }
}

class BluetoothStateReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == BluetoothAdapter.ACTION_STATE_CHANGED) {
            val state = intent.getIntExtra(BluetoothAdapter.EXTRA_STATE, BluetoothAdapter.ERROR)
            if (state == BluetoothAdapter.STATE_ON) {
                val mac = WhoopSyncService.getPairedMac(context)
                if (!mac.isNullOrBlank()) {
                    WhoopSyncService.start(context, mac)
                }
            }
        }
    }
}
