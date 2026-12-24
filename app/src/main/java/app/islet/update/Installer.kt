package app.islet.update

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import androidx.core.content.IntentCompat
import java.io.IOException

/**
 * Hands a new version to Android. Android asks once more before it installs, the first time also whether Islet may
 * install apps at all, and it only accepts files that carry the same signature as the installed Islet.
 */
internal object Installer {
    class WrongFile : IOException("The checksum doesn't match")

    /** Loads the file straight into the installation, so nothing stays behind on the phone. */
    fun install(context: Context, update: Update, onProgress: (Float) -> Unit) {
        val installer = context.packageManager.packageInstaller
        installer.mySessions.forEach { runCatching { installer.abandonSession(it.sessionId) } }
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
            setAppPackageName(context.packageName)
            if (update.size > 0) setSize(update.size)
        }
        val id = installer.createSession(params)
        try {
            installer.openSession(id).use { session ->
                val sum = session.openWrite("Islet.apk", 0, -1).use { out ->
                    Github.load(update, out, onProgress).also { session.fsync(out) }
                }
                if (update.sha256 != null && update.sha256 != sum) throw WrongFile()
                val result = Intent(context, InstallReceiver::class.java).setPackage(context.packageName)
                session.commit(PendingIntent.getBroadcast(context, id, result, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE).intentSender)
            }
        } catch (e: Throwable) {
            runCatching { installer.abandonSession(id) }
            throw e
        }
    }
}

/** Android reports here: first with its question, then with the result. */
class InstallReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                val question = IntentCompat.getParcelableExtra(intent, Intent.EXTRA_INTENT, Intent::class.java) ?: return
                runCatching { context.startActivity(question.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.onFailure { UpdateCenter.finished(false) }
            }
            // Cancelled in Android's question: the page is still there, nothing went wrong.
            PackageInstaller.STATUS_SUCCESS, PackageInstaller.STATUS_FAILURE_ABORTED -> UpdateCenter.finished(true)
            else -> UpdateCenter.finished(false)
        }
    }
}
