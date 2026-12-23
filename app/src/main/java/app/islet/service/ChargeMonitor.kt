package app.islet.service

import androidx.core.content.ContextCompat
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.PowerManager
import app.islet.core.ChargeState
import app.islet.core.ChargingActivity
import app.islet.core.IslandHub
import app.islet.core.PowerMeter
import app.islet.data.SettingsStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** Battery level, power, temperature and remaining time while the phone charges. Needs no permission. */
class ChargeMonitor(private val context: Context) {
    private val battery = context.getSystemService(BatteryManager::class.java)
    private val power = context.getSystemService(PowerManager::class.java)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val plugged = MutableStateFlow(false)
    private val meter = PowerMeter()
    private var latest: Intent? = null
    private val settings = ::openBatterySettings

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context, intent: Intent) = onBattery(intent)
    }

    fun start() {
        // The last state comes back right away.
        ContextCompat.registerReceiver(context, receiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED), ContextCompat.RECEIVER_EXPORTED)?.let(::onBattery)
        scope.launch {
            combine(plugged, SettingsStore.state) { p, s -> p && s.chargingIsland }.distinctUntilChanged().collectLatest { on ->
                if (!on) {
                    meter.reset()
                    IslandHub.remove(KEY)
                    return@collectLatest
                }
                while (true) {
                    // Nobody looks at it while the screen is off.
                    if (power.isInteractive) publish()
                    delay(if (power.isInteractive) 4_000 else 20_000)
                }
            }
        }
    }

    fun stop() {
        runCatching { context.unregisterReceiver(receiver) }
        scope.cancel()
        IslandHub.remove(KEY)
    }

    private fun onBattery(intent: Intent) {
        latest = intent
        plugged.value = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0
        if (plugged.value && SettingsStore.current.chargingIsland) publish()
    }

    private fun publish() {
        val i = latest ?: return
        val scale = i.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
        val level = (i.getIntExtra(BatteryManager.EXTRA_LEVEL, 0) * 100 / scale).coerceIn(0, 100)
        val status = i.getIntExtra(BatteryManager.EXTRA_STATUS, BatteryManager.BATTERY_STATUS_UNKNOWN)
        val state = when {
            status == BatteryManager.BATTERY_STATUS_FULL || level >= 100 -> ChargeState.Full
            status == BatteryManager.BATTERY_STATUS_CHARGING -> ChargeState.Charging
            // Plugged in, but waiting: battery limit, too warm, or a charger that is too weak.
            else -> ChargeState.Paused
        }
        val charging = state == ChargeState.Charging
        val ms = if (charging) runCatching { battery.computeChargeTimeRemaining() }.getOrDefault(-1L).takeIf { it in 1..MAX_TIME } else null
        val tenths = i.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0)
        IslandHub.put(
            ChargingActivity(
                level = level,
                wireless = i.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) == BatteryManager.BATTERY_PLUGGED_WIRELESS,
                state = state,
                watts = if (charging) meter.add(battery.getLongProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW), i.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0), level) else null,
                celsius = (tenths / 10f).roundToInt().takeIf { tenths != 0 && it in -30..90 },
                minutes = ms?.let { ((it + 59_999) / 60_000).toInt() },
                // Whole minutes, so the island only redraws when something visible changes.
                fullAt = ms?.let { (System.currentTimeMillis() + it) / 60_000 * 60_000 },
                openSettings = settings,
            )
        )
    }

    private fun openBatterySettings() {
        runCatching { context.startActivity(Intent(Intent.ACTION_POWER_USAGE_SUMMARY).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }

    companion object {
        private const val KEY = "charge"
        private const val MAX_TIME = 24 * 3_600_000L
    }
}
