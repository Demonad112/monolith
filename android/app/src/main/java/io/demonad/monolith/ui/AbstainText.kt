package io.demonad.monolith.ui

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.noop.R
import io.demonad.monolith.trace.AbstainReason

/**
 * Plain-language text for an abstention, so a card reads "No reading: not enough clean data in the window"
 * instead of the wire code `thin_coverage`. The wire code stays the stored/logged form; an unknown code is
 * shown as-is rather than hidden.
 */
object AbstainText {
    @StringRes
    fun res(code: String): Int? = when (code) {
        "thin_coverage" -> R.string.m_abstain_thin_coverage
        "need_baseline" -> R.string.m_abstain_need_baseline
        "missing_nights" -> R.string.m_abstain_missing_nights
        "missing_today" -> R.string.m_abstain_missing_today
        "jitter_rejected" -> R.string.m_abstain_jitter_rejected
        "off_wrist" -> R.string.m_abstain_off_wrist
        "stale" -> R.string.m_abstain_stale
        "stale_stream" -> R.string.m_abstain_stale_stream
        "missing_hr_or_accel" -> R.string.m_abstain_missing_hr_or_accel
        "warmup" -> R.string.m_abstain_warmup
        "no_variance" -> R.string.m_abstain_no_variance
        "no_wake_in_horizon" -> R.string.m_abstain_no_wake_in_horizon
        "sleep_v2_off" -> R.string.m_abstain_sleep_v2_off
        "stored_stages_differ" -> R.string.m_abstain_stored_stages_differ
        "no_location_fix" -> R.string.m_abstain_no_location_fix
        "no_location_permission" -> R.string.m_abstain_no_location_permission
        "fetch_failed" -> R.string.m_abstain_fetch_failed
        "bad_response" -> R.string.m_abstain_bad_response
        else -> null
    }

    @Composable
    fun of(reason: AbstainReason): String {
        val have = reason.params.firstOrNull { it.first == "have" }?.second
        val need = reason.params.firstOrNull { it.first == "need" }?.second
        if (reason.code == "need_baseline" && have != null && need != null) {
            return stringResource(R.string.m_abstain_need_baseline_n, have, need)
        }
        return res(reason.code)?.let { stringResource(it) } ?: reason.wire
    }
}
