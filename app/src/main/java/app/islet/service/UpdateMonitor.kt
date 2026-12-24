package app.islet.service

import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.core.content.ContextCompat
import app.islet.MainActivity
import app.islet.core.CallActivity
import app.islet.core.IslandHub
import app.islet.core.NavigationActivity
import app.islet.data.SettingsStore
import app.islet.ui.updateAlert
import app.islet.update.UpdateCenter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Mentions a new version in the island, once per version. Does nothing at all while the search for updates is off. */
class UpdateMonitor(private val context: Context) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val keyguard = context.getSystemService(KeyguardManager::class.java)
    private var job: Job? = null

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context, intent: Intent) = unlocked()
    }

    fun start() {
        val filter = IntentFilter(Intent.ACTION_USER_PRESENT).apply { addAction(Intent.ACTION_SCREEN_ON) }
        ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_EXPORTED)
    }

    fun stop() {
        runCatching { context.unregisterReceiver(receiver) }
        scope.cancel()
    }

    private fun unlocked() {
        if (!SettingsStore.current.autoUpdate || keyguard.isKeyguardLocked || job?.isActive == true) return
        job = scope.launch {
            // After the unlock animation, and not in the middle of something important.
            delay(5_000)
            if (keyguard.isKeyguardLocked || IslandHub.activities.value.values.any { it is CallActivity || it is NavigationActivity }) return@launch
            val update = UpdateCenter.forIsland() ?: return@launch
            IslandHub.showNotification(updateAlert(context, update.version) {
                context.startActivity(Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            })
        }
    }
}
