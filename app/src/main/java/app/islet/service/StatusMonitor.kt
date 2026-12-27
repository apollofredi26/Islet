package app.islet.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.wifi.WifiManager
import android.os.BatteryManager
import android.os.Handler
import android.os.Looper
import android.telephony.TelephonyManager
import androidx.core.content.ContextCompat
import app.islet.core.IslandHub
import app.islet.core.NetKind
import app.islet.data.IslandSettings
import app.islet.data.RestInfo
import app.islet.data.SettingsStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Time, battery and internet for the empty island. Listens only while one of them is shown there. Needs no permission. */
class StatusMonitor(private val context: Context) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val handler = Handler(Looper.getMainLooper())
    private val connectivity = context.getSystemService(ConnectivityManager::class.java)
    private val wifi = context.getSystemService(WifiManager::class.java)
    private val phone = context.getSystemService(TelephonyManager::class.java)
    private var listening = false

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context, intent: Intent) {
            if (intent.action == Intent.ACTION_BATTERY_CHANGED) onBattery(intent) else {
                minute()
                // The strength of the mobile network has no message of its own without a permission.
                mobileBars()
            }
        }
    }

    private val network = object : ConnectivityManager.NetworkCallback() {
        override fun onCapabilitiesChanged(network: Network, c: NetworkCapabilities) {
            val kind = when {
                c.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) && !c.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> NetKind.Mobile
                else -> NetKind.Wifi
            }
            val bars = when {
                kind == NetKind.Mobile -> bars()
                c.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) && c.signalStrength != NetworkCapabilities.SIGNAL_STRENGTH_UNSPECIFIED -> level(c.signalStrength)
                // A cable, or a VPN that doesn't say.
                else -> FULL
            }
            IslandHub.phone.update { it.copy(net = kind, bars = bars) }
        }

        override fun onLost(network: Network) = IslandHub.phone.update { it.copy(net = NetKind.None, bars = 0) }
    }

    private fun level(rssi: Int) = runCatching { wifi.calculateSignalLevel(rssi) * FULL / wifi.maxSignalLevel.coerceAtLeast(1) }.getOrDefault(FULL).coerceIn(0, FULL)

    private fun bars() = runCatching { phone.signalStrength?.level }.getOrNull()?.coerceIn(0, FULL) ?: FULL

    private fun mobileBars() = IslandHub.phone.update { if (it.net == NetKind.Mobile) it.copy(bars = bars()) else it }

    private fun minute() = IslandHub.phone.update { it.copy(minute = System.currentTimeMillis() / 60_000 * 60_000) }

    private fun onBattery(i: Intent) {
        val level = i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = i.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
        if (level < 0 || scale <= 0) return
        IslandHub.phone.update { it.copy(level = level * 100 / scale, charging = i.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0) }
    }

    fun start() {
        scope.launch { SettingsStore.state.map(::wanted).distinctUntilChanged().collect { if (it) listen() else silence() } }
    }

    private fun wanted(s: IslandSettings) = s.enabled && s.showIdle && (s.restLeft != RestInfo.None || s.restRight != RestInfo.None)

    private fun listen() {
        if (listening) return
        listening = true
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_BATTERY_CHANGED)
            addAction(Intent.ACTION_TIME_TICK)
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
            // While the phone sleeps no minute is announced, so it has to catch up.
            addAction(Intent.ACTION_SCREEN_ON)
        }
        // The last state of the battery comes back right away.
        ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_EXPORTED)?.let(::onBattery)
        if (connectivity.activeNetwork == null) IslandHub.phone.update { it.copy(net = NetKind.None, bars = 0) }
        runCatching { connectivity.registerDefaultNetworkCallback(network, handler) }
        minute()
    }

    private fun silence() {
        if (!listening) return
        listening = false
        runCatching { context.unregisterReceiver(receiver) }
        runCatching { connectivity.unregisterNetworkCallback(network) }
    }

    fun stop() {
        silence()
        scope.cancel()
    }

    private companion object {
        const val FULL = 4
    }
}
