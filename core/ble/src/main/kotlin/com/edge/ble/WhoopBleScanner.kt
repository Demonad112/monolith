package com.edge.ble

import android.annotation.SuppressLint
import android.bluetooth.BluetoothManager
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.os.ParcelUuid
import com.edge.protocol.DeviceFamily
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID

data class ScannedWhoopDevice(
    val macAddress: String,
    val name: String,
    val rssi: Int,
    val family: DeviceFamily?,
)

@SuppressLint("MissingPermission")
class WhoopBleScanner(context: Context) {

    private val bluetoothManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
    private val whoop4Uuid = ParcelUuid(UUID.fromString(DeviceFamily.WHOOP4.serviceUuidString))
    private val whoop5Uuid = ParcelUuid(UUID.fromString(DeviceFamily.WHOOP5.serviceUuidString))

    private val _scanning = MutableStateFlow(false)
    val scanning: StateFlow<Boolean> = _scanning.asStateFlow()

    private val _devices = MutableStateFlow<List<ScannedWhoopDevice>>(emptyList())
    val devices: StateFlow<List<ScannedWhoopDevice>> = _devices.asStateFlow()

    private val seen = LinkedHashMap<String, ScannedWhoopDevice>()

    private val callback = object : ScanCallback() {
        override fun onScanResult(callbackType: Int, result: ScanResult) {
            val device = result.device ?: return
            val name = result.scanRecord?.deviceName ?: device.name ?: ""
            val uuids = result.scanRecord?.serviceUuids.orEmpty()

            val family = when {
                uuids.contains(whoop5Uuid) -> DeviceFamily.WHOOP5
                uuids.contains(whoop4Uuid) -> DeviceFamily.WHOOP4
                name.contains("WHOOP", ignoreCase = true) -> null
                else -> return
            }

            val mac = device.address ?: return
            seen[mac] = ScannedWhoopDevice(
                macAddress = mac,
                name = name.ifBlank { "WHOOP Strap" },
                rssi = result.rssi,
                family = family,
            )
            _devices.value = seen.values.sortedByDescending { it.rssi }
        }
    }

    fun startScan() {
        val scanner = bluetoothManager.adapter?.bluetoothLeScanner ?: return
        seen.clear()
        _devices.value = emptyList()
        _scanning.value = true
        val settings = ScanSettings.Builder()
            .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
            .build()
        scanner.startScan(null, settings, callback)
    }

    fun stopScan() {
        if (!_scanning.value) return
        bluetoothManager.adapter?.bluetoothLeScanner?.stopScan(callback)
        _scanning.value = false
    }
}
