package app.islet.core

import androidx.compose.ui.graphics.ImageBitmap
import app.islet.R
import app.islet.data.IslandSettings
import app.islet.data.UnlockLook
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

sealed interface IslandScene {
    data object Hidden : IslandScene
    data object Idle : IslandScene
    data class Compact(val primary: LiveActivity, val secondary: List<LiveActivity>) : IslandScene
    data class Expanded(val primary: LiveActivity) : IslandScene
    data class Alert(val entry: AlertEntry) : IslandScene
    data class Gemini(val listening: Boolean) : IslandScene

    /** The question whether an app should stay out of the island from now on. */
    data class TurnOff(val app: AppChoice) : IslandScene
}

/** An app that is about to be turned off. */
data class AppChoice(val packageName: String, val label: String, val icon: ImageBitmap?)

/** Content with the same key morphs in place, a new key cross-blurs to new content. */
fun IslandScene.contentKey(): String = when (this) {
    IslandScene.Hidden -> "hidden"
    IslandScene.Idle -> "idle"
    is IslandScene.Compact -> "c:" + primary.key
    is IslandScene.Expanded -> "e:" + primary.key + ((primary as? CallActivity)?.let { if (it.incoming) ":in" else ":on" } ?: "")
    is IslandScene.Alert -> "a:" + entry.id
    is IslandScene.Gemini -> "gemini"
    is IslandScene.TurnOff -> "off:" + app.packageName
}

data class UiFlags(
    val expandedKey: String? = null,
    val snoozed: Set<String> = emptySet(),
    val minimized: Set<String> = emptySet(),
    val landscape: Boolean = false,
    val fullscreen: Boolean = false,
    val locked: Boolean = false,
    val gemini: GeminiState? = null,
    /** The app on screen, as far as its name was seen. */
    val front: String? = null,
    val turnOff: AppChoice? = null,
)

fun LiveActivity.enabledIn(s: IslandSettings): Boolean {
    if (key.startsWith("demo:")) return true
    if (s.isOff(packageName) || !wantedIn(s)) return false
    return when (this) {
        is MediaActivity -> s.media
        is TimerActivity, is AlarmActivity -> s.timers
        is CallActivity -> s.calls
        is NavigationActivity -> s.navigation
        is LiveUpdateActivity -> s.liveUpdates
        is FlashlightActivity -> s.flashlight
        is ScreenRecordingActivity -> s.screenRecording
        is TransferActivity -> s.transfers
        is HotspotActivity -> s.hotspot
        is ChargingActivity -> s.chargingIsland
    }
}

object SceneBuilder {
    fun build(
        activities: Collection<LiveActivity>,
        alert: AlertEntry?,
        flags: UiFlags,
        s: IslandSettings,
        maxBubbles: Int,
        since: (String) -> Long,
    ): IslandScene {
        val visible = s.enabled &&
            !(flags.landscape && s.hideInLandscape) &&
            !(flags.fullscreen && s.hideInFullscreen)
        if (!visible) return IslandScene.Hidden
        val lockHidden = flags.locked && !s.showOnLockscreen
        // A question can wait, a call can't.
        if (flags.turnOff != null && !flags.locked && activities.none { (it.kind == ActivityKind.IncomingCall || it.kind == ActivityKind.Alarm) && it.enabledIn(s) })
            return IslandScene.TurnOff(flags.turnOff)
        // The unlock animation belongs to the lock screen, so it shows even when the island
        // is otherwise hidden there.
        val shown = alert?.takeUnless { flags.locked && it.alert is NotificationAlert && !s.on(Detail.NoteLocked) }
        if (shown != null && (!lockHidden || shown.alert is UnlockAlert)) return IslandScene.Alert(shown.copy(alert = shown.alert.trimmed(s)))
        if (lockHidden) return IslandScene.Hidden

        val list = activities
            .filter { it.enabledIn(s) && it.key !in flags.snoozed }
            // Who has the player on screen doesn't need it twice.
            .filterNot { s.mediaAway && it is MediaActivity && !flags.locked && it.packageName != null && it.packageName == flags.front }
            .sortedWith(compareByDescending<LiveActivity> { it.kind.rank }.thenBy { since(it.key) })
            .distinctBy { if (it is ScreenRecordingActivity) "screenrec" else it.key }
            .map { it.trimmed(s) }
        val gemini = flags.gemini?.let { IslandScene.Gemini(it.listening) }
        if (list.isEmpty()) return gemini ?: if (s.showIdle && (s.restLocked || !flags.locked)) IslandScene.Idle else IslandScene.Hidden

        flags.expandedKey?.let { k -> list.firstOrNull { it.key == k }?.let { return IslandScene.Expanded(it) } }
        val top = list.first()
        if ((top.kind == ActivityKind.IncomingCall && s.on(Detail.CallOpens) || top.kind == ActivityKind.Alarm) && top.key !in flags.minimized) {
            return IslandScene.Expanded(top)
        }
        if (gemini != null) return gemini
        return IslandScene.Compact(top, list.drop(1).take(maxBubbles))
    }
}

/** [drop] = how far below its usual place the shape begins. Only the empty island ever does. */
data class ShapeSpec(val w: Float, val h: Float, val r: Float, val drop: Float = 0f)

/** Target shapes (dp) for every presentation. Proportions follow the original island. */
object IslandLayout {
    fun main(scene: IslandScene, m: IslandMetrics): ShapeSpec = when (scene) {
        // Nothing to show: it goes back into the camera it came from.
        IslandScene.Hidden -> m.dot
        IslandScene.Idle -> m.rest
        // However narrow someone makes it: what stands on the sides never reaches the camera.
        is IslandScene.Compact -> compactSide(scene.primary, m).let { side -> pill(max(m.baseWidth + 2f * side, 2f * (m.cameraReach + side)), m) }
        is IslandScene.Expanded -> expanded(scene.primary, m.of(scene))
        is IslandScene.Alert -> alert(scene.entry.alert, m.of(scene))
        is IslandScene.Gemini -> pill(m.baseWidth + 2f * m.baseHeight * 1.0f, m)
        is IslandScene.TurnOff -> box(TURN_OFF_HEIGHT + m.clearance(TURN_OFF_TOP), m)
    }

    fun compactSide(a: LiveActivity, m: IslandMetrics): Float {
        val h = m.baseHeight
        return when (a) {
            is MediaActivity, is FlashlightActivity, is AlarmActivity, is HotspotActivity -> h * 0.98f
            is TransferActivity -> h * 1.45f
            is ChargingActivity -> h * 1.36f
            // From one hour on there are two digits more.
            is TimerActivity -> h * if (a.display().length > 5) 2f else 1.55f
            is CallActivity -> h * if (a.startedAt != null && System.currentTimeMillis() - a.startedAt >= 3_600_000) 2f else 1.55f
            is ScreenRecordingActivity -> h * 1.55f
            is NavigationActivity -> if (a.mode == TravelMode.Transit) h * 1.6f else h * 1.75f
            is LiveUpdateActivity -> if (a.shortText != null || a.chronoBase != null || a.progress != null) h * 1.6f else h * 0.98f
        }
    }

    private fun pill(w: Float, m: IslandMetrics) = ShapeSpec(min(w, m.expandedWidth), m.baseHeight, m.baseHeight / 2f)

    private fun box(h: Float, m: IslandMetrics, r: Float = min(h / 2f, 44f)) = ShapeSpec(m.expandedWidth, h, r)

    /**
     * Where the first visible content of a tall layout begins, measured from the island's top
     * edge. Used to push exactly that layout below the camera hole – no more, no less.
     */
    fun contentTop(a: LiveActivity, m: IslandMetrics): Float = when (a) {
        is MediaActivity -> 20f
        is TimerActivity, is AlarmActivity, is ScreenRecordingActivity -> 19f
        // Leaves the room around the camera free by itself, unless it is only a row.
        is CallActivity -> if (m.bigAlerts) 60f else 19f
        // The street fills the panel, its upper part stays black for the camera.
        is NavigationActivity -> 60f
        is LiveUpdateActivity, is TransferActivity -> 20f
        is HotspotActivity -> 19f
        is ChargingActivity -> 16f
        is FlashlightActivity -> 20f
    }

    fun contentTop(a: IslandAlert, m: IslandMetrics): Float = when (a) {
        is UnlockAlert -> unlockTop(m)
        is NotificationAlert -> 16f
        else -> if (isPower(a, m)) POWER_TOP else if (m.bigAlerts) STAGE_TOP else Float.MAX_VALUE
    }

    /** Top inset for the content of [scene] (0 for compact and pill-shaped presentations). */
    fun clearance(scene: IslandScene, m: IslandMetrics): Float = when (scene) {
        is IslandScene.Expanded -> m.clearance(contentTop(scene.primary, m.of(scene)))
        is IslandScene.TurnOff -> m.clearance(TURN_OFF_TOP)
        is IslandScene.Alert -> when (val a = scene.entry.alert) {
            is UnlockAlert, is NotificationAlert -> m.clearance(contentTop(a, m))
            else -> if (m.bigAlerts) m.clearance(contentTop(a, m)) else 0f
        }
        else -> 0f
    }

    /** Every tall layout grows by exactly its own clearance so its content clears the camera. */
    private fun expanded(a: LiveActivity, m: IslandMetrics): ShapeSpec {
        val s = m.clearance(contentTop(a, m))
        return when (a) {
            is MediaActivity -> box(178f + s, m)
            is CallActivity -> if (!m.bigAlerts) box(84f + s, m) else box(if (a.incoming) CALL_HEIGHT else CALL_RUNNING_HEIGHT, m, 52f)
            is TimerActivity, is AlarmActivity, is ScreenRecordingActivity, is HotspotActivity -> box(84f + s, m)
            is TransferActivity -> box(104f + s, m)
            is ChargingActivity -> box(168f + s, m)
            is FlashlightActivity -> flashlight(m)
            is NavigationActivity -> box(when (a.mode) { TravelMode.Walk -> 146f; TravelMode.Transit -> 244f; else -> 184f }, m)
            is LiveUpdateActivity -> box((if (a.progress != null || a.indeterminate) 122f else 96f) + s, m)
        }
    }

    /** Call panels (dp): their heights and the middle of the caller's picture. */
    const val CALL_HEIGHT = 224f
    const val CALL_RUNNING_HEIGHT = 190f
    const val CALL_FACE_Y = 96f

    private const val TURN_OFF_HEIGHT = 88f
    private const val TURN_OFF_TOP = 21f
    private const val STAGE_HEIGHT = 92f
    private const val STAGE_TOP = 25f
    private const val POWER_SIZE = 166f
    private const val POWER_TOP = 18f

    /** Wide panel: 3D object on the left, text next to it, a value on the right. */
    private fun stage(m: IslandMetrics): ShapeSpec = ShapeSpec(min(m.expandedWidth, 354f), STAGE_HEIGHT + m.clearance(STAGE_TOP), 44f)

    /** Wireless charging opens into a square with a big ring. */
    fun isPower(a: IslandAlert, m: IslandMetrics) = m.bigAlerts && a is ChargingAlert && a.wireless && !a.low

    private fun power(m: IslandMetrics) = ShapeSpec(POWER_SIZE, POWER_SIZE + m.clearance(POWER_TOP), 56f)

    /** Room for the button below the torch. */
    private const val FLASHLIGHT_FOOT = 52f

    /** Tall rounded panel with the light beam. */
    fun flashlight(m: IslandMetrics): ShapeSpec {
        val w = min(m.screenWidth * 0.62f, 270f)
        return ShapeSpec(w, w * 1.36f + FLASHLIGHT_FOOT + m.clearance(20f), w * 0.22f)
    }

    /** Ring diameter as a share of the unlock square (measured from the reference: 48 / 98). */
    const val UNLOCK_RING_FRACTION = 0.5f

    /** Corner radius of the unlock square as a share of its width (reference: 25 / 98). */
    private const val UNLOCK_CORNER = 0.255f

    /** Width the pill pinches to before it drops into the square (reference: 86 / 118). */
    const val UNLOCK_PINCH = 0.73f

    private fun unlockSize(m: IslandMetrics) =
        maxOf(m.baseHeight * 2.6f, m.baseWidth * 0.8f) * if (m.unlockLook == UnlockLook.Hologram) 1.26f else 1f

    /** Upper end of the content inside the square: the viewfinder or the rings. */
    private fun unlockTop(m: IslandMetrics) =
        unlockSize(m) * if (m.unlockLook == UnlockLook.Hologram) 0.10f else (1f - UNLOCK_RING_FRACTION) / 2f

    /** The full square (also the content size during every unlock stage). */
    fun unlockSquare(m: IslandMetrics): ShapeSpec {
        val s = unlockSize(m)
        return ShapeSpec(s, s + m.clearance(unlockTop(m)), s * UNLOCK_CORNER)
    }

    /** Size the content of [scene] is laid out at. Unlock keeps the square through all stages. */
    fun contentSize(scene: IslandScene, m: IslandMetrics): ShapeSpec =
        if (scene is IslandScene.Alert && scene.entry.alert is UnlockAlert) unlockSquare(m) else main(scene, m)

    /** What a slim alert says on the right, if it says anything. */
    fun slimLabel(a: IslandAlert): String? = when (a) {
        is ChargingAlert -> Texts.get(R.string.percent, a.level)
        is RingerAlert -> Texts.get(if (a.mode == 0) R.string.silent else if (a.mode == 1) R.string.vibration else R.string.ringing)
        is FocusAlert -> Texts.get(if (a.on) R.string.on else R.string.off)
        is AirplaneAlert -> Texts.get(if (a.on) R.string.on else R.string.off)
        is BluetoothAlert -> a.battery?.let { Texts.get(R.string.percent, it) }
        is PaymentAlert -> a.amount
        else -> null
    }

    /** No wider than the music, unless a word needs more room. Then the time next to it stays free. */
    private fun slim(a: IslandAlert, m: IslandMetrics): ShapeSpec {
        val word = slimLabel(a)?.let { t -> 12f + t.sumOf { c -> if (c.code > 0x2E80) 15.5 else if (c.isDigit() || c == '€' || c == '%') 11.4 else if (c.isWhitespace() || c in ".,:'") 5.0 else 9.2 }.toFloat() } ?: 0f
        val side = max(m.baseHeight * 0.98f, word - m.baseWidth * 0.14f)
        return pill(max(m.baseWidth + 2f * side, 2f * (m.cameraReach + side)), m)
    }

    private fun alert(a: IslandAlert, m: IslandMetrics): ShapeSpec = when (a) {
        is ChargingAlert, is FocusAlert, is BluetoothAlert, is AirplaneAlert, is NetworkAlert, is PaymentAlert, is TransferDoneAlert ->
            if (isPower(a, m)) power(m) else if (m.bigAlerts) stage(m) else slim(a, m)
        is RingerAlert -> if (m.bigAlerts) stage(m) else slim(a, m)
        is UnlockAlert -> {
            val square = unlockSquare(m)
            // Closing: the height drops back first (full width kept), the width follows after.
            if (a.stage == UnlockStage.Closing) ShapeSpec(square.w, m.baseHeight, m.baseHeight / 2f) else square
        }
        is NotificationAlert -> box((if (a.actions.isEmpty() || !m.bigAlerts) 88f else 128f) + m.clearance(16f), m, 44f)
    }

    /** Tallest shape any presentation can take – sizes the (fixed) visual overlay window. */
    fun maxHeight(m: IslandMetrics): Float = maxOf(
        178f + m.clearance(20f),
        flashlight(m).h,
        unlockSquare(m).h,
        power(m).h,
        250f,
        m.baseHeight,
    )

    /**
     * Top edge (dp) of the touch area. The strip above the empty island stays with the status bar,
     * so pulling the shade down from the screen edge keeps working there.
     */
    fun windowTop(scene: IslandScene, m: IslandMetrics): Float =
        if (scene is IslandScene.Idle) (m.top + m.rest.let { it.drop - touchSlack(it.h) }).coerceAtLeast(0f) else 0f

    /** An island as small as the camera would be hard to hit, so it takes a bit more around it. */
    private const val TOUCH_LEAST = 44f

    private fun touchSlack(height: Float) = max(3f, (TOUCH_LEAST - 6f - height) / 2f)

    /** Size (dp) of the touch area for [scene], including a little slack for spring overshoot. */
    fun windowSize(scene: IslandScene, m: IslandMetrics): Pair<Float, Float> {
        val s = main(scene, m)
        // The empty island is there all the time, so it only claims its own footprint.
        if (scene is IslandScene.Idle) return max(s.w + 6f, TOUCH_LEAST) to s.h + 2f * touchSlack(s.h)
        var half = s.w / 2f
        if (scene is IslandScene.Compact && scene.secondary.isNotEmpty()) half += m.gap + m.bubble
        val w = min((half * 1.06f + 16f) * 2f, m.screenWidth + 2f * abs(m.offsetX))
        val h = m.top + s.h * 1.08f + 18f
        return w to h
    }
}
