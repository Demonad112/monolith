package io.demonad.monolith.backup

import android.database.sqlite.SQLiteDatabase
import com.noop.data.DataBackup
import com.noop.data.WhoopDatabase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File
import java.nio.file.Files

/**
 * X1: staged restore applied at process start. Real files and real SQLite (Robolectric's native
 * SQLite), so the quick_check that failed on device runs here for real.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], manifest = Config.NONE)
class PendingRestoreTest {

    private lateinit var dir: File
    private lateinit var db: File
    private lateinit var cache: File

    @Before fun setUp() {
        dir = Files.createTempDirectory("pending-restore").toFile()
        db = File(dir, WhoopDatabase.DB_NAME)
        cache = Files.createTempDirectory("pending-restore-cache").toFile()
    }

    private fun sqlite(file: File, value: String) {
        file.delete()
        SQLiteDatabase.openOrCreateDatabase(file, null).use { d ->
            d.execSQL("CREATE TABLE t (v TEXT)")
            d.execSQL("INSERT INTO t VALUES ('$value')")
        }
    }

    private fun valueOf(file: File): String =
        SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READONLY).use { d ->
            d.rawQuery("SELECT v FROM t", null).use { c -> c.moveToFirst(); c.getString(0) }
        }

    /** A valid SQLite magic followed by garbage: passes the header gate, fails quick_check. */
    private fun corrupt(file: File) {
        file.writeBytes("SQLite format 3\u0000".toByteArray() + ByteArray(8192) { 0x5A })
    }

    private fun staged(value: String?, settings: String? = null): Pair<File, File> {
        val sqlite = File(cache, "import-extract.sqlite")
        if (value == null) corrupt(sqlite) else sqlite(sqlite, value)
        val json = File(cache, "import-settings.json")
        json.delete()
        if (settings != null) json.writeText(settings)
        return sqlite to json
    }

    private fun apply(settingsSink: MutableList<String> = mutableListOf()) =
        PendingRestore.applyFiles(db, DataBackup::sqliteQuickCheckFailure) { settingsSink += it }

    private fun f(suffix: String) = File(db.path + suffix)

    private fun assertStagingCleared() {
        assertFalse(f(PendingRestore.PENDING_SUFFIX).exists())
        assertFalse(f(PendingRestore.SETTINGS_SUFFIX).exists())
        assertFalse(f(PendingRestore.MARKER_SUFFIX).exists())
    }

    @Test fun pendingFileSwapsInAndAppliesSettings() {
        sqlite(db, "old")
        val (sqlite, json) = staged("new", settings = """{"k":1}""")
        assertNull(PendingRestore.stageFiles(db, sqlite, json))
        assertEquals("old", valueOf(db)) // staging never touches the live store

        val settings = mutableListOf<String>()
        assertEquals(PendingRestore.Outcome.Applied, apply(settings))
        assertEquals("new", valueOf(db))
        assertEquals(listOf("""{"k":1}"""), settings)
        assertStagingCleared()
        assertFalse(f(PendingRestore.BAK_SUFFIX).exists())
    }

    @Test fun corruptPendingFileRollsBackAndKeepsTheOldStore() {
        sqlite(db, "old")
        val (sqlite, json) = staged(null, settings = """{"k":1}""")
        assertNull(PendingRestore.stageFiles(db, sqlite, json))

        val settings = mutableListOf<String>()
        val outcome = apply(settings)
        assertTrue(outcome.toString(), outcome is PendingRestore.Outcome.RolledBack)
        assertEquals("old", valueOf(db))
        assertTrue(settings.isEmpty()) // settings only after a good swap
        assertStagingCleared()
        assertFalse(f(PendingRestore.BAK_SUFFIX).exists())
    }

    @Test fun noMarkerIsANoOpAndDropsAHalfStaging() {
        sqlite(db, "old")
        sqlite(f(PendingRestore.PENDING_SUFFIX), "new") // staging died before writing its marker
        assertEquals(PendingRestore.Outcome.None, apply())
        assertEquals("old", valueOf(db))
        assertStagingCleared()
    }

    @Test fun noMarkerAndNoFilesTouchesNothing() {
        assertEquals(PendingRestore.Outcome.None, apply())
        assertFalse(db.exists())
    }

    @Test fun markerWithoutItsFileClearsItself() {
        sqlite(db, "old")
        f(PendingRestore.MARKER_SUFFIX).writeText(PendingRestore.MARK_STAGED)
        assertEquals(PendingRestore.Outcome.MissingFile, apply())
        assertEquals("old", valueOf(db))
        assertStagingCleared()
        assertEquals(PendingRestore.Outcome.None, apply())
    }

    @Test fun freshInstallWithACorruptCopyReturnsToEmpty() {
        val (sqlite, json) = staged(null)
        assertNull(PendingRestore.stageFiles(db, sqlite, json))
        val outcome = apply()
        assertTrue(outcome.toString(), outcome is PendingRestore.Outcome.NoPrevious)
        assertFalse(db.exists())
        assertStagingCleared()
    }

    @Test fun freshInstallSwapsIn() {
        val (sqlite, json) = staged("new")
        assertNull(PendingRestore.stageFiles(db, sqlite, json))
        assertEquals(PendingRestore.Outcome.Applied, apply())
        assertEquals("new", valueOf(db))
    }

    /** A process death mid-copy leaves a half file live; the retry must roll back to the snapshot it
     *  took the first time, not snapshot the half file. */
    @Test fun interruptedSwapReusesTheFirstSnapshot() {
        sqlite(f(PendingRestore.BAK_SUFFIX), "old")
        corrupt(db) // the half-copied live file
        corrupt(f(PendingRestore.PENDING_SUFFIX))
        f(PendingRestore.MARKER_SUFFIX).writeText(PendingRestore.MARK_SWAPPING)

        val outcome = apply()
        assertTrue(outcome.toString(), outcome is PendingRestore.Outcome.RolledBack)
        assertEquals("old", valueOf(db))
    }

    @Test fun restagingReplacesTheEarlierStaging() {
        sqlite(db, "old")
        val (a, aj) = staged("first", settings = "{}")
        assertNull(PendingRestore.stageFiles(db, a, aj))
        val (b, bj) = staged("second")
        assertNull(PendingRestore.stageFiles(db, b, bj))
        assertFalse(f(PendingRestore.SETTINGS_SUFFIX).exists()) // the first backup's settings must not leak
        assertEquals(PendingRestore.Outcome.Applied, apply())
        assertEquals("second", valueOf(db))
    }

    /** The real entry point, through the app's database path and the outcome message. */
    @Test fun applyIfPresentUsesTheAppDatabaseAndRecordsAMessage() {
        val app = RuntimeEnvironment.getApplication()
        val live = app.getDatabasePath(WhoopDatabase.DB_NAME)
        live.parentFile?.mkdirs()
        sqlite(live, "old")
        val (sqlite, json) = staged("new")
        assertEquals(DataBackup.ImportResult.NeedsRestart, PendingRestore.stage(app, sqlite, json))
        assertFalse(sqlite.exists())

        assertEquals(PendingRestore.Outcome.Applied, PendingRestore.applyIfPresent(app))
        assertEquals("new", valueOf(live))
        assertEquals(PendingRestore.Outcome.None, PendingRestore.applyIfPresent(app))
        assertNotNull(PendingRestore.messageSpec("applied", "", ""))
        assertNull(PendingRestore.messageSpec(null, "", ""))
    }

    /** Every recorded code has copy, with the arg count its string expects. */
    @Test fun everyOutcomeCodeHasCopy() {
        val outcomes = listOf(
            PendingRestore.Outcome.Applied, PendingRestore.Outcome.MissingFile,
            PendingRestore.Outcome.CopyFailed("x"), PendingRestore.Outcome.RolledBack("x"),
            PendingRestore.Outcome.NoPrevious("x"), PendingRestore.Outcome.RollbackFailed("x", "bak"),
        )
        outcomes.forEach { assertNotNull(it.code, PendingRestore.messageSpec(it.code, "x", "bak")) }
        assertEquals(2, PendingRestore.messageSpec("rollback_failed", "x", "bak")!!.second.size)
    }

    /** The owner was told "backup damaged" for a backup that had passed its check; no restore copy
     *  may say so (the backup is validated before it is ever staged). */
    @Test fun restoreCopyNeverCallsTheBackupDamaged() {
        val rel = "src/main/res/values/monolith_ui_strings.xml"
        val userDir = File(System.getProperty("user.dir")!!)
        val xml = listOf(File(userDir, rel), File(userDir, "app/$rel"), File(userDir, "android/app/$rel"))
            .first { it.exists() }.readText()
        val restore = Regex("""<string name="m_restore_[a-z_]+">([^<]*)</string>""").findAll(xml)
            .map { it.groupValues[1] }.toList()
        assertEquals(6, restore.size)
        restore.forEach { assertFalse(it, it.contains("damaged", ignoreCase = true)) }
    }
}
