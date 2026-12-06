package com.edge.app

import android.app.Application
import com.edge.ble.WhoopBleScanner
import com.edge.data.EdgeRepository
import com.edge.data.db.EdgeDatabase
import com.edge.data.demo.DemoDataSeeder
import com.edge.integrations.healthconnect.HealthConnectExporter
import com.edge.integrations.widgets.EdgeWidgetRefresher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class AppContainer(app: Application) {
    val database: EdgeDatabase = EdgeDatabase.build(app)
    val repository = EdgeRepository(database)
    val dao = repository.dao
    val csvImporter = repository.csvImporter
    val dataExporter = repository.exporter
    val bleScanner = WhoopBleScanner(app)
    val healthConnectExporter = HealthConnectExporter(app, dao)
}

class EdgeApplication : Application() {
    lateinit var container: AppContainer
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        if (BuildConfig.IS_DEMO) {
            appScope.launch {
                DemoDataSeeder.seedIfEmpty(container.dao)
                EdgeWidgetRefresher.refreshAll(this@EdgeApplication)
            }
        }
    }
}
