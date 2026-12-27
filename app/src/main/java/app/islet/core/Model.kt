package app.islet.core

import app.islet.R
import android.os.SystemClock
import androidx.compose.ui.graphics.ImageBitmap

object IslandColors {
    val Orange = 0xFFFF9F0A.toInt()
    val Green = 0xFF30D158.toInt()
    val Red = 0xFFFF453A.toInt()
    val Blue = 0xFF0A84FF.toInt()
    val Indigo = 0xFF5E5CE6.toInt()
    val Yellow = 0xFFFFD60A.toInt()
    val White = 0xFFFFFFFF.toInt()
    val Gray = 0xFF8E8E93.toInt()
    val Teal = 0xFF2FD6A3.toInt()
    val Sky = 0xFF3D9BFF.toInt()
    val Lavender = 0xFFB9AEFF.toInt()
}

/** Higher rank wins the main island, the rest become bubbles. */
enum class ActivityKind(val rank: Int) {
    IncomingCall(100),
    Alarm(95),
    Call(90),
    Timer(80),
    Navigation(75),
    ScreenRecording(72),
    Transfer(65),
    Live(60),
    Stopwatch(58),
    MediaPlaying(50),
    Flashlight(40),
    Hotspot(30),
    Charging(25),
    MediaPaused(20),
}

enum class ActionRole { Pause, Resume, Stop, Add, Lap, Answer, Decline, HangUp, Snooze, Mute, Speaker, Generic }

class IslandAction(val label: String, val role: ActionRole, val run: () -> Unit)

enum class OutputType { Phone, Headphones, Speaker, Cast }

data class AudioOutput(val name: String, val type: OutputType)

interface MediaControls {
    fun playPause()
    fun next()
    fun previous()
    fun seekTo(positionMs: Long)
}

sealed interface LiveActivity {
    val key: String
    val kind: ActivityKind
    val packageName: String?
    val accent: Int
    val open: (() -> Unit)?
}

data class MediaActivity(
    override val key: String,
    override val packageName: String?,
    val title: String,
    val artist: String,
    val art: ImageBitmap?,
    override val accent: Int,
    val playing: Boolean,
    val durationMs: Long,
    val positionMs: Long,
    /** SystemClock.elapsedRealtime() at which [positionMs] was valid. */
    val positionAt: Long,
    val speed: Float,
    val canPrev: Boolean,
    val canNext: Boolean,
    val canSeek: Boolean,
    val controls: MediaControls,
    override val open: (() -> Unit)?,
    /** Dominant colours of the artwork, for the light around the player. */
    val palette: List<Int> = emptyList(),
    /** Where the sound comes out, and the system's switcher for it. */
    val output: AudioOutput? = null,
    val openOutput: (() -> Unit)? = null,
) : LiveActivity {
    override val kind: ActivityKind get() = if (playing) ActivityKind.MediaPlaying else ActivityKind.MediaPaused

    fun positionNow(nowElapsed: Long = SystemClock.elapsedRealtime()): Long {
        val p = if (playing) positionMs + ((nowElapsed - positionAt) * speed).toLong() else positionMs
        return if (durationMs > 0) p.coerceIn(0, durationMs) else p.coerceAtLeast(0)
    }
}

data class TimerActivity(
    override val key: String,
    override val packageName: String?,
    val label: String,
    /** true = timer counting down, false = stopwatch counting up. */
    val countDown: Boolean,
    val running: Boolean,
    /** Wall clock time (System.currentTimeMillis) the chronometer refers to. */
    val baseWallTime: Long,
    val staticText: String?,
    val actions: List<IslandAction>,
    override val open: (() -> Unit)?,
    override val accent: Int = IslandColors.Orange,
    /** [baseWallTime] comes from a text like "15:44", so it is only right to the second. */
    val rough: Boolean = false,
) : LiveActivity {
    override val kind: ActivityKind get() = if (countDown) ActivityKind.Timer else ActivityKind.Stopwatch

    fun display(now: Long = System.currentTimeMillis()): String = when {
        !running -> staticText ?: "–:––"
        countDown -> formatCountdown(baseWallTime - now)
        else -> formatElapsed(now - baseWallTime)
    }

    /** Counted down to the end, or paused there. */
    fun over(now: Long = System.currentTimeMillis()): Boolean = countDown &&
        if (running) baseWallTime <= now else staticText == null || staticText.startsWith("-") || clockMillis(staticText) == 0L

    /** What the island showed [before] fills in what the app leaves out. */
    fun after(before: LiveActivity?, now: Long = System.currentTimeMillis()): TimerActivity = when {
        before !is TimerActivity || before.key != key || before.countDown != countDown -> this
        // Every new text is a little late, so the earliest start is the right one. Otherwise the seconds would stumble.
        running -> if (rough && before.running && kotlin.math.abs(baseWallTime - before.baseWallTime) < 1_500) copy(baseWallTime = minOf(baseWallTime, before.baseWallTime)) else this
        actions.none { it.role == ActionRole.Resume } -> this
        // Paused, but the app doesn't say where, or its clock already went back to zero: at what was there a moment ago.
        else -> {
            val told = staticText?.let(::clockMillis)
            if (told == null || told < 3_000 && (countDown || before.running)) copy(staticText = before.display(now)) else this
        }
    }
}

data class AlarmActivity(
    override val key: String,
    override val packageName: String?,
    val title: String,
    val subtitle: String,
    val actions: List<IslandAction>,
    override val open: (() -> Unit)?,
    override val accent: Int = IslandColors.Orange,
) : LiveActivity {
    override val kind: ActivityKind get() = ActivityKind.Alarm
}

data class CallActivity(
    override val key: String,
    override val packageName: String?,
    val caller: String,
    val subtitle: String,
    val avatar: ImageBitmap?,
    val incoming: Boolean,
    /** Wall clock start of the call, if the dialer exposes it. */
    val startedAt: Long?,
    val actions: List<IslandAction>,
    override val open: (() -> Unit)?,
    override val accent: Int = IslandColors.Green,
    /** Colours of the picture, for the light around it. */
    val palette: List<Int> = emptyList(),
) : LiveActivity {
    override val kind: ActivityKind get() = if (incoming) ActivityKind.IncomingCall else ActivityKind.Call
}

data class NavigationActivity(
    override val key: String,
    override val packageName: String?,
    val primary: String,
    val secondary: String,
    val maneuver: ImageBitmap?,
    val appIcon: ImageBitmap?,
    override val open: (() -> Unit)?,
    /** −1 = left … 1 = right, see [Directions.turn]; null if unknown. */
    val turn: Float? = Directions.turn("$primary $secondary"),
    /** Lines, stops, times – whatever the app tells. */
    val trip: Trip = Trip(),
    /** What [trip] says, or what the pace of the countdown reveals. */
    val mode: TravelMode = trip.mode,
    override val accent: Int = when (mode) {
        TravelMode.Transit -> (trip.kind ?: LineKind.Train).color
        TravelMode.Ride -> 0xFFFFC21A.toInt()
        TravelMode.Walk -> 0xFF4DA3FF.toInt()
        else -> IslandColors.Green
    },
) : LiveActivity {
    /** Miles or kilometres: what the app writes counts, the region of the device decides if it writes neither. */
    val imperial: Boolean = Directions.imperial("$primary $secondary") ?: trip.imperial ?: Units.imperial

    /** Metres to the next manoeuvre. */
    val meters: Float? = Directions.meters(primary) ?: Directions.meters(secondary)
    override val kind: ActivityKind get() = ActivityKind.Navigation
}

data class LiveUpdateActivity(
    override val key: String,
    override val packageName: String?,
    val title: String,
    val text: String,
    val shortText: String?,
    val appIcon: ImageBitmap?,
    val largeIcon: ImageBitmap?,
    val progress: Float?,
    val indeterminate: Boolean,
    val chronoBase: Long?,
    val chronoCountDown: Boolean,
    val actions: List<IslandAction>,
    override val open: (() -> Unit)?,
    override val accent: Int,
) : LiveActivity {
    override val kind: ActivityKind get() = ActivityKind.Live

    fun trailingText(now: Long = System.currentTimeMillis()): String? = when {
        chronoBase != null && chronoCountDown -> formatCountdown(chronoBase - now)
        chronoBase != null -> formatElapsed(now - chronoBase)
        shortText != null -> shortText
        progress != null -> Texts.get(R.string.percent, (progress * 100).toInt())
        else -> null
    }
}

data class FlashlightActivity(
    val level: Int,
    val maxLevel: Int,
    val setLevel: (Int) -> Unit,
    val turnOff: () -> Unit,
    override val key: String = "torch",
) : LiveActivity {
    override val kind: ActivityKind get() = ActivityKind.Flashlight
    override val packageName: String? get() = null
    override val accent: Int get() = IslandColors.White
    override val open: (() -> Unit)? get() = null
}

data class ScreenRecordingActivity(
    override val key: String,
    /** SystemClock.elapsedRealtime() when recording became visible. */
    val startedAt: Long,
    val stop: (() -> Unit)?,
    override val open: (() -> Unit)? = null,
) : LiveActivity {
    override val kind: ActivityKind get() = ActivityKind.ScreenRecording
    override val packageName: String? get() = null
    override val accent: Int get() = IslandColors.Red
}

/** Quick Share and similar: a file on its way. */
data class TransferActivity(
    override val key: String,
    override val packageName: String?,
    val title: String,
    val text: String,
    val progress: Float?,
    val incoming: Boolean,
    val actions: List<IslandAction>,
    override val open: (() -> Unit)?,
) : LiveActivity {
    override val kind: ActivityKind get() = ActivityKind.Transfer
    override val accent: Int get() = IslandColors.Sky
}

data class HotspotActivity(
    override val open: (() -> Unit)?,
    override val key: String = "hotspot",
) : LiveActivity {
    override val kind: ActivityKind get() = ActivityKind.Hotspot
    override val packageName: String? get() = null
    override val accent: Int get() = IslandColors.Teal
}

enum class ChargeState { Charging, Paused, Full }

/** The phone is charging. Everything that isn't known yet stays null. */
data class ChargingActivity(
    val level: Int,
    val wireless: Boolean,
    val state: ChargeState,
    /** Power that reaches the battery, in watts. */
    val watts: Int?,
    val celsius: Int?,
    val minutes: Int?,
    /** Wall clock time at which the battery will be full. */
    val fullAt: Long?,
    val openSettings: (() -> Unit)?,
    override val key: String = "charge",
) : LiveActivity {
    override val kind: ActivityKind get() = ActivityKind.Charging
    override val packageName: String? get() = null
    override val accent: Int get() = IslandColors.Green
    // A press opens the details, the battery settings have a button of their own.
    override val open: (() -> Unit)? get() = null
    val fast: Boolean get() = state == ChargeState.Charging && (watts ?: 0) >= PowerMeter.FAST_WATTS
}

// ---------------------------------------------------------------------------------------------
// Short-lived system alerts (charging, silent mode, …). They take over the whole island briefly.
// ---------------------------------------------------------------------------------------------

enum class BtDeviceType { Headphones, Speaker, Watch, Car, Other }

sealed interface IslandAlert {
    val type: String
    val durationMs: Long

    /** Opens a stage with a 3D object (unless the user prefers slim alerts). */
    val isStage: Boolean get() = this !is UnlockAlert

    /** Shown in place (same entry, no cross-fade) when this alert's time is up. */
    val followUp: IslandAlert? get() = null
}

data class ChargingAlert(val level: Int, val low: Boolean = false, val wireless: Boolean = false) : IslandAlert {
    override val type: String get() = if (low) "lowbat" else "charge"
    override val durationMs: Long get() = if (low) 4600L else 4200L
}

data class RingerAlert(val mode: Int) : IslandAlert {
    override val type: String get() = "ringer"
    override val durationMs: Long get() = 2900L
}

data class FocusAlert(val on: Boolean) : IslandAlert {
    override val type: String get() = "focus"
    override val durationMs: Long get() = 3200L
}

data class BluetoothAlert(
    val address: String,
    val name: String,
    val device: BtDeviceType,
    val battery: Int?,
) : IslandAlert {
    override val type: String get() = "bt"
    override val durationMs: Long get() = 4400L
}

data class AirplaneAlert(val on: Boolean) : IslandAlert {
    override val type: String get() = "airplane"
    override val durationMs: Long get() = 3600L
}

data class NetworkAlert(val online: Boolean) : IslandAlert {
    override val type: String get() = "network"
    override val durationMs: Long get() = 3200L
}

data class PaymentAlert(val amount: String, val merchant: String, val open: (() -> Unit)? = null) : IslandAlert {
    override val type: String get() = "pay"
    override val durationMs: Long get() = 4600L
}

data class TransferDoneAlert(val name: String, val incoming: Boolean, val open: (() -> Unit)? = null) : IslandAlert {
    override val type: String get() = "transfer"
    override val durationMs: Long get() = 3600L
}

enum class UnlockStage { Scanning, Success, Closing }

/**
 * Face unlock, played as one continuous sequence on a single alert entry:
 *  • [UnlockStage.Scanning] while the lock screen waits for a face (rings orbit),
 *  • [UnlockStage.Success] once unlocked (rings merge into a circle, a check draws),
 *  • [UnlockStage.Closing] the square drops back to pill height before the width returns.
 * [direct] = unlocked without a scan beforehand (fingerprint/PIN), which needs a bit longer
 * because the rings first have to appear and orbit.
 */
data class UnlockAlert(
    val stage: UnlockStage = UnlockStage.Success,
    val direct: Boolean = false,
    val at: Long = SystemClock.elapsedRealtime(),
) : IslandAlert {
    override val type: String get() = "unlock"
    override val durationMs: Long
        get() = when (stage) {
            UnlockStage.Scanning -> 4_500L
            UnlockStage.Success -> if (direct) 1_800L else 1_700L
            UnlockStage.Closing -> 280L
        }
    override val followUp: IslandAlert?
        get() = if (stage == UnlockStage.Success) copy(stage = UnlockStage.Closing) else null
}

data class NotificationAlert(
    val key: String,
    val packageName: String?,
    val appName: String,
    val title: String,
    val text: String,
    val icon: ImageBitmap?,
    val appIcon: ImageBitmap?,
    val open: (() -> Unit)?,
    /** Colour of the app, for the light. */
    val accent: Int = IslandColors.Sky,
    /** What can be done right here, without typing. */
    val actions: List<IslandAction> = emptyList(),
    /** One of several in a row: comes in without the big entrance. */
    val quiet: Boolean = false,
    /** How often the text has been swapped while it was on screen. */
    val update: Int = 0,
) : IslandAlert {
    override val type: String get() = "notif"
    override val durationMs: Long get() = if (quiet) 3800L else if (actions.isEmpty()) 5200L else 6400L
}

data class AlertEntry(val alert: IslandAlert, val id: Long)

/** Some app is using the microphone or the camera right now. */
data class PrivacyState(val microphone: Boolean = false, val camera: Boolean = false)

enum class NetKind { None, Wifi, Mobile }

/** What the empty island can tell. [minute] is the wall clock time of the last full minute, 0 = nobody asked yet. */
data class PhoneStatus(val level: Int = 80, val charging: Boolean = false, val net: NetKind = NetKind.Wifi, val bars: Int = 4, val minute: Long = 0L)

/** Gemini is on screen. [listening] = the microphone is in use for it. */
data class GeminiState(val listening: Boolean = false)

// ---------------------------------------------------------------------------------------------

/** "1:05:44" in milliseconds, null if it is no time. */
fun clockMillis(time: String): Long? =
    time.split(':').takeIf { it.size in 2..3 }?.fold(0L) { sum, part -> sum * 60 + (part.toLongOrNull() ?: return null) }?.times(1_000)

fun formatElapsed(ms: Long): String {
    val t = ms.coerceAtLeast(0) / 1000
    val h = t / 3600
    val m = (t % 3600) / 60
    val s = t % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}

fun formatCountdown(ms: Long): String {
    val t = (ms.coerceAtLeast(0) + 999) / 1000
    val h = t / 3600
    val m = (t % 3600) / 60
    val s = t % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}
