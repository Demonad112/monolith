package io.demonad.monolith.backup

import android.content.Context
import android.util.Log
import android.widget.Toast
import com.noop.R
import com.noop.data.BackupSettingsBridge
import com.noop.data.DataBackup
import com.noop.data.WhoopDatabase
import java.io.File
import java.io.IOException

/**
 * X1: race-free restore. [DataBackup.importFrom] validates the backup (magic, origin, quick_check) and then
 * only STAGES it here; the swap happens at the next process start, in [applyIfPresent], before anything
 * can open the database.
 *
 * Why: the old in-process swap closed the Room singleton, but `WhoopRepository` keeps its DAO and the live
 * HR persister writes every few seconds, so it reopened the old helper mid-swap. That recreated `-wal`/`-shm`
 * on the file being replaced and the post-swap quick_check failed with SQLITE_IOERR_SHORT_READ, which the
 * user was told meant a damaged backup. At process start nothing holds the file.
 *
 * Files, all beside the live database (`noop_whoop.db`):
 *  - `.pending-restore`: the validated SQLite to swap in.
 *  - `.pending-restore-settings.json`: the backup's settings entry, when it had one.
 *  - `.pending-restore.marker`: written LAST when staging, so a half-staged restore is never applied.
 *    Content [MARK_STAGED], then [MARK_SWAPPING] once the snapshot exists, so a process death mid-swap
 *    does not snapshot the half-copied file over the real one on the next try.
 *  - `.import-bak` / `.import-bak-wal`: the snapshot of the current store (and its WAL), for rollback.
 */
object PendingRestore {
    private const val TAG = "PendingRestore"
    const val PENDING_SUFFIX = ".pending-restore"
    const val SETTINGS_SUFFIX = ".pending-restore-settings.json"
    const val MARKER_SUFFIX = ".pending-restore.marker"
    const val BAK_SUFFIX = ".import-bak"
    const val BAK_WAL_SUFFIX = ".import-bak-wal"
    internal const val MARK_STAGED = "staged"
    internal const val MARK_SWAPPING = "swapping"

    private const val PREFS = "monolith.backup"
    private const val KEY_OUTCOME = "restore.outcome"
    private const val KEY_DETAIL = "restore.detail"
    private const val KEY_KEPT_AS = "restore.keptAs"

    /** What the start-up apply did. Recorded in prefs; [showPendingOutcome] turns it into one Toast. */
    sealed interface Outcome {
        val code: String

        /** No marker: nothing staged. */
        data object None : Outcome { override val code = "none" }

        /** The staged backup is now the live store. */
        data object Applied : Outcome { override val code = "applied" }

        /** A marker without its file (cleared). Nothing changed. */
        data object MissingFile : Outcome { override val code = "missing" }

        /** The snapshot or the copy failed (I/O); the previous store is in place. */
        data class CopyFailed(val detail: String) : Outcome { override val code = "copy_failed" }

        /** The copied file failed quick_check; the previous store was put back. */
        data class RolledBack(val complaint: String) : Outcome { override val code = "rolled_back" }

        /** The copied file failed quick_check and there was no previous store; back to empty. */
        data class NoPrevious(val complaint: String) : Outcome { override val code = "no_previous" }

        /** The copied file failed quick_check and putting the snapshot back also failed; snapshot kept. */
        data class RollbackFailed(val complaint: String, val keptAs: String) : Outcome {
            override val code = "rollback_failed"
        }
    }

    // ── Staging (called by DataBackup.importFrom after its checks pass) ──────────────────────────

    /**
     * Stage a validated backup for the next start. Moves [stagedSqlite] (and [stagedSettings] when it
     * exists) next to the live database and writes the marker last. Returns
     * [DataBackup.ImportResult.NeedsRestart] on success; on failure removes what it staged and returns
     * [DataBackup.ImportResult.Failed]; the live store is never touched here.
     */
    fun stage(context: Context, stagedSqlite: File, stagedSettings: File): DataBackup.ImportResult {
        val dbFile = context.applicationContext.getDatabasePath(WhoopDatabase.DB_NAME)
        val error = stageFiles(dbFile, stagedSqlite, stagedSettings)
        stagedSqlite.delete()
        stagedSettings.delete()
        return if (error == null) {
            DataBackup.ImportResult.NeedsRestart
        } else {
            DataBackup.ImportResult.Failed(
                "Could not stage the backup, so nothing was restored. Your current data is untouched. ($error)"
            )
        }
    }

    /** File layer of [stage]. Null on success, else the I/O error text. */
    internal fun stageFiles(dbFile: File, stagedSqlite: File, stagedSettings: File): String? {
        val pending = File(dbFile.path + PENDING_SUFFIX)
        val settings = File(dbFile.path + SETTINGS_SUFFIX)
        val marker = File(dbFile.path + MARKER_SUFFIX)
        return try {
            // Drop any earlier staging first: a stale marker must never point at the half-written new file.
            marker.delete()
            settings.delete()
            dbFile.parentFile?.mkdirs()
            moveInto(stagedSqlite, pending)
            if (stagedSettings.exists()) moveInto(stagedSettings, settings)
            marker.writeText(MARK_STAGED)
            null
        } catch (e: IOException) {
            marker.delete()
            pending.delete()
            settings.delete()
            e.message ?: e.javaClass.simpleName
        }
    }

    /** Copy to a sibling temp, then rename, so [dest] is either absent or whole. */
    private fun moveInto(src: File, dest: File) {
        val tmp = File(dest.path + ".tmp")
        src.copyTo(tmp, overwrite = true)
        dest.delete()
        if (!tmp.renameTo(dest)) {
            tmp.delete()
            throw IOException("could not rename ${tmp.name}")
        }
    }

    // ── Apply (first thing at process start) ────────────────────────────────────────────────────

    /**
     * Apply a staged restore, if any. Call before anything can open the database (first in
     * `NoopApplication.onCreate`). Never throws: a failure here must not stop the app from starting.
     */
    fun applyIfPresent(context: Context): Outcome {
        val app = context.applicationContext
        val outcome = runCatching {
            applyFiles(
                dbFile = app.getDatabasePath(WhoopDatabase.DB_NAME),
                quickCheck = DataBackup::sqliteQuickCheckFailure,
                applySettings = { json -> BackupSettingsBridge.apply(app, json) },
            )
        }.getOrElse { e ->
            Log.e(TAG, "pending restore crashed", e)
            Outcome.CopyFailed(e.message ?: e.javaClass.simpleName)
        }
        if (outcome != Outcome.None) {
            Log.i(TAG, "pending restore: ${outcome.code}")
            record(app, outcome)
            if (outcome == Outcome.Applied) {
                // #57 debug key upstream already writes on a restore; kept so the export still correlates.
                runCatching {
                    com.noop.ui.NoopPrefs.of(app).edit()
                        .putLong("backup.lastRestoreAt", System.currentTimeMillis() / 1000L).apply()
                }
            }
        }
        return outcome
    }

    /** File layer of [applyIfPresent], with the SQLite check and the settings write injected. */
    internal fun applyFiles(
        dbFile: File,
        quickCheck: (File) -> String?,
        applySettings: (String) -> Unit,
    ): Outcome {
        val pending = File(dbFile.path + PENDING_SUFFIX)
        val settings = File(dbFile.path + SETTINGS_SUFFIX)
        val marker = File(dbFile.path + MARKER_SUFFIX)
        val wal = File(dbFile.path + "-wal")
        val shm = File(dbFile.path + "-shm")
        val journal = File(dbFile.path + "-journal")
        val bak = File(dbFile.path + BAK_SUFFIX)
        val bakWal = File(dbFile.path + BAK_WAL_SUFFIX)

        fun clearStaging() {
            pending.delete()
            settings.delete()
            File(pending.path + ".tmp").delete()
            File(settings.path + ".tmp").delete()
            marker.delete()
        }

        if (!marker.exists()) {
            // A staging that died before its marker: the files are not a complete restore.
            if (pending.exists() || settings.exists()) clearStaging()
            return Outcome.None
        }
        if (!pending.exists()) {
            clearStaging()
            return Outcome.MissingFile
        }

        // 1. Snapshot the current store, WAL included: at start-up the last process may have died with
        //    un-checkpointed pages, and the old code deleted them. Skipped when an interrupted earlier
        //    apply already took it (marker says swapping): the live file may now be the half copy.
        val resuming = runCatching { marker.readText().trim() }.getOrNull() == MARK_SWAPPING && bak.exists()
        val hadPrevious = resuming || dbFile.exists()
        if (!resuming) {
            try {
                bak.delete()
                bakWal.delete()
                if (dbFile.exists()) dbFile.copyTo(bak, overwrite = true)
                if (wal.exists()) wal.copyTo(bakWal, overwrite = true)
                marker.writeText(MARK_SWAPPING)
            } catch (e: IOException) {
                bak.delete()
                bakWal.delete()
                clearStaging()
                return Outcome.CopyFailed(e.message ?: "snapshot failed")
            }
        }

        // 2. Swap the file in and drop the old sidecars (they belong to the previous store).
        try {
            dbFile.parentFile?.mkdirs()
            pending.copyTo(dbFile, overwrite = true)
            wal.delete()
            shm.delete()
            journal.delete()
        } catch (e: IOException) {
            val restored = restoreSnapshot(hadPrevious, bak, bakWal, dbFile, wal, shm)
            clearStaging()
            return if (restored) {
                Outcome.CopyFailed(e.message ?: "copy failed")
            } else {
                Outcome.RollbackFailed(e.message ?: "copy failed", bak.name)
            }
        }

        // 3. Verify what landed. Nothing else has the file open, so a failure here is the copy itself.
        quickCheck(dbFile)?.let { complaint ->
            wal.delete()
            shm.delete()
            val outcome = when {
                !hadPrevious -> {
                    dbFile.delete()
                    Outcome.NoPrevious(complaint)
                }
                restoreSnapshot(true, bak, bakWal, dbFile, wal, shm) -> Outcome.RolledBack(complaint)
                else -> Outcome.RollbackFailed(complaint, bak.name)
            }
            clearStaging()
            return outcome
        }

        // 4. Settings only after the store landed (#1000); a bad entry applies fewer keys, never fails.
        if (settings.exists()) {
            runCatching { applySettings(settings.readText(Charsets.UTF_8)) }
                .onFailure { Log.w(TAG, "restored settings not applied", it) }
        }
        bak.delete()
        bakWal.delete()
        clearStaging()
        return Outcome.Applied
    }

    /** Put the snapshot back. True when the previous state is in place; false keeps [bak] on disk. */
    private fun restoreSnapshot(
        hadPrevious: Boolean, bak: File, bakWal: File, dbFile: File, wal: File, shm: File,
    ): Boolean {
        if (!hadPrevious) {
            dbFile.delete()
            wal.delete()
            shm.delete()
            return true
        }
        return runCatching {
            bak.copyTo(dbFile, overwrite = true)
            shm.delete()
            if (bakWal.exists()) bakWal.copyTo(wal, overwrite = true) else wal.delete()
        }.onSuccess {
            bak.delete()
            bakWal.delete()
        }.isSuccess
    }

    // ── Outcome surfacing ────────────────────────────────────────────────────────────────────────

    private fun record(context: Context, outcome: Outcome) {
        val detail = when (outcome) {
            is Outcome.CopyFailed -> outcome.detail
            is Outcome.RolledBack -> outcome.complaint
            is Outcome.NoPrevious -> outcome.complaint
            is Outcome.RollbackFailed -> outcome.complaint
            else -> ""
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(KEY_OUTCOME, outcome.code)
            .putString(KEY_DETAIL, DataBackup.readableComplaint(detail))
            .putString(KEY_KEPT_AS, (outcome as? Outcome.RollbackFailed)?.keptAs ?: "")
            .commit()
    }

    /** String resource and format args for a recorded outcome code, or null when nothing is pending. */
    internal fun messageSpec(code: String?, detail: String, keptAs: String): Pair<Int, List<String>>? =
        when (code) {
            "applied" -> R.string.m_restore_applied to emptyList()
            "missing" -> R.string.m_restore_missing to emptyList()
            "copy_failed" -> R.string.m_restore_copy_failed to listOf(detail)
            "rolled_back" -> R.string.m_restore_rolled_back to listOf(detail)
            "no_previous" -> R.string.m_restore_no_previous to listOf(detail)
            "rollback_failed" -> R.string.m_restore_rollback_failed to listOf(keptAs, detail)
            else -> null
        }

    /** Show the last start-up restore outcome once, then forget it. Called from `MonolithBoot.load`. */
    fun showPendingOutcome(context: Context) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val code = prefs.getString(KEY_OUTCOME, null) ?: return
        val spec = messageSpec(code, prefs.getString(KEY_DETAIL, "") ?: "", prefs.getString(KEY_KEPT_AS, "") ?: "")
        prefs.edit().remove(KEY_OUTCOME).remove(KEY_DETAIL).remove(KEY_KEPT_AS).apply()
        if (spec != null) {
            val (res, args) = spec
            Toast.makeText(context, context.getString(res, *args.toTypedArray()), Toast.LENGTH_LONG).show()
        }
    }
}
