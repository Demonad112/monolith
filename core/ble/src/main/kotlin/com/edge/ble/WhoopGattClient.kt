package com.edge.ble

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.Context
import android.os.Build
import com.edge.protocol.CommandNumber
import com.edge.protocol.DeviceFamily
import com.edge.protocol.Framing
import com.edge.protocol.ParsedFrame
import com.edge.protocol.Reassembler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.UUID
import kotlin.math.roundToInt

enum class BleConnectionState {
    DISCONNECTED,
    SCANNING,
    CONNECTING,
    DISCOVERING_GATT,
    HANDSHAKING,
    BACKFILLING,
    STREAMING,
}

data class BleTelemetryStatus(
    val state: BleConnectionState = BleConnectionState.DISCONNECTED,
    val family: DeviceFamily? = null,
    val deviceAddress: String? = null,
    val deviceName: String? = null,
    val packetsReceived: Long = 0L,
    val crcErrors: Long = 0L,
    val lastPacketEpochMs: Long = 0L,
    val lastError: String? = null,
)

data class LiveBleSample(
    val epochMs: Long,
    val hrBpm: Int? = null,
    val rrIntervalsMs: List<Int> = emptyList(),
    val batteryPct: Int? = null,
)

@SuppressLint("MissingPermission")
class WhoopGattClient(private val context: Context) {

    companion object {
        private val CCCD_UUID: UUID = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")
        private val HRS_SERVICE_UUID: UUID = UUID.fromString("0000180d-0000-1000-8000-00805f9b34fb")
        private val HRS_MEASUREMENT_UUID: UUID = UUID.fromString("00002a37-0000-1000-8000-00805f9b34fb")
        private val BATTERY_SERVICE_UUID: UUID = UUID.fromString("0000180f-0000-1000-8000-00805f9b34fb")
        private val BATTERY_LEVEL_UUID: UUID = UUID.fromString("00002a19-0000-1000-8000-00805f9b34fb")
        private val BACKOFF_DELAYS_MS = longArrayOf(2_000L, 4_000L, 8_000L, 16_000L, 30_000L, 60_000L)
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val bluetoothManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
    private val adapter: BluetoothAdapter? get() = bluetoothManager.adapter

    private val _status = MutableStateFlow(BleTelemetryStatus())
    val status: StateFlow<BleTelemetryStatus> = _status.asStateFlow()

    private val _frames = MutableSharedFlow<ParsedFrame>(extraBufferCapacity = 256)
    val frames: SharedFlow<ParsedFrame> = _frames.asSharedFlow()

    private val _liveSamples = MutableSharedFlow<LiveBleSample>(extraBufferCapacity = 256)
    val liveSamples: SharedFlow<LiveBleSample> = _liveSamples.asSharedFlow()

    private var gatt: BluetoothGatt? = null
    private var activeFamily: DeviceFamily? = null
    private var targetMac: String? = null
    private var reconnectAttempt = 0
    private val notifyQueue = ArrayDeque<BluetoothGattCharacteristic>()
    private val writeQueue = ArrayDeque<Pair<BluetoothGattCharacteristic, ByteArray>>()
    private var pendingBatteryReadChar: BluetoothGattCharacteristic? = null
    private val reassembler = Reassembler()

    fun connect(macAddress: String, familyHint: DeviceFamily? = null) {
        targetMac = macAddress
        activeFamily = familyHint
        reconnectAttempt = 0
        openGatt(macAddress, autoConnect = false)
    }

    fun disconnect() {
        targetMac = null
        notifyQueue.clear()
        writeQueue.clear()
        pendingBatteryReadChar = null
        gatt?.disconnect()
        gatt?.close()
        gatt = null
        _status.value = _status.value.copy(state = BleConnectionState.DISCONNECTED)
    }

    private fun openGatt(macAddress: String, autoConnect: Boolean) {
        val btAdapter = adapter ?: run {
            _status.value = _status.value.copy(lastError = "Bluetooth adapter unavailable")
            return
        }
        val device: BluetoothDevice = try {
            btAdapter.getRemoteDevice(macAddress)
        } catch (e: IllegalArgumentException) {
            _status.value = _status.value.copy(lastError = "Invalid MAC: $macAddress")
            return
        }

        _status.value = _status.value.copy(
            state = BleConnectionState.CONNECTING,
            deviceAddress = macAddress,
            deviceName = device.name ?: "WHOOP Strap",
            lastError = null,
        )

        gatt?.close()
        gatt = device.connectGatt(context, autoConnect, gattCallback, BluetoothDevice.TRANSPORT_LE)
    }

    private fun scheduleReconnect() {
        val mac = targetMac ?: return
        val delayMs = BACKOFF_DELAYS_MS[reconnectAttempt.coerceAtMost(BACKOFF_DELAYS_MS.lastIndex)]
        reconnectAttempt++
        scope.launch {
            delay(delayMs)
            if (targetMac == mac && _status.value.state == BleConnectionState.DISCONNECTED) {
                openGatt(mac, autoConnect = true)
            }
        }
    }

    private val gattCallback = object : BluetoothGattCallback() {
        override fun onConnectionStateChange(gatt: BluetoothGatt, status: Int, newState: Int) {
            if (newState == BluetoothProfile.STATE_CONNECTED && status == BluetoothGatt.GATT_SUCCESS) {
                reconnectAttempt = 0
                _status.value = _status.value.copy(state = BleConnectionState.DISCOVERING_GATT, lastError = null)
                gatt.requestMtu(247)
            } else {
                _status.value = _status.value.copy(
                    state = BleConnectionState.DISCONNECTED,
                    lastError = if (status != BluetoothGatt.GATT_SUCCESS) "GATT status=$status" else null,
                )
                gatt.close()
                scheduleReconnect()
            }
        }

        override fun onMtuChanged(gatt: BluetoothGatt, mtu: Int, status: Int) {
            gatt.discoverServices()
        }

        override fun onServicesDiscovered(gatt: BluetoothGatt, status: Int) {
            if (status != BluetoothGatt.GATT_SUCCESS) {
                _status.value = _status.value.copy(lastError = "Service discovery failed: $status")
                return
            }

            val detected = DeviceFamily.entries.firstOrNull { fam ->
                gatt.getService(UUID.fromString(fam.serviceUuidString)) != null
            } ?: activeFamily

            activeFamily = detected
            notifyQueue.clear()
            writeQueue.clear()
            pendingBatteryReadChar = null

            // 1. Standard BLE Heart Rate Service (0x180D / 0x2A37) — live 1 Hz HR + R-R on WHOOP 4.0 & 5.0
            gatt.getService(HRS_SERVICE_UUID)
                ?.getCharacteristic(HRS_MEASUREMENT_UUID)
                ?.let { notifyQueue.addLast(it) }

            // 2. Standard BLE Battery Service (0x180F / 0x2A19) — notify + initial read
            gatt.getService(BATTERY_SERVICE_UUID)
                ?.getCharacteristic(BATTERY_LEVEL_UUID)
                ?.let { battChar ->
                    pendingBatteryReadChar = battChar
                    if ((battChar.properties and BluetoothGattCharacteristic.PROPERTY_NOTIFY) != 0) {
                        notifyQueue.addLast(battChar)
                    }
                }

            // 3. Proprietary WHOOP 4.0 / 5.0 telemetry characteristics
            if (detected != null) {
                val service = gatt.getService(UUID.fromString(detected.serviceUuidString))
                if (service != null) {
                    for (uuidStr in detected.characteristicUuidStrings) {
                        if (uuidStr == detected.commandCharacteristicUuidString) continue
                        val ch = service.getCharacteristic(UUID.fromString(uuidStr)) ?: continue
                        notifyQueue.addLast(ch)
                    }
                }
            }

            if (notifyQueue.isEmpty() && pendingBatteryReadChar == null) {
                _status.value = _status.value.copy(lastError = "No WHOOP or standard BLE HR service found")
                return
            }

            _status.value = _status.value.copy(
                family = detected,
                state = BleConnectionState.HANDSHAKING,
            )

            if (notifyQueue.isNotEmpty()) {
                enableNextNotification(gatt)
            } else {
                queueHandshakeCommands(gatt)
            }
        }

        override fun onDescriptorWrite(gatt: BluetoothGatt, descriptor: BluetoothGattDescriptor, status: Int) {
            if (notifyQueue.isNotEmpty()) {
                enableNextNotification(gatt)
            } else {
                queueHandshakeCommands(gatt)
            }
        }

        override fun onCharacteristicWrite(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            status: Int,
        ) {
            drainNextCommandOrReadBattery(gatt)
        }

        @Deprecated("Deprecated in Android 13+")
        override fun onCharacteristicRead(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            status: Int,
        ) {
            if (status == BluetoothGatt.GATT_SUCCESS && characteristic.uuid == BATTERY_LEVEL_UUID) {
                handleBatteryBytes(characteristic.value ?: return)
            }
        }

        override fun onCharacteristicRead(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            value: ByteArray,
            status: Int,
        ) {
            if (status == BluetoothGatt.GATT_SUCCESS && characteristic.uuid == BATTERY_LEVEL_UUID) {
                handleBatteryBytes(value)
            }
        }

        @Deprecated("Deprecated in Android 13+")
        override fun onCharacteristicChanged(gatt: BluetoothGatt, characteristic: BluetoothGattCharacteristic) {
            handleCharacteristicUpdate(characteristic.uuid, characteristic.value ?: return)
        }

        override fun onCharacteristicChanged(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            value: ByteArray,
        ) {
            handleCharacteristicUpdate(characteristic.uuid, value)
        }
    }

    private fun enableNextNotification(gatt: BluetoothGatt) {
        val ch = notifyQueue.removeFirstOrNull() ?: run {
            queueHandshakeCommands(gatt)
            return
        }
        gatt.setCharacteristicNotification(ch, true)
        val cccd = ch.getDescriptor(CCCD_UUID) ?: run {
            if (notifyQueue.isEmpty()) queueHandshakeCommands(gatt) else enableNextNotification(gatt)
            return
        }
        val enableValue = if ((ch.properties and BluetoothGattCharacteristic.PROPERTY_INDICATE) != 0 &&
            (ch.properties and BluetoothGattCharacteristic.PROPERTY_NOTIFY) == 0
        ) {
            BluetoothGattDescriptor.ENABLE_INDICATION_VALUE
        } else {
            BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            gatt.writeDescriptor(cccd, enableValue)
        } else {
            @Suppress("DEPRECATION")
            cccd.value = enableValue
            @Suppress("DEPRECATION")
            gatt.writeDescriptor(cccd)
        }
    }

    private fun queueHandshakeCommands(gatt: BluetoothGatt) {
        val fam = activeFamily
        if (fam != null) {
            val service = gatt.getService(UUID.fromString(fam.serviceUuidString))
            val cmdChar = service?.getCharacteristic(UUID.fromString(fam.commandCharacteristicUuidString))
            if (cmdChar != null) {
                fam.clientHello?.let { writeQueue.addLast(cmdChar to it) }
                if (fam == DeviceFamily.WHOOP4) {
                    writeQueue.addLast(
                        cmdChar to Framing.buildCommand(CommandNumber.TOGGLE_REALTIME_HR, byteArrayOf(1), seq = 1),
                    )
                    writeQueue.addLast(
                        cmdChar to Framing.buildCommand(CommandNumber.GET_BATTERY_LEVEL, byteArrayOf(0), seq = 2),
                    )
                }
            }
        }
        _status.value = _status.value.copy(state = BleConnectionState.STREAMING)
        drainNextCommandOrReadBattery(gatt)
    }

    private fun drainNextCommandOrReadBattery(gatt: BluetoothGatt) {
        val next = writeQueue.removeFirstOrNull()
        if (next != null) {
            val (cmdChar, payload) = next
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                gatt.writeCharacteristic(cmdChar, payload, BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT)
            } else {
                @Suppress("DEPRECATION")
                cmdChar.value = payload
                @Suppress("DEPRECATION")
                gatt.writeCharacteristic(cmdChar)
            }
            return
        }
        val batt = pendingBatteryReadChar
        if (batt != null) {
            pendingBatteryReadChar = null
            gatt.readCharacteristic(batt)
        }
    }

    private fun handleCharacteristicUpdate(uuid: UUID, bytes: ByteArray) {
        when (uuid) {
            HRS_MEASUREMENT_UUID -> handleStandardHrsBytes(bytes)
            BATTERY_LEVEL_UUID -> handleBatteryBytes(bytes)
            else -> handleWhoopProprietaryBytes(bytes)
        }
    }

    private fun handleStandardHrsBytes(bytes: ByteArray) {
        if (bytes.size < 2) return
        val flags = bytes[0].toInt() and 0xFF
        val isUint16Hr = (flags and 0x01) != 0
        var offset = 1
        val bpm = if (isUint16Hr) {
            if (bytes.size < 3) return
            val v = (bytes[offset].toInt() and 0xFF) or ((bytes[offset + 1].toInt() and 0xFF) shl 8)
            offset += 2
            v
        } else {
            val v = bytes[offset].toInt() and 0xFF
            offset += 1
            v
        }

        // Skip Energy Expended (2 bytes) if present
        if ((flags and 0x08) != 0) {
            offset += 2
        }

        // Parse R-R intervals (units of 1/1024 s) if present
        val rrs = ArrayList<Int>()
        if ((flags and 0x10) != 0) {
            while (offset + 1 < bytes.size) {
                val raw = (bytes[offset].toInt() and 0xFF) or ((bytes[offset + 1].toInt() and 0xFF) shl 8)
                offset += 2
                val rrMs = ((raw * 1000.0) / 1024.0).roundToInt()
                if (rrMs in 250..2500) rrs.add(rrMs)
            }
        }

        val nowMs = System.currentTimeMillis()
        _status.value = _status.value.copy(
            packetsReceived = _status.value.packetsReceived + 1,
            lastPacketEpochMs = nowMs,
        )
        if (bpm in 25..240) {
            _liveSamples.tryEmit(LiveBleSample(epochMs = nowMs, hrBpm = bpm, rrIntervalsMs = rrs))
        }
    }

    private fun handleBatteryBytes(bytes: ByteArray) {
        if (bytes.isEmpty()) return
        val pct = (bytes[0].toInt() and 0xFF).coerceIn(0, 100)
        val nowMs = System.currentTimeMillis()
        _status.value = _status.value.copy(
            packetsReceived = _status.value.packetsReceived + 1,
            lastPacketEpochMs = nowMs,
        )
        _liveSamples.tryEmit(LiveBleSample(epochMs = nowMs, batteryPct = pct))
    }

    private fun handleWhoopProprietaryBytes(bytes: ByteArray) {
        val fam = activeFamily ?: DeviceFamily.WHOOP4
        val assembledFrames = reassembler.feed(bytes)
        for (rawFrame in assembledFrames) {
            val parsed = Framing.parseFrame(rawFrame, fam)
            if (parsed.ok && parsed.crcOk != false) {
                _status.value = _status.value.copy(
                    packetsReceived = _status.value.packetsReceived + 1,
                    lastPacketEpochMs = System.currentTimeMillis(),
                )
                _frames.tryEmit(parsed)
            } else {
                _status.value = _status.value.copy(crcErrors = _status.value.crcErrors + 1)
            }
        }
    }
}
