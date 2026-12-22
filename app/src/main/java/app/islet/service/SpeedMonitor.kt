package app.islet.service

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Handler
import android.os.Looper
import app.islet.core.IslandHub
import app.islet.core.NavigationActivity
import app.islet.core.TravelMode
import app.islet.data.SettingsStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

/**
 * Speed for the navigation panel. Listens to the location only while a navigation is running and only if
 * the user allowed it. Nothing but the current speed is kept, and Islet has no internet access.
 */
class SpeedMonitor(private val context: Context) {
    private val manager = context.getSystemService(LocationManager::class.java)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val handler = Handler(Looper.getMainLooper())
    private var listening = false
    private var last: Location? = null

    private val forget = Runnable { IslandHub.speed.value = null }

    private val listener = LocationListener { l ->
        val before = last
        last = l
        val speed = when {
            l.hasSpeed() -> l.speed
            before != null && l.elapsedRealtimeNanos > before.elapsedRealtimeNanos ->
                l.distanceTo(before) / ((l.elapsedRealtimeNanos - before.elapsedRealtimeNanos) / 1_000_000_000f)
            else -> return@LocationListener
        }
        IslandHub.speed.value = if (speed < 0.5f) 0f else speed.coerceAtMost(120f)
        handler.removeCallbacks(forget)
        handler.postDelayed(forget, STALE_MS)
    }

    fun start() {
        scope.launch {
            combine(IslandHub.activities, SettingsStore.state) { acts, s ->
                s.navigation && s.speed && acts.values.any { it is NavigationActivity && it.mode != TravelMode.Transit && it.mode != TravelMode.Ride && it.mode != TravelMode.Walk && !it.key.startsWith("demo:") }
            }.distinctUntilChanged().collect { wanted -> if (wanted) listen() else rest() }
        }
    }

    fun stop() {
        scope.cancel()
        rest()
    }

    @SuppressLint("MissingPermission")
    private fun listen() {
        if (listening || !allowed(context)) return
        val provider = listOf(LocationManager.FUSED_PROVIDER, LocationManager.GPS_PROVIDER).firstOrNull { it in manager.allProviders } ?: return
        listening = runCatching { manager.requestLocationUpdates(provider, 1_000L, 0f, listener, Looper.getMainLooper()) }.isSuccess
    }

    private fun rest() {
        if (listening) manager.removeUpdates(listener)
        listening = false
        last = null
        handler.removeCallbacks(forget)
        IslandHub.speed.value = null
    }

    companion object {
        private const val STALE_MS = 7_000L

        fun allowed(context: Context) = context.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
    }
}
