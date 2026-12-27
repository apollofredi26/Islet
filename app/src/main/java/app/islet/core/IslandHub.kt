package app.islet.core

import android.os.SystemClock
import app.islet.data.SettingsStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap

/**
 * Process-wide state shared by the notification listener, the accessibility overlay,
 * the system monitors and the settings UI (demo buttons).
 */
object IslandHub {
    private val main = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _activities = MutableStateFlow<Map<String, LiveActivity>>(emptyMap())
    val activities: StateFlow<Map<String, LiveActivity>> = _activities.asStateFlow()
    private val firstSeen = ConcurrentHashMap<String, Long>()

    private val _alert = MutableStateFlow<AlertEntry?>(null)
    val alert: StateFlow<AlertEntry?> = _alert.asStateFlow()
    private class Waiting(val alert: IslandAlert, val since: Long)

    private val queue = ArrayDeque<Waiting>()
    private var alertJob: Job? = null
    private var seq = 0L

    /** The display is off, see [setAsleep]. */
    var asleep = false
        private set
    private var awakeSince = 0L

    /** Milliseconds since the display came on, null = it is off. */
    val awakeFor: Long? get() = if (asleep) null else SystemClock.elapsedRealtime() - awakeSince

    /** App whose window is in front, as far as its name was seen. */
    var frontPackage: String? = null

    /** Set while Gemini is on screen, see GeminiMonitor. */
    val gemini = MutableStateFlow<GeminiState?>(null)

    val privacy = MutableStateFlow(PrivacyState())

    /** Time, battery and internet for the empty island, see StatusMonitor. */
    val phone = MutableStateFlow(PhoneStatus())

    /** Current speed in m/s while navigating, null = unknown or not allowed. */
    val speed = MutableStateFlow<Float?>(null)

    val accessibilityRunning = MutableStateFlow(false)
    val listenerConnected = MutableStateFlow(false)

    fun since(key: String): Long = firstSeen[key] ?: Long.MAX_VALUE

    operator fun get(key: String): LiveActivity? = _activities.value[key]

    fun put(activity: LiveActivity) {
        firstSeen.putIfAbsent(activity.key, SystemClock.elapsedRealtime())
        _activities.update { it + (activity.key to activity) }
    }

    fun remove(key: String) {
        firstSeen.remove(key)
        _activities.update { if (key in it) it - key else it }
    }

    fun removeWhere(predicate: (String) -> Boolean) {
        _activities.update { map ->
            val keep = map.filterKeys { !predicate(it) }
            (map.keys - keep.keys).forEach { firstSeen.remove(it) }
            if (keep.size == map.size) map else keep
        }
    }

    fun showAlert(alert: IslandAlert) {
        main.launch {
            val current = _alert.value
            when {
                asleep -> enqueue(alert)
                current == null -> show(alert)
                current.alert.type == alert.type || stays(current.alert) -> show(alert)
                else -> enqueue(alert)
            }
        }
    }

    private fun enqueue(alert: IslandAlert) {
        queue.removeAll { it.alert.type == alert.type }
        queue.addLast(Waiting(alert, SystemClock.elapsedRealtime()))
        while (queue.size > 3) queue.removeFirst()
    }

    /**
     * The display went off or on. Alerts are for someone who is looking: while it is off they only wait, and what has
     * waited too long is dropped. Without this they would freeze, because in deep sleep the clock behind every delay
     * stands still, and come up one after the other in the morning.
     */
    fun setAsleep(value: Boolean) {
        main.launch {
            if (asleep == value) return@launch
            asleep = value
            if (!value) awakeSince = SystemClock.elapsedRealtime()
            alertJob?.cancel()
            if (value) {
                queue.clear()
                _alert.value = null
            } else next()
        }
    }

    private val pacer = NotificationPacer()
    private var notificationSince = 0L

    /** Notifications come in bursts. Only the first one of an app gets the big entrance, see [NotificationPacer]. */
    fun showNotification(alert: NotificationAlert) {
        main.launch {
            val current = _alert.value
            val shown = current?.alert as? NotificationAlert
            val app = alert.packageName ?: alert.appName
            val now = SystemClock.elapsedRealtime()
            when (pacer.next(app, visible = shown != null && (shown.packageName ?: shown.appName) == app, now)) {
                NotificationPacer.Show.Full -> { notificationSince = now; showAlert(alert) }
                NotificationPacer.Show.Quiet -> { notificationSince = now; showAlert(alert.copy(quiet = true)) }
                NotificationPacer.Show.Skip -> Unit
                NotificationPacer.Show.Update -> if (current != null && shown != null) {
                    // The same sender keeps the picture that is already there, so nothing jumps.
                    _alert.value = current.copy(
                        alert = alert.copy(
                            icon = if (alert.title == shown.title) shown.icon else alert.icon, appIcon = shown.appIcon, accent = shown.accent,
                            quiet = shown.quiet, update = shown.update + 1,
                        )
                    )
                    // A busy chat must not keep the island open for ever.
                    if (now - notificationSince < BURST_MS && !stays(alert)) restartTimer(lasts(alert.copy(quiet = true)))
                }
            }
        }
    }

    /** Update the alert that is on screen right now without restarting its animation. */
    fun updateAlert(transform: (IslandAlert) -> IslandAlert?) {
        main.launch {
            val current = _alert.value ?: return@launch
            val next = transform(current.alert) ?: return@launch
            _alert.value = current.copy(alert = next)
        }
    }

    fun dismissAlert() {
        main.launch {
            alertJob?.cancel()
            next()
        }
    }

    /**
     * Swap the visible alert of the same type while keeping its entry (the content morphs in
     * place) and restart its timer. Shows it normally if nothing of that type is visible.
     */
    fun replaceAlertInPlace(alert: IslandAlert) {
        main.launch {
            val current = _alert.value
            queue.removeAll { it.alert.type == alert.type }
            when {
                asleep -> enqueue(alert)
                current != null && current.alert.type == alert.type -> {
                    _alert.value = current.copy(alert = alert)
                    restartTimer(alert.durationMs)
                }
                current == null -> show(alert)
                else -> queue.addFirst(Waiting(alert, SystemClock.elapsedRealtime()))
            }
        }
    }

    fun dismissAlertOfType(type: String) {
        main.launch {
            queue.removeAll { it.alert.type == type }
            if (_alert.value?.alert?.type == type) {
                alertJob?.cancel()
                next()
            }
        }
    }

    private fun show(alert: IslandAlert) {
        _alert.value = AlertEntry(alert, ++seq)
        val s = SettingsStore.current
        val entrance = if (alert.isStage && s.big(alert.topic) && (alert as? NotificationAlert)?.quiet != true) ENTRANCE_MS else 0L
        restartTimer(if (stays(alert)) null else lasts(alert) + entrance)
    }

    private const val BURST_MS = 10_000L

    /** Longer than two alerts take, and short enough that nothing old comes up. */
    private const val STALE_MS = 15_000L

    /** The flight of the 3D object must not shorten the time to read. */
    private const val ENTRANCE_MS = 750L

    /** A notification someone wants to swipe away themself. Everything else comes before it. */
    private fun stays(alert: IslandAlert) = alert is NotificationAlert && SettingsStore.current.noteSeconds == 0

    private fun lasts(alert: IslandAlert): Long {
        val wanted = SettingsStore.current.noteSeconds
        return if (alert is NotificationAlert && wanted != app.islet.data.IslandSettings.NOTE_SECONDS && wanted > 0) wanted * 1_000L else alert.durationMs
    }

    /** null = stays. */
    private fun restartTimer(ms: Long?) {
        alertJob?.cancel()
        if (ms == null) return
        alertJob = main.launch {
            delay(ms)
            next()
        }
    }

    private fun next() {
        val now = SystemClock.elapsedRealtime()
        queue.removeAll { now - it.since > STALE_MS }
        val current = _alert.value
        val follow = current?.alert?.followUp
        if (current != null && follow != null) {
            _alert.value = current.copy(alert = follow)
            restartTimer(follow.durationMs)
            return
        }
        val n = queue.removeFirstOrNull()
        if (n != null) show(n.alert) else _alert.value = null
    }
}
