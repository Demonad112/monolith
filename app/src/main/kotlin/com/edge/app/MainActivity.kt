package com.edge.app

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.MonitorHeart
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.health.connect.client.PermissionController
import com.edge.app.ui.screens.CockpitScreen
import com.edge.app.ui.screens.SettingsScreen
import com.edge.app.ui.screens.SleepScreen
import com.edge.app.ui.screens.TelemetryInspectorScreen
import com.edge.app.ui.screens.WorkoutsScreen
import com.edge.app.ui.theme.EdgeColors
import com.edge.app.ui.theme.EdgeTheme
import com.edge.ble.BleRuntimeBridge
import com.edge.ble.WhoopSyncService
import com.edge.integrations.healthconnect.HealthConnectExporter
import com.edge.integrations.kwgt.KwgtTaskerBroadcaster
import com.edge.integrations.widgets.EdgeWidgetRefresher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val container = (application as EdgeApplication).container

        setContent {
            EdgeTheme {
                EdgeRootScaffold(container = container, activity = this)
            }
        }
    }
}

@Composable
private fun EdgeRootScaffold(container: AppContainer, activity: MainActivity) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    val dailyMetrics by container.dao.observeRecentDailyMetrics(90).collectAsState(initial = emptyList())
    val sleeps by container.dao.observeRecentSleeps(30).collectAsState(initial = emptyList())
    val workouts by container.dao.observeRecentWorkouts(30).collectAsState(initial = emptyList())
    val battery by container.dao.observeLatestBattery().collectAsState(initial = null)
    val bleStatus by BleRuntimeBridge.status.collectAsState()
    val liveHr by BleRuntimeBridge.liveHrBpm.collectAsState()
    val isScanning by container.bleScanner.scanning.collectAsState()
    val scannedDevices by container.bleScanner.devices.collectAsState()
    val now = remember { System.currentTimeMillis() }
    val intradayHr by container.dao.observeHrRange(now - 86_400_000L, now).collectAsState(initial = emptyList())

    val blePermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { granted ->
        if (granted.values.all { it }) {
            container.bleScanner.startScan()
            statusMessage = "Scanning for nearby WHOOP 4.0 / 5.0 straps…"
        } else {
            statusMessage = "Bluetooth permissions are required to scan for WHOOP straps."
        }
    }

    val hcPermLauncher = rememberLauncherForActivityResult(
        PermissionController.createRequestPermissionResultContract(),
    ) { granted ->
        if (granted.containsAll(HealthConnectExporter.WRITE_PERMISSIONS)) {
            scope.launch(Dispatchers.IO) {
                val count = container.healthConnectExporter.syncRecent(14)
                withContext(Dispatchers.Main) {
                    statusMessage = "Synced $count deduplicated records to Health Connect."
                }
            }
        } else {
            statusMessage = "Health Connect write permissions not granted."
        }
    }

    val zipImportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch(Dispatchers.IO) {
                val res = activity.contentResolver.openInputStream(uri)?.use { container.csvImporter.importZip(it) }
                EdgeWidgetRefresher.refreshAll(activity)
                withContext(Dispatchers.Main) {
                    statusMessage = if (res != null) {
                        "Imported ${res.dailyMetricsImported} days, ${res.sleepsImported} sleeps, ${res.workoutsImported} workouts."
                    } else {
                        "Could not read selected file."
                    }
                }
            }
        }
    }

    val csvExportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) scope.launch(Dispatchers.IO) {
            activity.contentResolver.openOutputStream(uri)?.use { container.dataExporter.exportDailyCsv(it, 90) }
            withContext(Dispatchers.Main) { statusMessage = "Exported 90-day CSV telemetry." }
        }
    }
    val jsonExportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) scope.launch(Dispatchers.IO) {
            activity.contentResolver.openOutputStream(uri)?.use { container.dataExporter.exportJsonDump(it, 90) }
            withContext(Dispatchers.Main) { statusMessage = "Exported JSON telemetry dump." }
        }
    }
    val sqliteExportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        if (uri != null) scope.launch(Dispatchers.IO) {
            activity.contentResolver.openOutputStream(uri)?.use { container.dataExporter.exportSqliteBackup(activity.cacheDir, it) }
            withContext(Dispatchers.Main) { statusMessage = "Exported hot SQLite backup (.db)." }
        }
    }
    val pdfExportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        if (uri != null) scope.launch(Dispatchers.IO) {
            activity.contentResolver.openOutputStream(uri)?.use { container.dataExporter.exportPdfReport(it, 30) }
            withContext(Dispatchers.Main) { statusMessage = "Exported 30-day printable PDF report." }
        }
    }

    val tabs = listOf(
        "Cockpit" to Icons.Default.Speed,
        "Sleep" to Icons.Default.Bedtime,
        "Raw" to Icons.Default.MonitorHeart,
        "Workouts" to Icons.Default.FitnessCenter,
        "Settings" to Icons.Default.Settings,
    )

    Scaffold(
        containerColor = EdgeColors.OledBlack,
        bottomBar = {
            NavigationBar(containerColor = EdgeColors.SurfaceCard) {
                tabs.forEachIndexed { idx, (label, icon) ->
                    NavigationBarItem(
                        selected = selectedTab == idx,
                        onClick = { selectedTab = idx },
                        icon = { Icon(icon, contentDescription = label) },
                        label = { Text(label) },
                    )
                }
            }
        },
    ) { innerPadding ->
        Box(modifier = Modifier.padding(innerPadding)) {
            when (selectedTab) {
                0 -> CockpitScreen(dailyMetrics, battery?.percent, bleStatus, liveHr, BuildConfig.IS_DEMO)
                1 -> SleepScreen(sleeps, dailyMetrics)
                2 -> TelemetryInspectorScreen(intradayHr)
                3 -> WorkoutsScreen(workouts)
                4 -> SettingsScreen(
                    bleStatus = bleStatus,
                    isScanning = isScanning,
                    scannedDevices = scannedDevices,
                    statusMessage = statusMessage,
                    onStartScan = {
                        val perms = buildList {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                add(Manifest.permission.BLUETOOTH_SCAN)
                                add(Manifest.permission.BLUETOOTH_CONNECT)
                            } else {
                                add(Manifest.permission.ACCESS_FINE_LOCATION)
                            }
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                add(Manifest.permission.POST_NOTIFICATIONS)
                            }
                        }.toTypedArray()
                        blePermLauncher.launch(perms)
                    },
                    onPairDevice = { dev ->
                        container.bleScanner.stopScan()
                        WhoopSyncService.start(activity, dev.macAddress, dev.family)
                        statusMessage = "Pairing & starting Doze-proof BLE service for ${dev.name} (${dev.macAddress})."
                    },
                    onRequestBatteryExemption = {
                        val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                            data = Uri.parse("package:${activity.packageName}")
                        }
                        runCatching { activity.startActivity(intent) }
                    },
                    onImportWhoopZip = { zipImportLauncher.launch(arrayOf("application/zip", "application/octet-stream")) },
                    onExportCsv = { csvExportLauncher.launch("monolith_telemetry_90d.csv") },
                    onExportJson = { jsonExportLauncher.launch("monolith_telemetry_90d.json") },
                    onExportSqlite = { sqliteExportLauncher.launch("monolith_backup.db") },
                    onExportPdf = { pdfExportLauncher.launch("monolith_report_30d.pdf") },
                    onTriggerKwgtBroadcast = {
                        dailyMetrics.firstOrNull()?.let { latest ->
                            KwgtTaskerBroadcaster.broadcast(
                                context = activity,
                                metric = latest,
                                batteryPct = battery?.percent ?: 0,
                                liveHrBpm = liveHr ?: intradayHr.lastOrNull()?.bpm,
                                lastSyncEpochMs = System.currentTimeMillis(),
                            )
                            statusMessage = "Broadcasted live variables to KWGT (\$br(edge, ...)\$) & Tasker."
                        } ?: run { statusMessage = "No telemetry yet to broadcast." }
                    },
                    onTriggerHealthConnectSync = {
                        if (!container.healthConnectExporter.isAvailable()) {
                            statusMessage = "Health Connect is not available on this device."
                        } else {
                            hcPermLauncher.launch(HealthConnectExporter.WRITE_PERMISSIONS)
                        }
                    },
                )
            }
        }
    }
}
