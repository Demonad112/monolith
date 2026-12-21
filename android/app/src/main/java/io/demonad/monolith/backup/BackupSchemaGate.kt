package io.demonad.monolith.backup

import android.database.DatabaseErrorHandler
import android.database.sqlite.SQLiteDatabase
import com.noop.data.WhoopDatabase
import java.io.File

/**
 * Restore gate on the backup's Room schema version (`PRAGMA user_version`), run by `DataBackup.importFrom`
 * after its magic / origin / quick_check gates and before anything is staged.
 *
 * Why: those gates accept any healthy Room (`room_master_table`) SQLite. Room has no downgrade path and no
 * destructive fallback here (on purpose: [WhoopDatabase] keeps non-resendable strap history), so a staged
 * file whose version Room cannot migrate to [WhoopDatabase.SCHEMA_VERSION] passes quick_check, is applied
 * at the next start, the rollback snapshot is deleted, and the first database open then throws on every
 * launch. That covers a backup from a NEWER build (upstream NOOP past the pin, or a later MONOLITH) and a
 * v1 file (the migration chain starts at 2 -> 3). Version 0 (an empty file Room has not opened) keeps its
 * old path: Room creates the schema on first open.
 */
object BackupSchemaGate {
    /** The first version [WhoopDatabase.ALL_MIGRATIONS] upgrades from. */
    const val OLDEST_MIGRATABLE = 2

    sealed interface Verdict {
        data object Ok : Verdict
        data class Newer(val version: Int) : Verdict
        data class TooOld(val version: Int) : Verdict
        data object Unreadable : Verdict
    }

    /** Pure decision for a read [userVersion] (null: could not be read) against [current]. */
    fun verdict(userVersion: Int?, current: Int = WhoopDatabase.SCHEMA_VERSION): Verdict = when {
        userVersion == null -> Verdict.Unreadable
        userVersion == 0 -> Verdict.Ok
        userVersion > current -> Verdict.Newer(userVersion)
        userVersion < OLDEST_MIGRATABLE -> Verdict.TooOld(userVersion)
        else -> Verdict.Ok
    }

    /** User-facing refusal for [v], or null when the restore may go ahead. */
    fun message(v: Verdict, current: Int = WhoopDatabase.SCHEMA_VERSION): String? = when (v) {
        Verdict.Ok -> null
        is Verdict.Newer ->
            "This backup was made by a newer version of the app (database version ${v.version}; this build " +
                "reads up to $current), so nothing was restored. Your current data is untouched. Update the " +
                "app, then restore this backup again."
        is Verdict.TooOld ->
            "This backup uses a database version (${v.version}) this app can't upgrade, so nothing was " +
                "restored. Your current data is untouched. Try a newer backup file."
        Verdict.Unreadable ->
            "Could not read this backup's database version, so nothing was restored. Your current data is " +
                "untouched. Try an earlier backup file."
    }

    /** `PRAGMA user_version` of [file], opened read-only; null when it cannot be read. Never mutates or deletes it. */
    fun userVersion(file: File): Int? {
        val db = runCatching {
            SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READONLY, KEEP_FILE)
        }.getOrNull() ?: return null
        return try {
            db.rawQuery("PRAGMA user_version", null).use { c -> if (c.moveToFirst()) c.getInt(0) else null }
        } catch (e: Exception) {
            null
        } finally {
            runCatching { db.close() }
        }
    }

    /** The refusal for the staged backup [file], or null to proceed. */
    fun complaint(file: File, current: Int = WhoopDatabase.SCHEMA_VERSION): String? =
        message(verdict(userVersion(file), current), current)

    /** The framework default handler deletes a file it finds corrupt; this probe must never do that. */
    private val KEEP_FILE = DatabaseErrorHandler { d -> runCatching { d.close() } }
}
