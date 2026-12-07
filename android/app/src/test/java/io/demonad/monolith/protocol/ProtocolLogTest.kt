package io.demonad.monolith.protocol

import com.noop.ui.JournalGroup
import com.noop.ui.JournalKind
import com.noop.ui.journalDisplayName
import com.noop.ui.removeJournalItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ProtocolLogTest {
    @Test fun addsFourLabelledBoolItemsOnce() {
        val once = ProtocolLog.withPresets(emptyList())
        assertEquals(4, once.size)
        assertTrue(once.all { it.kind == JournalKind.Bool && it.group == JournalGroup.Behaviour && it.custom })
        for (p in ProtocolLog.PRESETS) assertEquals(p.displayName, journalDisplayName(once, p.canonical))
        assertEquals(once, ProtocolLog.withPresets(once))
    }

    @Test fun canonicalKeysStayVerbatim() {
        val items = ProtocolLog.withPresets(emptyList())
        assertEquals(ProtocolLog.PRESETS.map { it.canonical }, items.map { it.canonical })
    }

    @Test fun restorePutsBackOnlyWhatIsMissing() {
        val all = ProtocolLog.withPresets(emptyList())
        val removed = removeJournalItem(all, ProtocolLog.PRESETS[1].canonical)
        assertEquals(3, removed.size)
        val back = ProtocolLog.withPresets(removed)
        assertEquals(4, back.size)
        assertEquals(ProtocolLog.PRESETS.map { it.canonical }.toSet(), back.map { it.canonical }.toSet())
    }
}
