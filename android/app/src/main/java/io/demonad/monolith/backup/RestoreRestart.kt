package io.demonad.monolith.backup

import android.content.Context
import android.content.Intent
import android.widget.Toast
import io.demonad.monolith.MonolithVocab
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/**
 * The one restart after a staged restore ([PendingRestore.stage] returned `NeedsRestart`).
 *
 * The staged file is swapped in only at the next process start ([PendingRestore.applyIfPresent]). A Toast
 * asking the user to "fully close and reopen" does not get there: with "Keep connected in background" on
 * (the default) the foreground connection service keeps the process alive after the app is swiped away,
 * so the strap keeps syncing (and the strap trims what it acked) into the CURRENT store. Whenever the
 * process finally dies, possibly days later, the staged backup replaces that store and the newer,
 * non-resendable history is gone. Upstream's Backup & sync screen already relaunches (#57); this is the
 * same sequence as a shared helper so every restore entry point does it.
 *
 * Runs under [NonCancellable]: the caller's scope is a screen scope that is cancelled when the user
 * navigates away, and the restart is the data-safety step. Call on the main thread.
 */
object RestoreRestart {
    /** Lets the Toast render before the process exits. */
    const val TOAST_MS = 800L

    suspend fun now(context: Context) {
        val app = context.applicationContext
        Toast.makeText(app, MonolithVocab.label("Backup restored — restarting NOOP…"), Toast.LENGTH_LONG).show()
        withContext(NonCancellable) {
            delay(TOAST_MS)
            app.packageManager.getLaunchIntentForPackage(app.packageName)
                ?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                ?.let { app.startActivity(it) }
            Runtime.getRuntime().exit(0)
        }
    }
}
