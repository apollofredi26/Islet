package app.islet.core

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sign
import kotlin.math.sin

/**
 * The real camera hole in island coordinates (dp): [x] is measured from the island's centre line,
 * [y] from its top edge.
 */
data class CameraHole(val x: Float, val y: Float, val halfWidth: Float, val halfHeight: Float)

/** Rounded shape with an elliptical radius per corner. Same coordinates as [CameraHole]. */
data class StretchedShape(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
    val topLeft: Radius,
    val topRight: Radius,
    val bottomRight: Radius,
    val bottomLeft: Radius,
) {
    data class Radius(val x: Float, val y: Float) {
        operator fun times(f: Float) = Radius(x * f, y * f)
    }
}

/**
 * Pulling the empty island like a piece of rubber: the edge under the finger follows, the far edge
 * gives a little, the shape gets thinner across the pull, and the pulled end grows longer and rounder
 * than the resting one.
 *
 * No edge that moves inwards may ever pass the camera hole, however hard the island is pulled and
 * however far it swings back.
 */
object IslandStretch {
    /** Furthest the shape follows a finger (dp). */
    private const val LIMIT_SIDE = 48f
    private const val LIMIT_DOWN = 34f
    private const val LIMIT_UP = 9f

    /** Black that always remains around the hole (dp). */
    const val CAMERA_MARGIN = 2f

    /** Finger travel (dp) → stretch (dp). Follows closely at first, then resists more and more. */
    fun rubberX(travel: Float): Float = rubber(travel, LIMIT_SIDE)

    fun rubberY(travel: Float, m: IslandMetrics): Float =
        rubber(travel, if (travel > 0f) LIMIT_DOWN else (m.top - 2f).coerceIn(0f, LIMIT_UP))

    private fun rubber(travel: Float, limit: Float): Float =
        if (limit <= 0f) 0f else limit * (1f - exp(-abs(travel) / (limit * 1.5f))) * sign(travel)

    /** Resting rectangle [w] × [h] with corner radius [r], pulled by [dx] / [dy] (dp, + is right / down). */
    fun shape(w: Float, h: Float, r: Float, dx: Float, dy: Float, camera: CameraHole?): StretchedShape {
        val ax = abs(dx)
        val ay = abs(dy)
        val thinX = 0.16f * ay
        val thinY = 0.055f * ax

        var left = -w / 2f + thinX + (if (dx < 0f) dx else 0.1f * dx)
        var right = w / 2f - thinX + (if (dx > 0f) dx else 0.1f * dx)
        var top = thinY + (if (dy < 0f) dy else 0.08f * dy)
        var bottom = h - thinY + (if (dy > 0f) dy else 0.08f * dy)

        // Without a known hole nothing moves inwards at all.
        left = min(left, max(-w / 2f, camera?.let { it.x - it.halfWidth - CAMERA_MARGIN } ?: -w / 2f))
        right = max(right, min(w / 2f, camera?.let { it.x + it.halfWidth + CAMERA_MARGIN } ?: (w / 2f)))
        top = min(top, max(0f, camera?.let { it.y - it.halfHeight - CAMERA_MARGIN } ?: 0f))
        bottom = max(bottom, min(h, camera?.let { it.y + it.halfHeight + CAMERA_MARGIN } ?: h))

        val width = right - left
        val height = bottom - top
        val base = min(r, min(width, height) / 2f)

        // Sideways: the pulled end turns from a semicircle into a longer, softer tip.
        fun tipX(pull: Float) = base + 0.26f * max(0f, pull)
        // Up and down: the pulled side sags into one wide curve.
        fun sagX(pull: Float, limit: Float) = base + (width / 2f - base) * 0.45f * smooth(max(0f, pull) / limit)
        fun sagY(pull: Float) = base + max(0f, pull)

        val sagDown = sagX(dy, LIMIT_DOWN)
        val sagUp = sagX(-dy, LIMIT_DOWN)
        val tipLeft = tipX(-dx)
        val tipRight = tipX(dx)
        var tl = StretchedShape.Radius(max(tipLeft, sagUp), sagY(-dy))
        var tr = StretchedShape.Radius(max(tipRight, sagUp), sagY(-dy))
        var br = StretchedShape.Radius(max(tipRight, sagDown), sagY(dy))
        var bl = StretchedShape.Radius(max(tipLeft, sagDown), sagY(dy))

        // Neighbouring corners have to share their edge.
        val f = minOf(
            minOf(1f, width / (tl.x + tr.x), width / (bl.x + br.x)),
            minOf(height / (tl.y + bl.y), height / (tr.y + br.y)),
        )
        if (f < 1f) {
            tl *= f; tr *= f; br *= f; bl *= f
        }
        if (camera != null) {
            tl = clear(tl, base, camera.x - left, camera.y - top, camera)
            tr = clear(tr, base, right - camera.x, camera.y - top, camera)
            br = clear(br, base, right - camera.x, bottom - camera.y, camera)
            bl = clear(bl, base, camera.x - left, bottom - camera.y, camera)
        }
        return StretchedShape(left, top, right, bottom, tl, tr, br, bl)
    }

    /**
     * Tightens a corner until its curve clears the hole, whose centre lies [cx] / [cy] inwards from
     * the corner. Only ever needed for very small islands with a manual offset.
     */
    private fun clear(radius: StretchedShape.Radius, base: Float, cx: Float, cy: Float, camera: CameraHole): StretchedShape.Radius {
        val hw = camera.halfWidth + CAMERA_MARGIN / 2f
        val hh = camera.halfHeight + CAMERA_MARGIN / 2f
        var r = radius
        while (min(r.x, r.y) > 0.3f * base && ARC.any { (c, s) -> cutsOff(r, cx - hw * c, cy - hh * s) }) r *= 0.96f
        return r
    }

    private fun cutsOff(r: StretchedShape.Radius, x: Float, y: Float): Boolean {
        if (x >= r.x || y >= r.y) return false
        val u = (r.x - x) / r.x
        val v = (r.y - y) / r.y
        return u * u + v * v > 1f
    }

    /** Quarter of the hole's outline that faces a corner. */
    private val ARC = List(10) { i -> (i * PI / 18).toFloat().let { cos(it) to sin(it) } }

    /** How far (dp) a pill of width [w] may be moved sideways without uncovering the hole. */
    fun maxShift(w: Float, camera: CameraHole?): Float =
        if (camera == null) Float.MAX_VALUE
        else (w / 2f - abs(camera.x) - camera.halfWidth - CAMERA_MARGIN).coerceAtLeast(0f)

    /** Height (dp) the island may not fall below while springs swing past their target. */
    fun minHeight(restHeight: Float, camera: CameraHole?): Float =
        if (camera == null) 0f else min(restHeight, camera.y + camera.halfHeight + CAMERA_MARGIN / 2f)

    /** The same for its width. */
    fun minWidth(camera: CameraHole?): Float = if (camera == null) 0f else 2f * (abs(camera.x) + camera.halfWidth) + CAMERA_MARGIN

    private fun smooth(t: Float): Float {
        val c = t.coerceIn(0f, 1f)
        return c * c * (3f - 2f * c)
    }
}
