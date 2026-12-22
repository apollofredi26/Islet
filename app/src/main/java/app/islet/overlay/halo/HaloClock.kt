package app.islet.overlay.halo

import kotlin.math.exp
import kotlin.math.min

/**
 * Turns the plain facts "finger is building it up", "this light is wanted", "it is listening" into the
 * continuous values the shaders need. Advanced once per frame.
 */
class HaloClock {
    var charge = 0f; private set
    var energy = 0f; private set
    var spectrum = 1f; private set
    var fold = 0f; private set
    var flow = 0f; private set
    /** Rotation of the colours; spins up at ignition and then keeps drifting. */
    var swirl = 0.6f; private set
    /** 0..1 how much it currently moves with a voice. */
    var listen = 0f; private set
    /** Seconds since the last wave started. */
    var age = 60f; private set
    /** 0 = the first wave still uncovers the light, 1 = the light stands and further waves run over it. */
    var open = 0f; private set
    /** 0..1 presence of the light, without flares – fades content that belongs to it. */
    var level = 0f; private set
    var dots = 1f; private set
    var sparks = 1f; private set
    var reach = 1f; private set
    var burst = 1f; private set
    val calm = LightStyle.Gemini.calm.copyOf()
    val loud = LightStyle.Gemini.loud.copyOf()

    private var current: LightStyle? = null
    private var lastKey: String? = null
    private var total = 0f
    private var pace = 1f

    private val lit: Boolean get() = current.let { it != null && total < it.hold }
    val visible: Boolean get() = lit || level > 0.004f || charge > 0.004f || (age < 1.6f && burst > 0.01f)

    fun step(dt: Float, style: LightStyle?, charging: Float, listening: Boolean) {
        if (style != null && style.key != lastKey) {
            if (style.quietAfter == null || style.quietAfter != lastKey) ignite() else total = 60f
        }
        lastKey = style?.key
        current = style
        age += dt
        total += dt
        if (style != null && style.repeat > 0f && age > style.repeat && lit) {
            age = 0f
            open = 1f
            spectrum = 1f
        }

        val wanted = style ?: if (charging > 0f) LightStyle.Gemini else null
        if (wanted != null) {
            // Colours of a new light: at once while it is dark, otherwise they flow over.
            val blend = if (level < 0.03f && charge < 0.03f) 1f else 1f - exp(-dt / 0.14f)
            for (i in calm.indices) {
                calm[i] += (wanted.calm[i] - calm[i]) * blend
                loud[i] += (wanted.loud[i] - loud[i]) * blend
            }
            dots += (wanted.dots - dots) * blend
            sparks += (wanted.sparks - sparks) * blend
            reach += (wanted.reach - reach) * blend
            burst = wanted.burst
        }

        val on = lit
        level = approach(level, if (on) style?.energy ?: 0f else 0f, dt, if (on) 0.11f else 0.17f)
        fold = if (on) approach(fold, 0f, dt, 0.08f) else approach(fold, 1f, dt, 0.16f)
        charge = if (style != null) approach(charge, 0f, dt, 0.10f) else approach(charge, charging, dt, if (charging > charge) 0.05f else 0.12f)

        // Brighter right after ignition, then a slow breath.
        val flare = 0.75f * burst * exp(-age * 2.6f) * min(age * 12f, 1f)
        energy = level * (1f + flare)

        // Loud colours at first, the calm ones once it has settled.
        spectrum = if (age < 0.28f) spectrum else (spectrum - dt / 0.66f).coerceAtLeast(0f)

        val speed = when {
            age < 0.6f -> 1.9f
            listening -> 1.25f
            else -> 0.8f
        }
        pace = approach(pace, speed, dt, 0.35f)
        flow += dt * pace
        swirl += dt * (0.35f * pace + 5.2f * exp(-age * 2.4f) * if (on) 1f else 0f)
        listen = approach(listen, if (listening) 1f else 0f, dt, 0.16f)
        if (!visible) spectrum = 1f
    }

    private fun ignite() {
        // A light that already shines stays where it is, the new wave runs over it.
        open = if (level > 0.25f) 1f else 0f
        age = 0f
        total = 0f
        fold = 0f
        spectrum = 1f
    }

    private fun approach(from: Float, to: Float, dt: Float, tau: Float) = to + (from - to) * exp(-dt / tau)
}
