package app.islet.overlay.halo

import android.graphics.RuntimeShader
import android.os.Build
import android.util.Log
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.drawscope.DrawScope
import kotlin.math.min

/** Drives [HaloClock] frame by frame and draws the light with [HaloShader]. */
@Stable
class Halo {
    private val clock = HaloClock()
    private val shaders: HaloShaders? =
        if (Build.VERSION.SDK_INT >= 33) {
            runCatching { HaloShaders() }.onFailure { Log.e("Islet", "Halo shader", it) }.getOrNull()
        } else null

    /** Read while drawing, so every step of the clock redraws. */
    private var frame by mutableLongStateOf(0L)

    /** 0 = dark … 1 = the light fully surrounds the island. */
    val strength: Float
        get() {
            frame
            return min(1f, clock.energy + clock.charge)
        }

    val hasShader: Boolean get() = shaders != null

    /** Seconds of flowing time – shared by everything that should drift along with the light. */
    val flow: Float
        get() {
            frame
            return clock.flow
        }

    fun color(index: Int): Color = Color(clock.calm[index * 3].coerceIn(0f, 1f), clock.calm[index * 3 + 1].coerceIn(0f, 1f), clock.calm[index * 3 + 2].coerceIn(0f, 1f))

    /** Runs as long as there is light, then returns. */
    suspend fun run(style: () -> LightStyle?, charging: () -> Boolean, listening: () -> Boolean, speed: () -> Float) {
        var last = withFrameNanos { it }
        var charge = clock.charge
        do {
            withFrameNanos { now ->
                val dt = ((now - last) / 1_000_000_000f).coerceIn(0f, 0.05f) * speed()
                last = now
                charge = if (charging()) min(1f, charge + dt / CHARGE_SECONDS) else 0f
                clock.step(dt, style(), charge, listening())
                frame = now
            }
        } while (charging() || clock.visible)
        frame = 0L
    }

    /** [center] in px, [halfW] / [halfH] / [radius] in dp – the island as it is drawn right now. */
    fun drawLight(scope: DrawScope, center: Offset, halfW: Float, halfH: Float, radius: Float) = with(scope) {
        frame
        if (!clock.visible) return@with
        val bottom = min(size.height, center.y + (halfH + 185f) * density)
        if (Build.VERSION.SDK_INT >= 33 && shaders != null) {
            shaders.light(clock, center, halfW, halfH, radius, density)
            drawRect(shaders.lightBrush, size = Size(size.width, bottom))
        } else {
            // Older Android: a plain soft glow.
            val s = strength
            for (i in 1..12) {
                val g = i * 2.4f * density
                drawRoundRect(
                    Color(0xFF5B6CFF).copy(alpha = 0.075f * s),
                    Offset(center.x - halfW * density - g, center.y - halfH * density - g),
                    Size(2f * (halfW * density + g), 2f * (halfH * density + g)),
                    CornerRadius(radius * density + g),
                )
            }
        }
    }

    /** Colour mist behind the content of a large panel; the upper [top] dp stay black for the camera. */
    fun drawFlow(scope: DrawScope, top: Float) = with(scope) {
        frame
        if (clock.level < 0.004f) return@with
        if (Build.VERSION.SDK_INT >= 33 && shaders != null) {
            shaders.flow(clock, size, density, top)
            drawRect(shaders.flowBrush)
        }
    }

    /** Spark and voice bars inside the island. */
    fun drawContent(scope: DrawScope) = with(scope) {
        frame
        if (Build.VERSION.SDK_INT >= 33 && shaders != null) {
            shaders.content(clock, size, density)
            drawRect(shaders.contentBrush)
        }
    }

    companion object {
        const val CHARGE_SECONDS = 0.43f
    }
}

@RequiresApi(33)
private class HaloShaders {
    private val light = RuntimeShader(HaloShader.GLOW)
    private val content = RuntimeShader(HaloShader.CONTENT)
    private val flow = RuntimeShader(HaloShader.FLOW)
    val lightBrush = ShaderBrush(light)
    val contentBrush = ShaderBrush(content)
    val flowBrush = ShaderBrush(flow)

    fun light(k: HaloClock, center: Offset, halfW: Float, halfH: Float, radius: Float, density: Float) {
        light.setFloatUniform("uCenter", center.x, center.y)
        light.setFloatUniform("uHalf", halfW, halfH)
        light.setFloatUniform("uRadius", radius)
        light.setFloatUniform("uDp", density)
        light.setFloatUniform("uFlow", k.flow)
        light.setFloatUniform("uAge", k.age)
        light.setFloatUniform("uEnergy", k.energy)
        light.setFloatUniform("uCharge", k.charge)
        light.setFloatUniform("uSpectrum", k.spectrum)
        light.setFloatUniform("uFold", k.fold)
        light.setFloatUniform("uSwirl", k.swirl)
        light.setFloatUniform("uOpen", k.open)
        light.setFloatUniform("uBurst", k.burst)
        light.setFloatUniform("uDots", k.dots)
        light.setFloatUniform("uSparks", k.sparks)
        light.setFloatUniform("uReach", k.reach)
        light.setFloatUniform("uCalm", k.calm)
        light.setFloatUniform("uLoud", k.loud)
    }

    fun flow(k: HaloClock, size: Size, density: Float, top: Float) {
        flow.setFloatUniform("uSize", size.width, size.height)
        flow.setFloatUniform("uDp", density)
        flow.setFloatUniform("uFlow", k.flow)
        flow.setFloatUniform("uLevel", min(1f, k.level * 1.6f))
        flow.setFloatUniform("uTop", top)
        flow.setFloatUniform("uCalm", k.calm)
    }

    fun content(k: HaloClock, size: Size, density: Float) {
        content.setFloatUniform("uSize", size.width, size.height)
        content.setFloatUniform("uDp", density)
        content.setFloatUniform("uFlow", k.flow)
        content.setFloatUniform("uAge", k.age)
        content.setFloatUniform("uListen", k.listen)
        content.setFloatUniform("uSpectrum", k.spectrum)
    }
}

val LocalHalo = staticCompositionLocalOf<Halo?> { null }
