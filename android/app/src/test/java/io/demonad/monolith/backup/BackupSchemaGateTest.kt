package io.demonad.monolith.backup

import android.database.sqlite.SQLiteDatabase
import com.noop.data.WhoopDatabase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.nio.file.Files

/** Z2: the restore gate on the backup's Room schema version. Real SQLite files through Robolectric. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], manifest = Config.NONE)
class BackupSchemaGateTest {
    private val current = WhoopDatabase.SCHEMA_VERSION

    private fun dbAt(version: Int): File {
        val f = File(Files.createTempDirectory("schema-gate").toFile(), "backup.sqlite")
        SQLiteDatabase.openOrCreateDatabase(f, null).use { d ->
            d.execSQL("CREATE TABLE room_master_table (id INTEGER PRIMARY KEY, identity_hash TEXT)")
            d.version = version
        }
        return f
    }

    @Test
    fun verdictTable() {
        assertEquals(BackupSchemaGate.Verdict.Ok, BackupSchemaGate.verdict(current, current))
        assertEquals(BackupSchemaGate.Verdict.Ok, BackupSchemaGate.verdict(BackupSchemaGate.OLDEST_MIGRATABLE, current))
        assertEquals(BackupSchemaGate.Verdict.Ok, BackupSchemaGate.verdict(0, current))
        assertEquals(BackupSchemaGate.Verdict.Newer(current + 1), BackupSchemaGate.verdict(current + 1, current))
        assertEquals(BackupSchemaGate.Verdict.TooOld(1), BackupSchemaGate.verdict(1, current))
        assertEquals(BackupSchemaGate.Verdict.Unreadable, BackupSchemaGate.verdict(null, current))
    }

    @Test
    fun oldestMigratableMatchesTheChain() {
        // The gate's floor is the first migration Room is given; a chain that starts elsewhere must move it.
        assertEquals(BackupSchemaGate.OLDEST_MIGRATABLE, WhoopDatabase.ALL_MIGRATIONS.minOf { it.startVersion })
        assertEquals(current, WhoopDatabase.ALL_MIGRATIONS.maxOf { it.endVersion })
    }

    @Test
    fun readsTheRealUserVersion() {
        assertEquals(current, BackupSchemaGate.userVersion(dbAt(current)))
        assertEquals(current + 3, BackupSchemaGate.userVersion(dbAt(current + 3)))
    }

    @Test
    fun currentAndOlderMigratableBackupsPass() {
        assertNull(BackupSchemaGate.complaint(dbAt(current)))
        assertNull(BackupSchemaGate.complaint(dbAt(current - 1)))
    }

    @Test
    fun newerBackupIsRefusedAndTheFileIsLeftAlone() {
        val f = dbAt(current + 1)
        val before = f.readBytes()
        val msg = BackupSchemaGate.complaint(f)
        assertNotNull(msg)
        assertTrue(msg!!.contains("newer version"))
        assertTrue(msg.contains("untouched"))
        assertTrue(before.contentEquals(f.readBytes()))
    }

    @Test
    fun versionOneIsRefused() {
        assertTrue(BackupSchemaGate.complaint(dbAt(1))!!.contains("can't upgrade"))
    }

    @Test
    fun unreadableFileIsRefusedNotDeleted() {
        val f = File(Files.createTempDirectory("schema-gate").toFile(), "junk.sqlite")
        f.writeBytes("SQLite format 3\u0000".toByteArray() + ByteArray(4096) { 0x5A })
        assertNotNull(BackupSchemaGate.complaint(f))
        assertTrue(f.exists())
    }
}
