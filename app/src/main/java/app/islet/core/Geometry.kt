package app.islet.core

import android.content.Context
import android.graphics.RectF
import android.hardware.display.DisplayManager
import android.util.DisplayMetrics
import android.view.Display
import android.view.Surface
import app.islet.data.IslandSettings
import app.islet.data.IslandStyle
import app.islet.data.UnlockLook
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Physical facts about the panel. Sizes are converted through the real pixel density (xdpi),
 * so the island has the same physical size in millimetres as on the phone it mimics.
 * On a Pixel 10 (1080 × 2424, ~422 ppi) this lands at ≈131 × 39 dp for the classic island.
 */
data class DeviceInfo(
    val screenWidthDp: Float,
    val screenHeightDp: Float,
    val density: Float,
    val pxPerMm: Float,
    val cutoutCenterXDp: Float?,
    val cutoutCenterYDp: Float?,
    val cutoutWidthDp: Float,
    val cutoutHeightDp: Float,
) {
    fun mmToDp(mm: Float): Float = mm * pxPerMm / density

    companion object {
        @Volatile
        private var cachedCutout: FloatArray? = null

        fun from(context: Context): DeviceInfo {
            val display = context.getSystemService(DisplayManager::class.java).getDisplay(Display.DEFAULT_DISPLAY)
            val dm = DisplayMetrics()
            @Suppress("DEPRECATION")
            display.getRealMetrics(dm)
            val d = dm.density
            val wPx = min(dm.widthPixels, dm.heightPixels)
            val hPx = max(dm.widthPixels, dm.heightPixels)
            val xdpi = if (dm.xdpi in 200f..800f) dm.xdpi else dm.densityDpi.toFloat()
            if (display.rotation == Surface.ROTATION_0) {
                val cutout = display.cutout
                // The cutout *path* is the real hole. boundingRectTop is padded and noticeably
                // larger, which made content dodge a camera that wasn't actually there.
                var rect: RectF? = null
                cutout?.cutoutPath?.let { path ->
                    val r = RectF()
                    @Suppress("DEPRECATION")
                    path.computeBounds(r, true)
                    if (!r.isEmpty && r.top < hPx / 4f) rect = r
                }
                if (rect == null) cutout?.boundingRectTop?.takeIf { !it.isEmpty }?.let { rect = RectF(it) }
                cachedCutout = rect?.let { floatArrayOf(it.centerX(), it.centerY(), it.width(), it.height()) }
            }
            val c = cachedCutout
            return DeviceInfo(
                screenWidthDp = wPx / d,
                screenHeightDp = hPx / d,
                density = d,
                pxPerMm = xdpi / 25.4f,
                cutoutCenterXDp = c?.get(0)?.div(d),
                cutoutCenterYDp = c?.get(1)?.div(d),
                cutoutWidthDp = (c?.get(2) ?: 0f) / d,
                cutoutHeightDp = (c?.get(3) ?: 0f) / d,
            )
        }
    }
}

/** Resolved island geometry in dp. */
data class IslandMetrics(
    val screenWidth: Float,
    val baseWidth: Float,
    val baseHeight: Float,
    val top: Float,
    val offsetX: Float,
    val style: IslandStyle,
    /** Bottom edge of the real camera hole, measured from the island's top edge (dp). */
    val cameraBottom: Float? = null,
    /** Manual adjustment from the settings (+ moves content further down). */
    val contentNudge: Float = 0f,
    /** The real camera hole, if the display reports one. */
    val camera: CameraHole? = null,
    /** Alerts open into a stage with a 3D object instead of staying pill-shaped. */
    val bigAlerts: Boolean = true,
    val unlockLook: UnlockLook = UnlockLook.Hologram,
) {
    /**
     * How far a tall layout whose first content starts [contentTop] dp below the island edge
     * has to move down so it clears the camera hole by [CAMERA_GAP].
     */
    fun clearance(contentTop: Float): Float {
        val auto = cameraBottom?.let { it + CAMERA_GAP - contentTop } ?: 0f
        return max(0f, max(0f, auto) + contentNudge)
    }

    val edgeMargin: Float get() = max(10f, screenWidth * 0.028f)
    val expandedWidth: Float get() = min(screenWidth - 2f * edgeMargin, 440f)
    val bubble: Float get() = baseHeight
    val gap: Float get() = baseHeight * 0.16f
    val maxBubbles: Int get() = if (style == IslandStyle.Slim) 2 else 1

    companion object {
        /** Island footprint of the 14 Pro – 17 Pro generation. */
        const val CLASSIC_WIDTH_MM = 20.8f
        /** Reported footprint of the narrower 18 Pro / Pro Max island. */
        const val SLIM_WIDTH_MM = 13.5f
        const val HEIGHT_MM = 6.2f
        const val TOP_MM = 1.8f
        const val CAMERA_GAP = 3f

        /** Further from the middle than this share of the screen, the camera counts as being in a corner. */
        const val CORNER = 0.12f

        fun presetWidth(info: DeviceInfo, style: IslandStyle): Float =
            info.mmToDp(if (style == IslandStyle.Classic) CLASSIC_WIDTH_MM else SLIM_WIDTH_MM)

        fun presetHeight(info: DeviceInfo): Float = info.mmToDp(HEIGHT_MM)

        fun compute(info: DeviceInfo, s: IslandSettings): IslandMetrics {
            // On the camera, if it is in the middle. In a corner there is no room: most of the open island would be
            // outside of the screen. So it keeps its own place in the middle there.
            val beside = info.cutoutCenterXDp?.minus(info.screenWidthDp / 2f)
            val align = s.autoAlign && (beside == null || abs(beside) < info.screenWidthDp * CORNER)
            val cy = if (align) info.cutoutCenterYDp else null
            var h = (presetHeight(info) + s.heightDelta).coerceAtLeast(16f)
            if (cy != null) h = max(h, info.cutoutHeightDp + 4f)
            val w = max(presetWidth(info, s.style) + s.widthDelta, h)

            // Same distance from the top edge as the original, but always swallow the camera hole.
            var top = info.mmToDp(TOP_MM)
            if (cy != null) {
                val cutTop = cy - info.cutoutHeightDp / 2f
                val cutBottom = cy + info.cutoutHeightDp / 2f
                top = min(top, cutTop - 2f)
                top = max(top, cutBottom + 2f - h)
            }
            top = (top + s.offsetY).coerceAtLeast(0f)

            val baseX = if (align) beside ?: 0f else 0f

            val camBottom = info.cutoutCenterYDp?.let { it + info.cutoutHeightDp / 2f - top }
            val offsetX = baseX + s.offsetX
            // A hole next to the island is none of its business.
            val under = info.cutoutCenterXDp != null && abs(info.cutoutCenterXDp - info.screenWidthDp / 2f - offsetX) < w / 2f
            val camera = if (under && info.cutoutCenterXDp != null && info.cutoutCenterYDp != null) {
                CameraHole(
                    x = info.cutoutCenterXDp - info.screenWidthDp / 2f - offsetX,
                    y = info.cutoutCenterYDp - top,
                    halfWidth = info.cutoutWidthDp / 2f,
                    halfHeight = info.cutoutHeightDp / 2f,
                )
            } else null
            return IslandMetrics(info.screenWidthDp, w, h, top, offsetX, s.style, camBottom, s.contentNudge, camera, s.bigAlerts, s.unlockLook)
        }
    }
}
