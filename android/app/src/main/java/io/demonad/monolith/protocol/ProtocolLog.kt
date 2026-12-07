package io.demonad.monolith.protocol

import android.content.Context
import com.noop.ui.JournalCatalogItem
import com.noop.ui.JournalGroup
import com.noop.ui.JournalKind
import com.noop.ui.addCustomJournalItem
import com.noop.ui.loadJournalCatalogItems
import com.noop.ui.normJournalKey
import com.noop.ui.renameJournalItem
import com.noop.ui.saveJournalCatalogItems

/**
 * Protocol Log (MONOLITH Phase 5): four preset yes/no items added to upstream's journal catalog.
 *
 * They are ordinary custom journal questions, so upstream's behaviour-effect engine (EffectRanker,
 * DoseResponseEngine) ranks them against Readiness with no new math, and the user can rename, hide
 * or delete them like any other question. The canonical question is the stored join key and is never
 * changed; the display name is a short "Protocol · …" label so the four sit together.
 *
 * Installed once. A preset the user later deletes stays deleted: the install flag, not the catalog,
 * decides whether to add them.
 */
object ProtocolLog {
    data class Preset(val canonical: String, val displayName: String)

    val PRESETS: List<Preset> = listOf(
        Preset("Did you hit a non-zero execution day?", "Protocol · Non-zero execution"),
        Preset("Did you hit your macro targets?", "Protocol · Macro adherence"),
        Preset("Did you stop stimulants by your cutoff?", "Protocol · Stimulant cutoff"),
        Preset("Did your shift schedule change?", "Protocol · Shift variance"),
    )

    private const val FILE = "noop_prefs"
    private const val INSTALLED_KEY = "monolith.protocolLog.v1"

    /** Pure: [items] with every missing preset added (Bool, Behaviour group) and labelled. Idempotent. */
    fun withPresets(items: List<JournalCatalogItem>): List<JournalCatalogItem> {
        var out = items
        for (p in PRESETS) {
            val present = out.any { normJournalKey(it.canonical) == normJournalKey(p.canonical) }
            if (present) continue
            out = addCustomJournalItem(out, p.canonical, JournalKind.Bool, JournalGroup.Behaviour)
            out = renameJournalItem(out, p.canonical, p.displayName)
        }
        return out
    }

    /** Add the presets once per install. */
    fun installOnce(ctx: Context) {
        val prefs = ctx.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)
        if (prefs.getBoolean(INSTALLED_KEY, false)) return
        saveJournalCatalogItems(ctx, withPresets(loadJournalCatalogItems(ctx)))
        prefs.edit().putBoolean(INSTALLED_KEY, true).apply()
    }

    /** Settings action: put back any preset the user deleted. */
    fun restore(ctx: Context) {
        saveJournalCatalogItems(ctx, withPresets(loadJournalCatalogItems(ctx)))
    }
}
