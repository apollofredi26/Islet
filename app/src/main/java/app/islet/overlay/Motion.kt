package app.islet.overlay

import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.staticCompositionLocalOf
import app.islet.core.AppChoice
import app.islet.core.Choices
import app.islet.core.IslandScene
import app.islet.core.LiveActivity
import kotlin.math.PI
import kotlin.math.roundToInt

internal fun mix(a: Float, b: Float, t: Float): Float = a + (b - a) * t

/**
 * Spring model of the island. "response" is the period of the undamped spring in seconds
 * (the same mental model as SwiftUI's spring(response:dampingFraction:)), converted to
 * Compose stiffness: k = (2π / response)².
 */
data class IslandMotion(val speed: Float = 1f, val bounce: Float = 0.5f) {
    val expandDamping: Float get() = mix(0.92f, 0.6f, bounce)
    val collapseDamping: Float get() = mix(1f, 0.64f, bounce)

    fun stiffness(response: Float): Float {
        val r = (response / speed).coerceAtLeast(0.05f)
        val w = 2.0 * PI / r
        return (w * w).toFloat()
    }

    fun <T> expand(scale: Float = 1f): SpringSpec<T> =
        spring(dampingRatio = expandDamping, stiffness = stiffness(0.5f * scale))

    fun <T> collapse(scale: Float = 1f): SpringSpec<T> =
        spring(dampingRatio = collapseDamping, stiffness = stiffness(0.42f * scale))

    fun ms(base: Int): Int = (base / speed).roundToInt()

    /** A fixed stiffness, scaled by the animation speed setting. */
    fun k(stiffness: Float): Float = stiffness * speed * speed
}

interface IslandCallbacks {
    /** A finger rests on the island or one of its bubbles (not fired for swipes). */
    fun onPress() {}
    /** A finger keeps resting on the empty island: the light builds up … */
    fun onHoldStart() {}
    /** … moved or lifted too early … */
    fun onHoldCancelled() {}
    /** … or held long enough. */
    fun onHold() {}
    /** The padlock of the unlock animation springs open. */
    fun onUnlocked() {}
    fun onTap(scene: IslandScene) {}
    fun onLongPress(scene: IslandScene) {}
    fun onBubbleTap(activity: LiveActivity) {}
    fun onBubbleLongPress(activity: LiveActivity) {}
    fun onSwipeSideways(scene: IslandScene) {}
    fun onSwipeUp(scene: IslandScene) {}
    fun onSwipeDown(scene: IslandScene) {}
    /** An answer inside a message was tapped. */
    fun onAlertHandled() {}
    /** A button opened something of the system – the island makes room for it. */
    fun onOpenedElsewhere() {}
    /** The answer to whether an app should stay out of the island, null = no. */
    fun onTurnOff(app: AppChoice?) {}
    /** Any button inside the island was used – keeps an expanded island open. */
    fun onInteraction() {}

    companion object {
        val None: IslandCallbacks = object : IslandCallbacks {}
    }
}

/** No 3D for what is inside: plain symbols, still pictures, black instead of a painted road. */
val LocalPlain = staticCompositionLocalOf { false }

/** What someone has turned off, for the parts that ask themselves. */
val LocalChoices = compositionLocalOf<Choices> { object : Choices { override val off = emptySet<String>() } }

val LocalIslandCallbacks = staticCompositionLocalOf { IslandCallbacks.None }
val LocalIslandMotion = compositionLocalOf { IslandMotion() }
