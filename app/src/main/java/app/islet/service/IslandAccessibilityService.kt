package app.islet.service

import app.islet.MainActivity
import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.content.res.Configuration
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import app.islet.core.IslandHub
import app.islet.data.SettingsStore
import app.islet.overlay.IslandOverlayController

/**
 * Hosts the island. An accessibility overlay may draw above the status bar and on the
 * lock screen, which a normal "draw over other apps" window can't.
 */
class IslandAccessibilityService : AccessibilityService() {
    private var overlay: IslandOverlayController? = null
    private var monitor: SystemEventsMonitor? = null
    private var gemini: GeminiMonitor? = null
    private var device: DeviceStateMonitor? = null
    private var speed: SpeedMonitor? = null
    private var charge: ChargeMonitor? = null
    private var updates: UpdateMonitor? = null
    private var status: StatusMonitor? = null

    override fun onServiceConnected() {
        super.onServiceConnected()
        SettingsStore.init(this)
        val controller = IslandOverlayController(this)
        overlay = controller
        try {
            controller.attach()
        } catch (e: Exception) {
            Log.e("Islet", "Could not attach overlay", e)
        }
        controller.onConfigurationChanged(resources.configuration)
        monitor = SystemEventsMonitor(this) { locked -> controller.setLocked(locked) }.also { it.start() }
        device = DeviceStateMonitor(this).also { it.start() }
        speed = SpeedMonitor(this).also { it.start() }
        charge = ChargeMonitor(this).also { it.start() }
        updates = UpdateMonitor(this).also { it.start() }
        status = StatusMonitor(this).also { it.start() }
        gemini = GeminiMonitor(this).also { g ->
            g.start()
            controller.onGeminiRequested = g::summon
            controller.onGeminiDismissed = g::finish
        }
        HangUp.service = this
        IslandHub.accessibilityRunning.value = true
    }

    /** Only the name of the window is used, to notice Gemini. Its content is not accessible to Islet. */
    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event?.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val pkg = event.packageName?.toString()
        val name = event.className?.toString()
        gemini?.onWindow(pkg, name)
        // The island's own windows, the system bars and the keyboard don't change which app is in front.
        if (pkg != null && pkg !in NOT_IN_FRONT && name?.startsWith("android.inputmethodservice.") != true && (pkg != packageName || name == MainActivity::class.java.name)) {
            overlay?.frontPackage = pkg
            IslandHub.frontPackage = pkg
            IslandNotificationListener.instance?.onOpened(pkg)
        }
    }

    override fun onInterrupt() = Unit

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        overlay?.onConfigurationChanged(newConfig)
    }

    override fun onUnbind(intent: Intent?): Boolean {
        teardown()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        teardown()
        super.onDestroy()
    }

    private fun teardown() {
        if (HangUp.service === this) HangUp.service = null
        monitor?.stop()
        monitor = null
        device?.stop()
        device = null
        speed?.stop()
        speed = null
        charge?.stop()
        charge = null
        updates?.stop()
        updates = null
        status?.stop()
        status = null
        gemini?.stop()
        gemini = null
        overlay?.detach()
        overlay = null
        IslandHub.accessibilityRunning.value = false
    }

    private companion object {
        val NOT_IN_FRONT = setOf("android", "com.android.systemui")
    }
}
