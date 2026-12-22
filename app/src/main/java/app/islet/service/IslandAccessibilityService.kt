package app.islet.service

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
        gemini = GeminiMonitor(this).also { g ->
            g.start()
            controller.onGeminiRequested = g::summon
            controller.onGeminiDismissed = g::finish
        }
        IslandHub.accessibilityRunning.value = true
    }

    /** Only the name of the window is used, to notice Gemini. Its content is not accessible to Islet. */
    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event?.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        gemini?.onWindow(event.packageName?.toString(), event.className?.toString())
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
        monitor?.stop()
        monitor = null
        device?.stop()
        device = null
        speed?.stop()
        speed = null
        gemini?.stop()
        gemini = null
        overlay?.detach()
        overlay = null
        IslandHub.accessibilityRunning.value = false
    }
}
