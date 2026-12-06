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

@SuppressLint("MissingPermission")
class WhoopGattClient(private val context: Context) {

    companion object {
        private val CCCD_UUID: UUID = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")
        private val BACKOFF_DELAYS_MS = longArrayOf(2_000L, 4_000L, 8_000L, 16_000L, 30_000L, 60_000L)
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val bluetoothManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
    private val adapter: BluetoothAdapter? get() = bluetoothManager.adapter

    private val _status = MutableStateFlow(BleTelemetryStatus())
    val status: StateFlow<BleTelemetryStatus> = _status.asStateFlow()

    private val _frames = MutableSharedFlow<ParsedFrame>(extraBufferCapacity = 256)
    val frames: SharedFlow<ParsedFrame> = _frames.asSharedFlow()

    private var gatt: BluetoothGatt? = null
    private var activeFamily: DeviceFamily? = null
    private var targetMac: String? = null
    private var reconnectAttempt = 0
    private val notifyQueue = ArrayDeque<BluetoothGattCharacteristic>()
    private val reassembler = Reassembler()

    fun connect(macAddress: String, familyHint: DeviceFamily? = null) {
        targetMac = macAddress
        activeFamily = familyHint
        reconnectAttempt = 0
        openGatt(macAddress, autoConnect = true)
    }

    fun disconnect() {
        targetMac = null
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
                _status.value = _status.value.copy(state = BleConnectionState.DISCOVERING_GATT)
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

            if (detected == null) {
                _status.value = _status.value.copy(lastError = "No WHOOP 4.0 or 5.0 GATT service found")
                return
            }

            activeFamily = detected
            _status.value = _status.value.copy(
                family = detected,
                state = BleConnectionState.HANDSHAKING,
            )

            val service = gatt.getService(UUID.fromString(detected.serviceUuidString)) ?: return
            notifyQueue.clear()
            for (uuidStr in detected.characteristicUuidStrings) {
                if (uuidStr == detected.commandCharacteristicUuidString) continue
                val ch = service.getCharacteristic(UUID.fromString(uuidStr)) ?: continue
                notifyQueue.addLast(ch)
            }
            enableNextNotification(gatt)
        }

        override fun onDescriptorWrite(gatt: BluetoothGatt, descriptor: BluetoothGattDescriptor, status: Int) {
            if (notifyQueue.isNotEmpty()) {
                enableNextNotification(gatt)
            } else {
                sendHandshakeIfRequired(gatt)
            }
        }

        @Deprecated("Deprecated in Android 13+")
        override fun onCharacteristicChanged(gatt: BluetoothGatt, characteristic: BluetoothGattCharacteristic) {
            handleIncomingBytes(characteristic.value ?: return)
        }

        override fun onCharacteristicChanged(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            value: ByteArray,
        ) {
            handleIncomingBytes(value)
        }
    }

    private fun enableNextNotification(gatt: BluetoothGatt) {
        val ch = notifyQueue.removeFirstOrNull() ?: return
        gatt.setCharacteristicNotification(ch, true)
        val cccd = ch.getDescriptor(CCCD_UUID) ?: run {
            if (notifyQueue.isEmpty()) sendHandshakeIfRequired(gatt) else enableNextNotification(gatt)
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            gatt.writeDescriptor(cccd, BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE)
        } else {
            @Suppress("DEPRECATION")
            cccd.value = BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
            @Suppress("DEPRECATION")
            gatt.writeDescriptor(cccd)
        }
    }

    private fun sendHandshakeIfRequired(gatt: BluetoothGatt) {
        val fam = activeFamily ?: return
        val hello = fam.clientHello
        if (hello != null) {
            val service = gatt.getService(UUID.fromString(fam.serviceUuidString))
            val cmdChar = service?.getCharacteristic(UUID.fromString(fam.commandCharacteristicUuidString))
            if (cmdChar != null) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    gatt.writeCharacteristic(cmdChar, hello, BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT)
                } else {
                    @Suppress("DEPRECATION")
                    cmdChar.value = hello
                    @Suppress("DEPRECATION")
                    gatt.writeCharacteristic(cmdChar)
                }
            }
        }
        _status.value = _status.value.copy(state = BleConnectionState.STREAMING)
    }

    private fun handleIncomingBytes(bytes: ByteArray) {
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
