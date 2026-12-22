package app.islet.ui

import app.islet.service.SpeedMonitor
import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import app.islet.service.IslandAccessibilityService
import app.islet.service.IslandNotificationListener

data class SetupStatus(
    val accessibility: Boolean = false,
    val listener: Boolean = false,
    val bluetooth: Boolean = false,
    val location: Boolean = false,
    val battery: Boolean = false,
) {
    val ready: Boolean get() = accessibility && listener
}

object Setup {
    fun read(context: Context): SetupStatus {
        val a11y = ComponentName(context, IslandAccessibilityService::class.java)
        val enabled = Settings.Secure.getString(context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES).orEmpty()
        return SetupStatus(
            accessibility = enabled.split(':').any { ComponentName.unflattenFromString(it) == a11y },
            listener = NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName),
            bluetooth = context.checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED,
            location = SpeedMonitor.allowed(context),
            battery = context.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(context.packageName),
        )
    }

    private fun start(context: Context, intent: Intent, fallback: Intent? = null) {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }.onFailure {
            fallback?.let { f -> runCatching { context.startActivity(f.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } }
        }
    }

    fun openAccessibility(context: Context) {
        val cn = ComponentName(context, IslandAccessibilityService::class.java).flattenToString()
        val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
            putExtra(":settings:fragment_args_key", cn)
            putExtra(":settings:show_fragment_args", Bundle().apply { putString(":settings:fragment_args_key", cn) })
        }
        start(context, intent)
    }

    fun openNotificationAccess(context: Context) {
        val cn = ComponentName(context, IslandNotificationListener::class.java).flattenToString()
        start(
            context,
            Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS).putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME, cn),
            Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS),
        )
    }

    fun openAppInfo(context: Context) {
        start(context, Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + context.packageName)))
    }

    @android.annotation.SuppressLint("BatteryLife")
    fun requestBatteryExemption(context: Context) {
        start(
            context,
            Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:" + context.packageName)),
            Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS),
        )
    }
}
