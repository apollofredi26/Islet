package app.islet.overlay

import app.islet.core.ChargingActivity
import app.islet.core.TravelMode
import app.islet.core.AirplaneAlert
import app.islet.core.AlarmActivity
import app.islet.core.BluetoothAlert
import app.islet.core.CallActivity
import app.islet.core.ChargingAlert
import app.islet.core.FlashlightActivity
import app.islet.core.FocusAlert
import app.islet.core.HotspotActivity
import app.islet.core.IslandAlert
import app.islet.core.IslandColors
import app.islet.core.IslandScene
import app.islet.core.LiveActivity
import app.islet.core.LiveUpdateActivity
import app.islet.core.MediaActivity
import app.islet.core.NavigationActivity
import app.islet.core.NetworkAlert
import app.islet.core.NotificationAlert
import app.islet.core.PaymentAlert
import app.islet.core.RingerAlert
import app.islet.core.ScreenRecordingActivity
import app.islet.core.TimerActivity
import app.islet.core.TransferActivity
import app.islet.core.TransferDoneAlert
import app.islet.core.UnlockAlert
import app.islet.core.UnlockStage
import app.islet.overlay.halo.LightStyle

/**
 * Which light belongs to which scene.
 *  • Large panels and alerts glow as long as they are open.
 *  • The small form only sends one short wave when something new starts – it may stay for hours.
 *  • Ringing things keep sending waves.
 * Gemini stays the brightest of them all.
 */
fun lightFor(scene: IslandScene, lights: Boolean, festive: Boolean = false): LightStyle? = when (scene) {
    is IslandScene.Gemini -> LightStyle.Gemini
    IslandScene.Hidden, IslandScene.Idle, is IslandScene.TurnOff -> null
    is IslandScene.Compact -> if (lights) small(scene.primary) else null
    is IslandScene.Expanded -> if (lights) large(scene.primary) else null
    is IslandScene.Alert -> if (lights) alert(scene.entry.alert, scene.entry.id, festive) else null
}

private val Calm = setOf(TravelMode.Walk, TravelMode.Unknown, TravelMode.Bike)

private fun identity(a: LiveActivity): String = when (a) {
    // Every song brings its own wave.
    is MediaActivity -> a.key + a.title + a.artist
    is TimerActivity -> a.key + a.running
    else -> a.key
}

private fun calm(a: LiveActivity): FloatArray =
    if (a is MediaActivity && a.palette.isNotEmpty()) LightStyle.palette(a.palette) else LightStyle.palette(a.accent)

private fun small(a: LiveActivity): LightStyle {
    val id = identity(a)
    // Someone on foot looks at it often: no show.
    if (a is NavigationActivity && a.mode in Calm) return LightStyle(
        key = "s:$id", quietAfter = "l:$id", calm = calm(a), loud = calm(a), energy = 0.20f, burst = 0.10f, dots = 0f, sparks = 0f, reach = 0.40f, hold = 0.8f,
    )
    return LightStyle(
        key = "s:$id", quietAfter = "l:$id",
        calm = calm(a), loud = LightStyle.palette(a.accent, bright = 0.08f),
        energy = 0.55f, burst = 0.60f, dots = 0.9f, sparks = 0.25f, reach = 0.62f, hold = 1.0f,
    )
}

private fun large(a: LiveActivity): LightStyle {
    val colors = calm(a)
    val loud = LightStyle.palette(a.accent, bright = 0.08f)
    val key = "l:${identity(a)}"
    return when (a) {
        is CallActivity ->
            if (a.incoming) LightStyle(key, colors, loud, energy = 0.80f, burst = 0.95f, dots = 1f, sparks = 0f, reach = 0.80f, repeat = 1.55f, edge = 0.9f)
            else LightStyle(key, colors, loud, energy = 0.42f, burst = 0.45f, dots = 0.4f, sparks = 0f, reach = 0.55f)
        is AlarmActivity -> LightStyle(key, colors, loud, energy = 0.80f, burst = 0.95f, dots = 1f, sparks = 0.4f, reach = 0.80f, repeat = 1.1f, edge = 0.9f)
        is MediaActivity -> LightStyle(key, colors, loud, energy = if (a.playing) 0.62f else 0.30f, burst = 0.55f, dots = if (a.playing) 0.8f else 0.2f, sparks = 0.35f, reach = 0.72f)
        is FlashlightActivity -> LightStyle(key, LightStyle.palette(0x9C8CFF), LightStyle.palette(0xC9BFFF), energy = 0.50f, burst = 0.70f, dots = 0.35f, sparks = 0.2f, reach = 0.70f)
        is NavigationActivity ->
            if (a.mode in Calm) LightStyle(key, colors, colors, energy = 0.20f, burst = 0.10f, dots = 0.2f, sparks = 0f, reach = 0.42f)
            else LightStyle(key, colors, loud, energy = 0.46f, burst = 0.45f, dots = 0.55f, sparks = 0.15f, reach = 0.58f)
        is TimerActivity, is LiveUpdateActivity, is TransferActivity, is HotspotActivity, is ScreenRecordingActivity, is ChargingActivity ->
            LightStyle(key, colors, loud, energy = 0.46f, burst = 0.45f, dots = 0.55f, sparks = 0.15f, reach = 0.58f)
    }
}

/** Red, gold and green, and a little snow. */
private val Christmas = LightStyle.palette(listOf(0xFFFF3B30.toInt(), 0xFFFFB52E.toInt(), 0xFF22C55E.toInt(), 0xFFFFE2A8.toInt()))

private fun alert(a: IslandAlert, id: Long, festive: Boolean): LightStyle? {
    fun style(color: Int, energy: Float = 0.80f, burst: Float = 0.95f, dots: Float = 1f, sparks: Float = 0.6f, reach: Float = 0.80f, repeat: Float = 0f, loud: FloatArray? = null, edge: Float = 0f) =
        LightStyle("a:$id", LightStyle.palette(color), loud ?: LightStyle.palette(color, bright = 0.08f), energy, burst, dots, sparks, reach, repeat = repeat, edge = edge)
    if (festive && (a is AirplaneAlert || a is TransferDoneAlert || (a is RingerAlert && a.mode == 2)))
        return LightStyle("a:$id", Christmas, Christmas, energy = 0.80f, burst = 1f, dots = 1f, sparks = 1f, reach = 0.85f, edge = if (a is AirplaneAlert) 1f else 0f)
    return when (a) {
        is ChargingAlert -> when {
            a.low -> style(IslandColors.Red, energy = 0.70f, sparks = 0f, repeat = 1.35f)
            a.wireless -> style(IslandColors.Green, energy = 0.95f, burst = 1.1f, sparks = 1f, reach = 0.95f, edge = 1f)
            else -> style(IslandColors.Green, sparks = 0.8f, edge = 0.8f)
        }
        is RingerAlert -> style(if (a.mode == 2) 0xFFB43C else if (a.mode == 1) IslandColors.Orange else IslandColors.Red, sparks = 0f)
        is FocusAlert -> if (a.on) style(IslandColors.Indigo, sparks = 1f) else style(IslandColors.Gray, energy = 0.35f, burst = 0.4f, sparks = 0f)
        is BluetoothAlert -> style(IslandColors.Sky)
        is AirplaneAlert -> style(if (a.on) IslandColors.Orange else IslandColors.Sky, dots = 0.7f)
        is NetworkAlert -> if (a.online) style(IslandColors.Sky) else style(IslandColors.Red, energy = 0.55f, sparks = 0f)
        is PaymentAlert -> style(0x4C7DFF, sparks = 1f, loud = LightStyle.Gemini.loud, edge = 1f)
        is TransferDoneAlert -> style(IslandColors.Sky, sparks = 1f)
        is NotificationAlert ->
            if (a.quiet) style(a.accent, energy = 0.40f, burst = 0.20f, dots = 0.4f, sparks = 0f, reach = 0.50f)
            else style(a.accent, energy = 0.62f, burst = 0.80f, dots = 0.9f, sparks = 0.35f, reach = 0.70f)
        // A faint shimmer while it looks, a green wave through the whole screen once it knows.
        is UnlockAlert -> if (a.stage == UnlockStage.Scanning) LightStyle(
            "scan:$id", LightStyle.palette(0x4CF08A), LightStyle.palette(0x4CF08A), energy = 0.26f, burst = 0f, dots = 0.9f, sparks = 0f, reach = 0.50f,
        ) else LightStyle(
            "a:$id", LightStyle.palette(0x4CF08A), LightStyle.palette(0x8CFFB4), energy = 0.60f, burst = 1f, dots = 1f, sparks = 0.5f, reach = 0.85f, hold = 1.7f, edge = 1f,
        )
    }
}
