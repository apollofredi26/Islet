package app.islet.overlay

import android.graphics.RuntimeShader
import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import android.util.Log
import androidx.annotation.RequiresApi
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.dp

/** The scene of [source], or null where nobody wants to see it. */
@Composable
fun rememberScene(source: String): ShaderScene? = if (LocalPlain.current) null else remember(source) { ShaderScene.create(source) }

/** A full-panel scene drawn by one shader. Null where runtime shaders don't exist – panels then stay black. */
class ShaderScene private constructor(private val program: Any) {
    /** [set] fills the uniforms; `uSize` and `uDp` are taken care of. */
    fun draw(scope: DrawScope, set: Uniforms.() -> Unit) {
        if (Build.VERSION.SDK_INT < 33) return
        val p = program as Program
        with(scope) {
            p.set("uSize", size.width, size.height)
            p.set("uDp", density)
            p.set()
            // A little larger than the panel: it swings past its size while it opens.
            val more = 26.dp.toPx()
            drawRect(p.brush, Offset(-more, 0f), Size(size.width + 2f * more, size.height + more))
        }
    }

    interface Uniforms {
        fun set(name: String, vararg values: Float)
    }

    @RequiresApi(33)
    private class Program(source: String) : Uniforms {
        val shader = RuntimeShader(source)
        val brush = ShaderBrush(shader)
        override fun set(name: String, vararg values: Float) = shader.setFloatUniform(name, values)
    }

    companion object {
        fun create(source: String): ShaderScene? {
            if (Build.VERSION.SDK_INT < 33) return null
            return runCatching { ShaderScene(Program(source)) }.onFailure { Log.e("Islet", "Scene shader", it) }.getOrNull()
        }
    }
}
