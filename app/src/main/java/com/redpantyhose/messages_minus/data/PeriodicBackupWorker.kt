package com.redpantyhose.messages_minus.data

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ListenableWorker
import androidx.work.WorkerParameters
import com.redpantyhose.messages_minus.MessagesApplication
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Writes an automatic backup (issue #290), encrypted like every backup with
 * the PIN entered when automatic backups were turned on (#17). A worker
 * cannot ask for a PIN, so that PIN is kept in [BackupPinVault]; without it
 * nothing is written and the reason is recorded for Settings.
 */
class PeriodicBackupWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = AutomaticBackup.run(applicationContext, runAttemptCount)
}

/**
 * A one-shot retry of a failed automatic backup, kept off the periodic cadence.
 *
 * A distinct class so the periodic job stays the only [PeriodicBackupWorker]
 * WorkManager holds; the scheduling tests read the schedule back by that class.
 */
class BackupRetryWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = AutomaticBackup.run(applicationContext, runAttemptCount)
}

/**
 * The shared body of an automatic backup.
 *
 * A transient failure is retried with WorkManager's exponential backoff, so a
 * momentary storage or MediaStore error costs seconds rather than a whole
 * interval. The retries are capped and then reported as success, because
 * returning failure would cancel the periodic schedule itself.
 */
internal object AutomaticBackup {

    /** Retries on top of the first run; keeps a broken destination finite. */
    const val RETRY_LIMIT = 3

    suspend fun run(appContext: Context, runAttemptCount: Int): ListenableWorker.Result {
        val app = appContext as? MessagesApplication ?: return ListenableWorker.Result.success()
        val repository = app.repository
        val settings = repository.settings
        if (!settings.periodicBackupEnabled) return ListenableWorker.Result.success()
        // Privacy mode turns backups off entirely; skip without recording a
        // failed export on every tick.
        if (!BackupPolicy.isBackupAllowed(settings.privacyModeEnabled)) {
            return ListenableWorker.Result.success()
        }
        val pin = BackupPinVault.load(appContext)
        if (pin == null) {
            // Settings must not say "on" for backups that can't be made.
            settings.periodicBackupEnabled = false
            PeriodicBackupScheduler.apply(appContext, false, settings.periodicBackupInterval)
            settings.lastBackupAt = System.currentTimeMillis()
            settings.lastBackupOk = false
            settings.lastBackupDetail = "No PIN for automatic backups: turn them off and on again with a PIN"
            return ListenableWorker.Result.success()
        }
        val result = withContext(Dispatchers.IO) {
            repository.backupDatabaseAutomatic(appContext, pin)
        }
        settings.lastBackupAt = System.currentTimeMillis()
        return when (result) {
            is Repository.ExportResult.Success -> {
                settings.lastBackupOk = true
                settings.lastBackupDetail = "Saved ${result.fileName}"
                ListenableWorker.Result.success()
            }
            is Repository.ExportResult.Error -> {
                settings.lastBackupOk = false
                settings.lastBackupDetail = result.message
                if (result.transient && runAttemptCount < RETRY_LIMIT) {
                    ListenableWorker.Result.retry()
                } else {
                    ListenableWorker.Result.success()
                }
            }
        }
    }
}

/**
 * Keep-newest-N rotation for automatic backups.
 *
 * Names are `messages_auto_<epochMillis>.enc` (see Repository.writeBackup),
 * so the embedded number is the age order. Manual exports
 * (`messages_backup_*`) are the user's deliberate archive and are never
 * pruned; neither are plaintext copies older versions wrote, which the user
 * deletes themselves.
 */
object PeriodicBackupRotation {

    const val PREFIX = "messages_auto_"

    /** Automatic copies kept; older ones are pruned on the next run. */
    const val KEEP = 3

    fun isAutomaticBackupName(name: String): Boolean =
        name.startsWith(PREFIX) && name.endsWith(".enc")

    /** Names to delete so at most [keep] newest automatic backups remain. */
    fun filesToPrune(names: Collection<String>, keep: Int = KEEP): List<String> {
        if (keep < 0) return names.filter { isAutomaticBackupName(it) }
        return names.filter { isAutomaticBackupName(it) }
            .sortedByDescending { embeddedMillis(it) }
            .drop(keep)
    }

    private fun embeddedMillis(name: String): Long =
        name.removePrefix(PREFIX).removeSuffix(".enc").toLongOrNull()
            ?: Long.MIN_VALUE
}
