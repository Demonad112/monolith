package io.demonad.monolith

import android.content.Context
import io.demonad.monolith.automation.TaskerBridge
import io.demonad.monolith.backup.PendingRestore
import io.demonad.monolith.instruments.TodayHeroPrefs
import io.demonad.monolith.load.HypertrophyLoadPrefs
import io.demonad.monolith.protocol.ProtocolLog
import io.demonad.monolith.shift.ShiftWorkPrefs
import io.demonad.monolith.theme.MonolithSkin
import io.demonad.monolith.weather.WeatherPrefs

/** The one MONOLITH start-up hook, called from MainActivity.onCreate. Cheap: prefs reads (and at most one Toast). */
object MonolithBoot {
    fun load(ctx: Context) {
        TodayHeroPrefs.load(ctx)          // also loads the training phase
        HypertrophyLoadPrefs.load(ctx)
        ShiftWorkPrefs.load(ctx)
        ProtocolLog.installOnce(ctx)
        MonolithSkin.load(ctx)            // palette mode, five-tab shell, splash
        TaskerBridge.load(ctx)            // E1 automation toggles + token
        WeatherPrefs.load(ctx)            // E2 weather card switch (default off)
        PendingRestore.showPendingOutcome(ctx) // X1: one Toast for a restore applied at this start
    }
}
