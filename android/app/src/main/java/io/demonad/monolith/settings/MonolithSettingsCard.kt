package io.demonad.monolith.settings

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.noop.R
import com.noop.analytics.DayCycleMode
import com.noop.ui.Metrics
import com.noop.ui.NoopType
import com.noop.ui.Palette
import com.noop.ui.SettingsCard
import com.noop.ui.SettingsFormRow
import com.noop.ui.SettingsRowDivider
import com.noop.ui.SettingsToggleRow
import io.demonad.monolith.automation.TaskerBridge
import io.demonad.monolith.load.HypertrophyLoadPrefs
import io.demonad.monolith.protocol.ProtocolLog
import io.demonad.monolith.shift.ShiftWork
import io.demonad.monolith.shift.ShiftWorkPrefs
import io.demonad.monolith.theme.MonolithSkin
import io.demonad.monolith.theme.PaletteMode
import io.demonad.monolith.ui.MetalButton
import io.demonad.monolith.weather.WeatherPrefs
import io.demonad.monolith.weather.rememberEnableWeather
import androidx.compose.ui.Modifier
import java.util.Locale

/**
 * MONOLITH's own settings: Protocol Log presets, shift-work mode and the experimental hypertrophy
 * readout. [dayCycleMode] is the Daily cycle card's own state, passed in so this card reports the
 * setting rather than reading or changing a second copy of it.
 */
@Composable
fun MonolithSettingsCard(dayCycleMode: DayCycleMode) {
    val context = LocalContext.current
    SettingsCard(
        icon = Icons.Filled.Tune,
        title = stringResource(R.string.monolith_settings_title),
        blurb = stringResource(R.string.monolith_settings_blurb),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(Metrics.space8)) {
            // Layout and palette
            SettingsToggleRow(
                title = stringResource(R.string.m_set_shell),
                detail = stringResource(R.string.m_set_shell_detail),
                checked = MonolithSkin.shellEnabled,
                onCheckedChange = { MonolithSkin.setShellEnabled(context, it) },
            )
            SettingsRowDivider()
            Text(stringResource(R.string.m_set_palette), style = NoopType.footnote, color = Palette.textTertiary)
            Row(horizontalArrangement = Arrangement.spacedBy(Metrics.space8)) {
                MetalButton(stringResource(R.string.m_palette_hybrid), onClick = { MonolithSkin.setMode(context, PaletteMode.HYBRID) },
                    active = MonolithSkin.mode == PaletteMode.HYBRID, modifier = Modifier.weight(1f))
                MetalButton(stringResource(R.string.m_palette_strict), onClick = { MonolithSkin.setMode(context, PaletteMode.STRICT) },
                    active = MonolithSkin.mode == PaletteMode.STRICT, modifier = Modifier.weight(1f))
            }
            SettingsRowDivider()
            SettingsToggleRow(
                title = stringResource(R.string.m_set_splash),
                detail = stringResource(R.string.m_set_splash_detail),
                checked = MonolithSkin.splashEnabled,
                onCheckedChange = { MonolithSkin.setSplashEnabled(context, it) },
            )
            SettingsRowDivider()

            // Protocol Log
            Text(stringResource(R.string.monolith_protocol_detail), style = NoopType.footnote, color = Palette.textTertiary)
            val restored = stringResource(R.string.monolith_protocol_restored)
            TextButton(onClick = {
                ProtocolLog.restore(context)
                Toast.makeText(context, restored, Toast.LENGTH_SHORT).show()
            }) { Text(stringResource(R.string.monolith_protocol_restore), color = Palette.accent) }
            SettingsRowDivider()

            // E2 weather context, default off; asks for approximate location only.
            val enableWeather = rememberEnableWeather()
            SettingsToggleRow(
                title = stringResource(R.string.m_set_weather),
                detail = stringResource(R.string.m_set_weather_detail),
                checked = WeatherPrefs.enabled,
                onCheckedChange = enableWeather,
            )
            SettingsRowDivider()

            // Hypertrophy load
            SettingsToggleRow(
                title = stringResource(R.string.monolith_hypertrophy_toggle),
                detail = stringResource(R.string.monolith_hypertrophy_detail),
                checked = HypertrophyLoadPrefs.enabled,
                onCheckedChange = { HypertrophyLoadPrefs.set(context, it) },
            )
            SettingsRowDivider()

            // MONOLITH Lab: scoring upgrades, default off except Y1 own-only baseline and Y5 HC sleep guard (R1b).
            Text(stringResource(R.string.m_lab_title), style = NoopType.footnote, color = Palette.textTertiary)
            Text(stringResource(R.string.m_lab_detail), style = NoopType.footnote, color = Palette.textTertiary)
            SettingsToggleRow(
                title = stringResource(R.string.m_lab_quiet_toggle),
                detail = stringResource(R.string.m_lab_quiet_detail),
                checked = io.demonad.monolith.lab.MonolithLab.personalQuietLoad,
                onCheckedChange = { io.demonad.monolith.lab.MonolithLab.setPersonalQuietLoad(context, it) },
            )
            SettingsToggleRow(
                title = stringResource(R.string.m_lab_rr_toggle),
                detail = stringResource(R.string.m_lab_rr_detail),
                checked = io.demonad.monolith.lab.MonolithLab.lipponenRr,
                onCheckedChange = { io.demonad.monolith.lab.MonolithLab.setLipponenRr(context, it) },
            )
            SettingsToggleRow(
                title = stringResource(R.string.m_lab_sws_toggle),
                detail = stringResource(R.string.m_lab_sws_detail),
                checked = io.demonad.monolith.lab.MonolithLab.hrvSws,
                onCheckedChange = { io.demonad.monolith.lab.MonolithLab.setHrvSws(context, it) },
            )
            SettingsToggleRow(
                title = stringResource(R.string.m_lab_ownbase_toggle),
                detail = stringResource(R.string.m_lab_ownbase_detail),
                checked = io.demonad.monolith.lab.MonolithLab.ownOnlyChargeBaseline,
                onCheckedChange = { io.demonad.monolith.lab.MonolithLab.setOwnOnlyChargeBaseline(context, it) },
            )
            SettingsToggleRow(
                title = stringResource(R.string.m_lab_hcsleep_toggle),
                detail = stringResource(R.string.m_lab_hcsleep_detail),
                checked = io.demonad.monolith.lab.MonolithLab.hcSleepGuard,
                onCheckedChange = { io.demonad.monolith.lab.MonolithLab.setHcSleepGuard(context, it) },
            )
            SettingsToggleRow(
                title = stringResource(R.string.m_lab_alarm_toggle),
                detail = stringResource(R.string.m_lab_alarm_detail),
                checked = io.demonad.monolith.lab.MonolithLab.causalAlarm,
                onCheckedChange = { io.demonad.monolith.lab.MonolithLab.setCausalAlarm(context, it) },
            )
            SettingsToggleRow(
                title = stringResource(R.string.m_lab_cvhr_toggle),
                detail = stringResource(R.string.m_lab_cvhr_detail),
                checked = io.demonad.monolith.lab.MonolithLab.cvhrScreen,
                onCheckedChange = { io.demonad.monolith.lab.MonolithLab.setCvhrScreen(context, it) },
            )
            SettingsRowDivider()

            // E1 automation bridge, both directions default off.
            Text(stringResource(R.string.m_auto_title), style = NoopType.footnote, color = Palette.textTertiary)
            SettingsToggleRow(
                title = stringResource(R.string.m_auto_in_toggle),
                detail = stringResource(R.string.m_auto_in_detail, context.packageName),
                checked = TaskerBridge.inboundEnabled,
                onCheckedChange = { TaskerBridge.setInbound(context, it) },
            )
            if (TaskerBridge.inboundEnabled) {
                Text(stringResource(R.string.m_auto_token, TaskerBridge.token), style = NoopType.mono, color = Palette.textPrimary)
                val copied = stringResource(R.string.m_auto_copied)
                Row(horizontalArrangement = Arrangement.spacedBy(Metrics.space8)) {
                    TextButton(onClick = {
                        val cm = context.getSystemService(android.content.ClipboardManager::class.java)
                        cm?.setPrimaryClip(android.content.ClipData.newPlainText("token", TaskerBridge.token))
                        Toast.makeText(context, copied, Toast.LENGTH_SHORT).show()
                    }) { Text(stringResource(R.string.m_auto_copy), color = Palette.accent) }
                    TextButton(onClick = { TaskerBridge.rotateToken(context) }) {
                        Text(stringResource(R.string.m_auto_rotate), color = Palette.accent)
                    }
                }
            }
            SettingsToggleRow(
                title = stringResource(R.string.m_auto_out_toggle),
                detail = stringResource(R.string.m_auto_out_detail),
                checked = TaskerBridge.outboundEnabled,
                onCheckedChange = { TaskerBridge.setOutbound(context, it) },
            )
            SettingsRowDivider()

            // Shift-work mode
            SettingsToggleRow(
                title = stringResource(R.string.monolith_shift_toggle),
                detail = stringResource(R.string.monolith_shift_detail),
                checked = ShiftWorkPrefs.enabled,
                onCheckedChange = { ShiftWorkPrefs.setEnabled(context, it) },
            )
            if (ShiftWorkPrefs.enabled) {
                Text(
                    stringResource(
                        if (dayCycleMode == DayCycleMode.SLEEP_ONSET) R.string.monolith_shift_cycle_ok
                        else R.string.monolith_shift_cycle_midnight,
                    ),
                    style = NoopType.footnote,
                    color = if (dayCycleMode == DayCycleMode.SLEEP_ONSET) Palette.textTertiary else Palette.statusCritical,
                )
                HourStepper(stringResource(R.string.monolith_shift_current), ShiftWork.clock(ShiftWorkPrefs.currentSleepHour)) {
                    ShiftWorkPrefs.setCurrentSleep(context, ShiftWorkPrefs.currentSleepHour + it)
                }
                HourStepper(
                    stringResource(R.string.monolith_shift_length),
                    stringResource(R.string.monolith_shift_hours, String.format(Locale.US, "%.1f", ShiftWorkPrefs.sleepLengthHours)),
                ) { ShiftWorkPrefs.setSleepLength(context, ShiftWorkPrefs.sleepLengthHours + it) }
                HourStepper(stringResource(R.string.monolith_shift_target), ShiftWork.clock(ShiftWorkPrefs.targetSleepHour)) {
                    ShiftWorkPrefs.setTargetSleep(context, ShiftWorkPrefs.targetSleepHour + it)
                }
                val plan = ShiftWork.plan(ShiftWorkPrefs.currentSleepHour, ShiftWorkPrefs.sleepLengthHours, ShiftWorkPrefs.targetSleepHour)
                Text(plan.note, style = NoopType.footnote, color = Palette.textSecondary)
                for (d in plan.days) {
                    Text(
                        stringResource(
                            R.string.monolith_shift_day, d.dayIndex,
                            ShiftWork.clock(d.targetSleepHour), ShiftWork.clock(d.targetWakeHour),
                            ShiftWork.clock(d.brightLightStartHour), ShiftWork.clock(d.brightLightEndHour),
                            ShiftWork.clock(d.dimFromHour),
                        ),
                        style = NoopType.mono, color = Palette.textPrimary,
                    )
                }
            }
        }
    }
}

/** Label, value and Earlier / Later half-hour steps. */
@Composable
private fun HourStepper(label: String, value: String, onStep: (Double) -> Unit) {
    SettingsFormRow(label = label) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { onStep(-0.5) }) { Text(stringResource(R.string.monolith_shift_minus), color = Palette.accent) }
            Text(value, style = NoopType.mono, color = Palette.textPrimary)
            TextButton(onClick = { onStep(0.5) }) { Text(stringResource(R.string.monolith_shift_plus), color = Palette.accent) }
        }
    }
}
