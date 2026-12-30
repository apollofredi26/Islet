package app.islet.overlay

import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import app.islet.core.CallActivity
import app.islet.core.CameraHole
import app.islet.core.Style
import app.islet.core.topic
import app.islet.core.TravelMode
import app.islet.core.AlertEntry
import app.islet.data.UnlockLook
import app.islet.core.NavigationActivity
import app.islet.core.AlarmActivity
import android.os.Build
import androidx.compose.ui.layout.onSizeChanged
import app.islet.core.PrivacyState
import androidx.compose.ui.graphics.Brush
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.RenderEffect
import android.graphics.Shader
import android.os.SystemClock
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.PressGestureScope
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import app.islet.core.FlashlightActivity
import app.islet.core.IslandLayout
import app.islet.core.IslandMetrics
import app.islet.core.IslandScene
import app.islet.core.IslandStretch
import app.islet.core.StretchedShape
import app.islet.core.LiveActivity
import app.islet.core.NotificationAlert
import app.islet.core.contentKey
import app.islet.core.ShapeSpec
import app.islet.core.UnlockAlert
import app.islet.core.UnlockStage
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.withFrameNanos
import app.islet.overlay.halo.Halo
import app.islet.overlay.halo.LocalHalo
import app.islet.ui.theme.Fonts
import androidx.compose.material3.LocalTextStyle
import androidx.compose.ui.text.TextStyle
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sign

/**
 * The island itself. Drawn in two layers:
 *  1. a shape layer (black pill + bubbles, with a grey hairline behind them). While bubbles split off it runs through a
 *     blur + alpha-threshold filter, which makes the shapes melt into each other like liquid.
 *  2. a content layer that is clipped to the very same animated geometry.
 * Width, height and corner radius are independent springs, so the shape stretches organically
 * instead of scaling uniformly.
 */
@Composable
fun IslandSurface(
    scene: IslandScene,
    metrics: IslandMetrics,
    motion: IslandMotion,
    modifier: Modifier = Modifier,
    applyHorizontalOffset: Boolean = false,
    interactive: Boolean = true,
    /** Brightness of the grey hairline around the shapes, 0 (off) to 1. */
    outline: Float = 0f,
    /** Resting a finger on the empty island builds up the light and then calls [IslandCallbacks.onHold]. */
    holdForGemini: Boolean = false,
    /** Light around the island for everything, not just Gemini. */
    lights: Boolean = true,
    /** Dots next to the camera while an app listens or watches. */
    privacy: PrivacyState = PrivacyState(),
    callbacks: IslandCallbacks = IslandCallbacks.None,
    /** What the season adds, null = as the calendar and the settings say. */
    festive: Festive? = null,
) {
    // The island is a drawing around a hole of fixed size: its texts can't grow with the font size of the
    // system, and its sides don't swap in languages that are written from right to left.
    CompositionLocalProvider(
        LocalDensity provides Density(LocalDensity.current.density, 1f),
        LocalLayoutDirection provides LayoutDirection.Ltr,
        LocalFestive provides (festive ?: rememberFestive(scene)),
        LocalChoices provides metrics,
    ) {
        // Every topic can be calmer than the rest.
        IslandDrawing(scene, metrics.of(scene), motion, modifier, applyHorizontalOffset, interactive, outline, holdForGemini, lights && metrics.on(scene.topic, Style.Light), privacy, callbacks, metrics)
    }
}

@Composable
private fun IslandDrawing(
    scene: IslandScene,
    metrics: IslandMetrics,
    motion: IslandMotion,
    modifier: Modifier,
    applyHorizontalOffset: Boolean,
    interactive: Boolean,
    outline: Float,
    holdForGemini: Boolean,
    lights: Boolean,
    privacy: PrivacyState,
    callbacks: IslandCallbacks,
    /** Without what only counts for [scene]. */
    general: IslandMetrics,
) {
    // ---- Unlock choreography ----------------------------------------------------------------------
    // pinch narrower → drop into the square → (scan / success) → height folds up → width returns.
    val unlock = ((scene as? IslandScene.Alert)?.entry?.alert as? UnlockAlert)
    val unlockEntry = if (unlock != null) (scene as IslandScene.Alert).entry.id else null
    var pinching by remember(unlockEntry) { mutableStateOf(unlockEntry != null) }
    LaunchedEffect(unlockEntry) {
        if (unlockEntry != null) {
            delay(motion.ms(UNLOCK_PINCH_MS).toLong())
            pinching = false
        }
    }
    val previousUnlockStage = remember { arrayOfNulls<UnlockStage>(1) }
    val leavingUnlock = unlock == null && previousUnlockStage[0] == UnlockStage.Closing
    SideEffect { previousUnlockStage[0] = unlock?.stage }

    // ---- Big entrances ---------------------------------------------------------------------------
    // The pill breathes in, throws the object out, waits – and opens when it comes back.
    val heroKey: Any? = when (scene) {
        is IslandScene.Alert -> scene.entry.id.takeIf { metrics.bigAlerts && scene.entry.alert.isStage && (scene.entry.alert as? NotificationAlert)?.quiet != true }
        is IslandScene.Expanded -> scene.contentKey().takeIf { metrics.bigAlerts && (scene.primary is AlarmActivity || (scene.primary as? CallActivity)?.incoming == true) }
        else -> null
    }.takeIf { Build.VERSION.SDK_INT >= 33 }
    // The phone shows its own panel for a call in the same place. So for a call the island opens right away
    // and is there before anybody can read what is below it.
    val ringing = (scene as? IslandScene.Expanded)?.primary is CallActivity
    var waiting by remember(heroKey) { mutableStateOf(heroKey != null && !ringing) }
    var thrown by remember(heroKey) { mutableStateOf(heroKey == null) }
    LaunchedEffect(heroKey) {
        if (heroKey != null) {
            delay(motion.ms(HeroTiming.DOCK + 60).toLong())
            waiting = false
            // Normally long done by the object itself.
            thrown = true
        }
    }

    val target = if (unlock != null && pinching) {
        ShapeSpec(metrics.baseWidth * IslandLayout.UNLOCK_PINCH, metrics.baseHeight, metrics.baseHeight / 2f)
    } else if (waiting) {
        val w = metrics.baseWidth * if (thrown) 1f else HERO_PINCH
        ShapeSpec(w, metrics.baseHeight, metrics.baseHeight / 2f)
    } else {
        IslandLayout.main(scene, metrics).let { s ->
            // The dots for microphone and camera stand next to the hole, so a very small island makes room for them.
            val dots = if (scene is IslandScene.Idle) (if (privacy.microphone) 1 else 0) + (if (privacy.camera) 1 else 0) else 0
            val hole = metrics.camera
            if (dots == 0 || hole == null) s else s.copy(w = max(s.w, 2f * (abs(hole.x) + hole.halfWidth + 6f + 9f * dots)))
        }
    }
    val lastArea = remember { FloatArray(1) { target.w * target.h } }
    val expanding = target.w * target.h >= lastArea[0] - 0.5f
    SideEffect { lastArea[0] = target.w * target.h }

    val wSpec: AnimationSpec<Float>
    val hSpec: AnimationSpec<Float>
    val rSpec: AnimationSpec<Float>
    when {
        unlock != null && pinching -> {
            wSpec = spring(1f, motion.k(450f)); hSpec = wSpec; rSpec = wSpec
        }
        unlock?.stage == UnlockStage.Closing -> {
            wSpec = spring(1f, motion.k(700f))
            hSpec = spring(0.7f, motion.k(760f))
            rSpec = spring(0.9f, motion.k(760f))
        }
        unlock != null -> {
            wSpec = spring(0.86f, motion.k(650f)); hSpec = wSpec; rSpec = wSpec
        }
        waiting -> {
            wSpec = spring(if (thrown) 0.42f else 0.9f, motion.k(if (thrown) 520f else 900f)); hSpec = wSpec; rSpec = wSpec
        }
        leavingUnlock -> {
            wSpec = spring(1f, motion.k(260f))
            hSpec = spring(0.8f, motion.k(500f))
            rSpec = spring(1f, motion.k(500f))
        }
        else -> {
            wSpec = if (expanding) motion.expand(0.92f) else motion.collapse(0.94f)
            hSpec = if (expanding) motion.expand(1.12f) else motion.collapse(1.04f)
            rSpec = if (expanding) motion.expand(1.12f) else motion.collapse(1f)
        }
    }

    val wSpring = animateFloatAsState(target.w, wSpec, label = "w")
    // A spring that swings past the smallest island must not uncover the camera.
    val wState = remember(wSpring, metrics) { derivedStateOf { max(wSpring.value, IslandStretch.minWidth(metrics.camera)) } }
    val hState = animateFloatAsState(target.h, hSpec, label = "h")
    val rState = animateFloatAsState(target.r, rSpec, label = "r")
    // Moves together with the height, so a small island stays around the camera on its way.
    val dropState = animateFloatAsState(target.drop, hSpec, label = "drop")
    val top: () -> Float = { metrics.top + dropState.value.coerceAtLeast(0f) }
    // The hole as seen from the upper edge of the island.
    val hole: () -> CameraHole? = { metrics.camera?.let { c -> dropState.value.let { d -> if (d <= 0f) c else c.copy(y = c.y - d) } } }

    // ---- Morph blur ------------------------------------------------------------------------------
    // While the island grows or shrinks it blurs slightly, proportional to how fast its outline
    // moves: strongest mid-flight, fading to perfectly sharp as the spring settles.
    val morphBlur = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(target.w, target.h) {
        var lastW = wState.value
        var lastH = hState.value
        var lastT = withFrameNanos { it }
        while (true) {
            val settled = withFrameNanos { now ->
                val dt = ((now - lastT) / 1_000_000_000f).coerceAtLeast(0.001f)
                lastT = now
                val w = wState.value
                val h = hState.value
                val speed = (abs(w - lastW) + abs(h - lastH)) / dt // dp per second
                lastW = w
                lastH = h
                val wanted = (speed / MORPH_BLUR_FULL_SPEED).coerceIn(0f, 1f)
                morphBlur.floatValue = morphBlur.floatValue * 0.55f + wanted * 0.45f
                abs(w - target.w) < 0.3f && abs(h - target.h) < 0.3f && morphBlur.floatValue < 0.02f
            }
            if (settled) break
        }
        morphBlur.floatValue = 0f
    }

    val hidden = scene is IslandScene.Hidden
    // It closes like an eye: into the camera first, and only then it is gone. The way out is the same.
    val alphaState = animateFloatAsState(
        if (hidden) 0f else 1f, if (hidden) tween(motion.ms(130), delayMillis = motion.ms(HIDE_AFTER_MS)) else tween(motion.ms(90)), label = "alpha",
    )

    val scope = rememberCoroutineScope()
    val press = remember { PressFeedback(scope) }
    val pressTarget = if (press.pressed && scene !is IslandScene.Expanded) pressScale(target.w) else 1f
    val pressState = animateFloatAsState(pressTarget, spring(dampingRatio = 0.55f, stiffness = 520f), label = "press")
    val dragX = remember { Animatable(0f) }
    // How far the empty island is pulled out of shape (dp).
    val pull = remember { Animatable(Offset.Zero, Offset.VectorConverter) }
    val pullPath = remember { Path() }
    // Sideways shift of the other presentations – never further than the camera stays covered.
    val shift: Density.() -> Float = {
        val room = IslandStretch.maxShift(wState.value, metrics.camera)
        dragX.value.coerceIn(-room * this.density, room * this.density)
    }

    val heroes = remember { HeroStage() }
    val heroRect = remember { FloatArray(6) }
    val openShape = IslandLayout.main(scene, metrics)
    val stageWidth = remember { FloatArray(1) }

    val secondary = (scene as? IslandScene.Compact)?.secondary.orEmpty()
    val right = rememberBubble(secondary.getOrNull(0), motion)
    val left = rememberBubble(secondary.getOrNull(1), motion)
    val density = LocalDensity.current
    val maxGooPx = with(density) { 9.dp.toPx() }
    val thresholdFilter = remember {
        ColorMatrixColorFilter(
            ColorMatrix(
                floatArrayOf(
                    1f, 0f, 0f, 0f, 0f,
                    0f, 1f, 0f, 0f, 0f,
                    0f, 0f, 1f, 0f, 0f,
                    0f, 0f, 0f, 26f, -26f * 128f,
                )
            )
        )
    }

    val currentScene by rememberUpdatedState(scene)
    val cb by rememberUpdatedState(callbacks)
    val currentMetrics by rememberUpdatedState(metrics)
    val currentMotion by rememberUpdatedState(motion)
    val idle = scene is IslandScene.Idle

    // ---- Gemini light ----------------------------------------------------------------------------
    val halo = remember { Halo() }
    val festive = LocalFestive.current
    val gemini = scene as? IslandScene.Gemini
    var charging by remember { mutableStateOf(false) }
    val geminiOn by rememberUpdatedState(gemini != null)
    // The wave starts when the object leaves the island, not before.
    val light = when {
        heroKey != null && !thrown -> null
        // Recognised, but the padlock is still closed: keep the faint light of the scan.
        unlock != null && unlock.stage == UnlockStage.Success && !heroes.unlocked && metrics.unlockLook == UnlockLook.Hologram && Build.VERSION.SDK_INT >= 33 ->
            lightFor(IslandScene.Alert(AlertEntry(unlock.copy(stage = UnlockStage.Scanning), unlockEntry ?: 0L)), lights)
        else -> lightFor(scene, lights, festive.objects)
    }
    val currentLight by rememberUpdatedState(light)
    val geminiListening by rememberUpdatedState(gemini?.listening == true)
    val holdEnabled by rememberUpdatedState(holdForGemini)
    val holdTimer = remember { arrayOfNulls<Job>(1) }
    LaunchedEffect(light?.key, charging) {
        if (light != null || charging || halo.strength > 0f) {
            halo.run({ currentLight }, { charging }, { geminiListening }, { currentMotion.speed })
        }
    }
    val xOffsetDp = if (applyHorizontalOffset) metrics.offsetX else 0f

    val shapeEffects: GraphicsLayerScope.() -> Unit = {
        // Liquid bridge only while a bubble splits off or merges back. Once it has
        // settled the effect is off, so pill and bubble don't "pull" at each other.
        val goo = maxOf(right.goo, left.goo)
        if (goo > 0.03f) {
            val r = maxGooPx * goo
            renderEffect = RenderEffect.createColorFilterEffect(
                thresholdFilter,
                RenderEffect.createBlurEffect(r, r, Shader.TileMode.DECAL),
            ).asComposeRenderEffect()
            compositingStrategy = CompositingStrategy.Offscreen
        } else {
            // Edges soften just a touch while the shape is in motion.
            val r = morphBlur.floatValue * MORPH_BLUR_SHAPE_DP.dp.toPx()
            renderEffect = if (r > 0.3f) BlurEffect(r, r, TileMode.Decal) else null
            compositingStrategy = CompositingStrategy.Auto
        }
    }

    // Pill and bubbles in one colour, every edge moved outwards by [grow] px.
    val drawShapes: DrawScope.(Color, Float) -> Unit = { color, grow ->
        val top = top().dp.toPx()
        val hole = hole()
        val baseX = size.width / 2f + xOffsetDp.dp.toPx()
        val cx = baseX + shift()
        val hDp = max(hState.value, IslandStretch.minHeight(metrics.baseHeight, hole))
        val w = wState.value.dp.toPx()
        val h = hDp.dp.toPx()
        val r = min(rState.value.dp.toPx(), min(w, h) / 2f) + grow
        val p = pull.value
        scale(pressState.value, pressState.value, pivot = Offset(cx, top + h / 2f)) {
            if (p == Offset.Zero) {
                drawRoundRect(color, Offset(cx - w / 2f - grow, top - grow), Size(w + 2f * grow, h + 2f * grow), CornerRadius(r, r))
            } else {
                val s = IslandStretch.shape(wState.value, hDp, rState.value, p.x, p.y, hole)
                fun corner(c: StretchedShape.Radius) = CornerRadius(c.x.dp.toPx() + grow, c.y.dp.toPx() + grow)
                pullPath.reset()
                pullPath.addRoundRect(
                    RoundRect(
                        left = cx + s.left.dp.toPx() - grow,
                        top = top + s.top.dp.toPx() - grow,
                        right = cx + s.right.dp.toPx() + grow,
                        bottom = top + s.bottom.dp.toPx() + grow,
                        topLeftCornerRadius = corner(s.topLeft),
                        topRightCornerRadius = corner(s.topRight),
                        bottomRightCornerRadius = corner(s.bottomRight),
                        bottomLeftCornerRadius = corner(s.bottomLeft),
                    )
                )
                drawPath(pullPath, color)
            }
        }
        for ((bubble, side) in listOf(right to 1f, left to -1f)) {
            val progress = bubble.progress.value
            if (bubble.shown == null || progress <= 0.002f) continue
            val full = metrics.bubble.dp.toPx()
            val bs = full * mix(0.5f, 1f, progress.coerceIn(0f, 1.2f))
            val x = bubbleOffset(side, progress, w, bs, full, metrics.gap.dp.toPx(), pressState.value, bubble.scale.value)
            drawCircle(color, bs * bubble.scale.value / 2f + grow, Offset(baseX + x, top + h / 2f))
        }
    }

    CompositionLocalProvider(
        LocalIslandCallbacks provides callbacks,
        LocalIslandMotion provides motion,
        LocalHalo provides halo,
        LocalTextStyle provides TextStyle(fontFamily = Fonts.Island, color = Color.White),
    ) {
        Box(
            modifier.graphicsLayer {
                alpha = alphaState.value
            }
        ) {
            if (festive.decor) SnowFall(scene, Modifier.fillMaxSize())

            // ---- Layer 0: light --------------------------------------------------------------
            Canvas(Modifier.fillMaxSize().onSizeChanged { stageWidth[0] = it.width.toFloat() }) {
                val scale = pressState.value
                val centre = Offset(
                    size.width / 2f + xOffsetDp.dp.toPx() + shift(),
                    (top() + hState.value / 2f).dp.toPx(),
                )
                val r = min(rState.value, min(wState.value, hState.value) / 2f)
                halo.drawLight(this, centre, wState.value / 2f * scale, hState.value / 2f * scale, r * scale)
            }

            // ---- Layer 1: shapes ------------------------------------------------------------
            // The hairline is the same set of shapes, a touch larger, in grey and *behind* the black
            // ones. Running it through the same effects keeps it glued to the outline in every
            // phase, including the liquid bridge between pill and bubble.
            if (outline > 0f) {
                val grey = OUTLINE_MAX_GREY * outline.coerceAtMost(1f)
                val outlineColor = Color(grey, grey, grey * 1.03f)
                Canvas(Modifier.fillMaxSize().graphicsLayer(shapeEffects)) {
                    // The light has its own rim, a grey line in between would only dull it.
                    val visible = 1f - halo.strength
                    if (visible > 0f) drawShapes(outlineColor.copy(alpha = visible), OUTLINE_WIDTH_DP.dp.toPx())
                }
            }
            Canvas(Modifier.fillMaxSize().graphicsLayer(shapeEffects)) {
                drawShapes(Color.Black, 0f)
            }

            // ---- Colour mist inside the island -----------------------------------------------------
            val onIsland = Modifier
                .layout { measurable, constraints ->
                        val w = wState.value.dp.roundToPx().coerceAtLeast(1)
                        val h = hState.value.dp.roundToPx().coerceAtLeast(1)
                        val placeable = measurable.measure(Constraints.fixed(w, h))
                        layout(constraints.maxWidth, constraints.maxHeight) {
                            val x = (constraints.maxWidth - w) / 2f + xOffsetDp.dp.toPx() + shift()
                            placeable.place(x.roundToInt(), top().dp.roundToPx())
                        }
                    }
            // Drawn on the moving shape itself so it always reaches the edge.
            val misty = when (scene) {
                is IslandScene.Expanded -> scene.primary.let { it !is FlashlightActivity && (it !is NavigationActivity || it.mode == TravelMode.Walk) }
                is IslandScene.TurnOff -> true
                is IslandScene.Alert -> scene.entry.alert.let { it is NotificationAlert || (metrics.bigAlerts && it !is UnlockAlert) }
                else -> false
            }
            val mist by animateFloatAsState(if (misty && !waiting) 1f else 0f, tween(motion.ms(if (misty) 420 else 160)), label = "mist")
            if (mist > 0.01f) {
                Box(
                    onIsland.graphicsLayer {
                        clip = true
                        shape = RoundedCornerShape(min(rState.value, min(wState.value, hState.value) / 2f).dp)
                        alpha = mist
                    }
                ) {
                    val call = (scene as? IslandScene.Expanded)?.primary as? CallActivity
                    if (call != null && metrics.bigAlerts) CallBackdrop(call, Modifier.fillMaxSize()) else FlowBackground(Modifier.fillMaxSize())
                }
            }

            // ---- Snow and lights of the season -----------------------------------------------------
            // Around a bare camera there is no room for it.
            if (festive.decor && (scene !is IslandScene.Idle || target.w > DECOR_LEAST)) IslandDecor(scene, Modifier.fillMaxSize()) {
                val hole = hole()
                val h = max(hState.value, IslandStretch.minHeight(metrics.baseHeight, hole))
                val p = pull.value
                val cx = size.width / 2f + xOffsetDp.dp.toPx() + shift()
                val top = top().dp.toPx()
                val k = pressState.value
                val s = IslandStretch.shape(wState.value, h, rState.value, p.x, p.y, hole)
                val mid = top + h.dp.toPx() / 2f
                val rect = Rect(cx + s.left.dp.toPx() * k, mid + (top + s.top.dp.toPx() - mid) * k, cx + s.right.dp.toPx() * k, mid + (top + s.bottom.dp.toPx() - mid) * k)
                fun corner(c: StretchedShape.Radius) = Size((c.x.dp.toPx() * k).coerceIn(1f, rect.width / 2f), (c.y.dp.toPx() * k).coerceIn(1f, max(rect.height, 1f)))
                Rim(rect, corner(s.topLeft), corner(s.topRight), corner(s.bottomRight), corner(s.bottomLeft))
            }

            // ---- Objects in front of the island ----------------------------------------------------
            HeroLayer(
                stage = heroes,
                owner = scene.contentKey(),
                modifier = Modifier.fillMaxSize(),
                island = {
                    val h = max(hState.value, IslandStretch.minHeight(metrics.baseHeight, hole()))
                    heroRect[0] = stageWidth[0] / 2f + xOffsetDp * density.density + density.shift()
                    heroRect[1] = top() * density.density
                    heroRect[2] = wState.value * density.density
                    heroRect[3] = h * density.density
                    heroRect[4] = openShape.w * density.density
                    heroRect[5] = openShape.h * density.density
                    heroRect
                },
                onLaunch = {
                    thrown = true
                    // Recoil: the pill is pulled along for a moment and snaps back. An open island is too large for that.
                    if (!ringing) scope.launch {
                        pull.animateTo(Offset(0f, HERO_RECOIL), spring(0.9f, motion.k(1500f)))
                        pull.animateTo(Offset.Zero, spring(0.30f, motion.k(320f), Offset(0.05f, 0.05f)))
                    }
                },
            )

            // ---- Layer 2: main content --------------------------------------------------------
            Box(
                Modifier
                    .then(onIsland)
                    .graphicsLayer {
                        scaleX = pressState.value
                        scaleY = pressState.value
                        clip = true
                        shape = RoundedCornerShape(min(rState.value, min(wState.value, hState.value) / 2f).dp)
                        // Content blurs a little while the island morphs (the unlock sequence has
                        // its own motion blur and stays untouched).
                        val r = if (unlock != null) 0f else morphBlur.floatValue * MORPH_BLUR_CONTENT_DP.dp.toPx()
                        renderEffect = if (r > 0.3f) BlurEffect(r, r, TileMode.Decal) else null
                    }
                    .pointerInput(interactive, idle) {
                        if (!interactive || !idle) return@pointerInput
                        holdAndPull(
                            press = press,
                            onClick = { cb.onPress() },
                            onRest = {
                                holdTimer[0]?.cancel()
                                if (holdEnabled) holdTimer[0] = scope.launch {
                                    delay(HOLD_BEFORE_CHARGE_MS)
                                    charging = true
                                    cb.onHoldStart()
                                    delay((Halo.CHARGE_SECONDS * 1000f / currentMotion.speed).toLong())
                                    cb.onHold()
                                    charging = false
                                }
                            },
                            onRestEnd = {
                                holdTimer[0]?.cancel()
                                if (charging) {
                                    charging = false
                                    if (!geminiOn) cb.onHoldCancelled()
                                }
                            },
                            onPull = { travel ->
                                val to = Offset(IslandStretch.rubberX(travel.x), IslandStretch.rubberY(travel.y, currentMetrics))
                                scope.launch { pull.animateTo(to, spring(PULL_DAMPING, PULL_STIFFNESS)) }
                            },
                            onRelease = {
                                // Lets go like rubber: swings past its resting shape once or twice.
                                val damping = mix(0.62f, 0.34f, currentMotion.bounce)
                                scope.launch { pull.animateTo(Offset.Zero, spring(damping, currentMotion.k(PULL_RELEASE_STIFFNESS), Offset(0.05f, 0.05f))) }
                            },
                            onSwipeDown = { cb.onSwipeDown(IslandScene.Idle) },
                            onSwipeUp = { cb.onSwipeUp(IslandScene.Idle) },
                            onSwipeSideways = { cb.onSwipeSideways(IslandScene.Idle) },
                        )
                    }
                    .pointerInput(interactive, idle) {
                        if (!interactive || idle) return@pointerInput
                        detectTapGestures(
                            onPress = {
                                val s = currentScene
                                press.track(this) { if (s !is IslandScene.Expanded || s.primary.open != null) cb.onPress() }
                            },
                            onTap = { cb.onTap(currentScene) },
                            onLongPress = { cb.onLongPress(currentScene) },
                        )
                    }
                    .pointerInput(interactive, idle) {
                        if (!interactive || idle) return@pointerInput
                        var total = Offset.Zero
                        val limit = 22.dp.toPx()
                        try {
                            detectDragGestures(
                                onDragStart = { total = Offset.Zero },
                                onDragEnd = {
                                    val t = total
                                    scope.launch { dragX.animateTo(0f, spring(0.5f, 420f)) }
                                    when {
                                        abs(t.x) > 44.dp.toPx() && abs(t.x) > abs(t.y) -> cb.onSwipeSideways(currentScene)
                                        t.y < -26.dp.toPx() -> cb.onSwipeUp(currentScene)
                                        t.y > 34.dp.toPx() -> cb.onSwipeDown(currentScene)
                                    }
                                },
                                onDragCancel = { scope.launch { dragX.animateTo(0f, spring(0.5f, 420f)) } },
                            ) { change, amount ->
                                change.consume()
                                total += amount
                                // Rubber band: follows the finger a little, never more than [limit].
                                val rubber = limit * (1f - exp(-abs(total.x) / (limit * 2.5f))) * sign(total.x)
                                scope.launch { dragX.snapTo(rubber) }
                            }
                        } finally {
                            // The scene changed under the finger: no drag end arrives, so let go here.
                            if (dragX.value != 0f) scope.launch { dragX.animateTo(0f, spring(0.5f, 420f)) }
                        }
                    }
            ) {
                AnimatedContent(
                    targetState = scene,
                    contentKey = { it.contentKey() },
                    transitionSpec = {
                        val enter = fadeIn(tween(motion.ms(250), delayMillis = motion.ms(70))) +
                            scaleIn(initialScale = 0.84f, animationSpec = spring(0.74f, motion.stiffness(0.42f)))
                        val exit = fadeOut(tween(motion.ms(120))) +
                            scaleOut(targetScale = 0.9f, animationSpec = tween(motion.ms(170)))
                        (enter togetherWith exit).using(SizeTransform(clip = false) { _, _ -> snap() })
                    },
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.fillMaxSize(),
                    label = "island-content",
                ) { s ->
                    // Content blurs in and out while the shape morphs – the signature effect.
                    val blur by transition.animateFloat(
                        transitionSpec = { tween(motion.ms(230)) },
                        label = "content-blur",
                    ) { state -> if (state == EnterExitState.Visible) 0f else 16f }
                    // What leaves keeps its own look until it is gone.
                    val own = general.of(s)
                    val spec = IslandLayout.contentSize(s, own)
                    // Unlock content is anchored to the top edge: while the square folds up it is
                    // cut off from below instead of sliding along with the shrinking shape.
                    val anchorTop = s is IslandScene.Alert && s.entry.alert is UnlockAlert
                    Box(
                        Modifier
                            .then(if (anchorTop) Modifier.fillMaxSize().wrapContentSize(Alignment.TopCenter, unbounded = true) else Modifier)
                            .requiredSize(spec.w.dp, spec.h.dp)
                            .graphicsLayer {
                                val b = blur.dp.toPx()
                                if (b > 0.5f) renderEffect = BlurEffect(b, b, TileMode.Decal)
                            }
                    ) {
                        CompositionLocalProvider(
                            LocalHeroStage provides heroes,
                            LocalHeroOwner provides s.contentKey(),
                            LocalEntranceDelay provides if (heroKey != null) HeroTiming.CONTENT else 0,
                            LocalPlain provides !own.bigAlerts,
                        ) { SceneContent(s, own, spec.w) }
                    }
                }
            }

            // ---- Microphone / camera in use ------------------------------------------------------
            val dots = scene is IslandScene.Idle || scene is IslandScene.Compact || scene is IslandScene.Expanded
            val micDot by animateFloatAsState(if (dots && privacy.microphone) 1f else 0f, spring(0.5f, 320f), label = "mic")
            val camDot by animateFloatAsState(if (dots && privacy.camera) 1f else 0f, spring(0.5f, 320f), label = "cam")
            if (micDot > 0.01f || camDot > 0.01f) {
                Canvas(Modifier.fillMaxSize()) {
                    val hole = metrics.camera
                    val y = (metrics.top + (hole?.y ?: (metrics.baseHeight / 2f))).dp.toPx()
                    var x = size.width / 2f + xOffsetDp.dp.toPx() + shift() + ((hole?.x ?: 0f) + (hole?.halfWidth ?: 10f) + 9f).dp.toPx()
                    for ((v, color) in listOf(camDot to Color(0xFF30D158), micDot to Color(0xFFFF9F0A))) {
                        if (v <= 0.01f) continue
                        val r = 2.6.dp.toPx() * v
                        softLight(listOf(color.copy(alpha = 0.55f), Color.Transparent), Offset(x, y), r * 3f)
                        drawCircle(color, r, Offset(x, y))
                        x += 9.dp.toPx() * v
                    }
                }
            }

            // ---- Bubbles (minimal presentations) -------------------------------------------------
            for ((bubble, side) in listOf(right to 1f, left to -1f)) {
                val shown = bubble.shown ?: continue
                Box(
                    Modifier
                        .layout { measurable, constraints ->
                            val p = bubble.progress.value
                            val full = metrics.bubble.dp.toPx()
                            val bs = (full * mix(0.5f, 1f, p.coerceIn(0f, 1.2f))).roundToInt().coerceAtLeast(1)
                            val w = wState.value.dp.toPx()
                            val h = hState.value.dp.toPx()
                            val cx = constraints.maxWidth / 2f + xOffsetDp.dp.toPx() +
                                bubbleOffset(side, p, w, bs.toFloat(), full, metrics.gap.dp.toPx(), pressState.value, bubble.scale.value)
                            val placeable = measurable.measure(Constraints.fixed(bs, bs))
                            layout(constraints.maxWidth, constraints.maxHeight) {
                                placeable.place(
                                    (cx - bs / 2f).roundToInt(),
                                    (top().dp.toPx() + h / 2f - bs / 2f).roundToInt(),
                                )
                            }
                        }
                        .graphicsLayer {
                            alpha = ((bubble.progress.value - 0.35f) / 0.65f).coerceIn(0f, 1f)
                            scaleX = bubble.scale.value
                            scaleY = bubble.scale.value
                            clip = true
                            shape = CircleShape
                        }
                        .pointerInput(shown.key, interactive) {
                            if (!interactive) return@pointerInput
                            detectTapGestures(
                                onPress = { bubble.press.track(this) { cb.onPress() } },
                                onTap = { cb.onBubbleTap(shown) },
                                onLongPress = { cb.onBubbleLongPress(shown) },
                            )
                        }
                ) {
                    CompositionLocalProvider(LocalPlain provides !general.of(shown.topic).bigAlerts) { MinimalContent(shown) }
                }
            }
        }
    }
}

/** Width the pill breathes in to before it throws an object, and how far it is pulled along (dp). */
private const val HERO_PINCH = 0.84f
private const val HERO_RECOIL = 24f

/** The island has almost reached the camera when it starts to fade (ms). */
private const val HIDE_AFTER_MS = 240

/** Narrowest empty island (dp) that carries snow and lights. */
private const val DECOR_LEAST = 64f

/** How long a finger rests before the light starts to build up; Halo.CHARGE_SECONDS later it ignites. */
private const val HOLD_BEFORE_CHARGE_MS = 230L

/** Outline speed (dp/s) at which the morph blur reaches full strength. */
private const val MORPH_BLUR_FULL_SPEED = 1400f

/** Maximum blur of the content while morphing – light, but visible. */
private const val MORPH_BLUR_CONTENT_DP = 3.5f

/** Maximum softening of the island's edges while morphing. */
private const val MORPH_BLUR_SHAPE_DP = 1.3f

/** Width of the hairline that separates the island from a black background. */
private const val OUTLINE_WIDTH_DP = 0.8f

/**
 * Grey level of the hairline at full strength. It has to stay dark: only then does it sit between
 * the black island and any brighter background, where it reads as a soft edge instead of a line.
 */
private const val OUTLINE_MAX_GREY = 0.46f

/** How much the pill gains in width when touched. The same amount for every width, capped for narrow pills. */
private const val PRESS_GROWTH_DP = 12f
private const val PRESS_MAX_SCALE = 1.1f

private fun pressScale(widthDp: Float) = min(1f + PRESS_GROWTH_DP / widthDp, PRESS_MAX_SCALE)

/** A touch that turns into a swipe within this time gives no click. */
private const val PRESS_CLICK_DELAY_MS = 45L

/** Even the quickest tap keeps the shape growing this long, otherwise it would hardly be visible. */
private const val PRESS_MIN_MS = 130L

/** A finger that rests this long before it moves pulls the empty island; a faster one swipes. */
private const val PULL_HOLD_MS = 160L

/** Spring that ties the pulled edge to the finger – tight, with a hint of lag. */
private const val PULL_DAMPING = 0.78f
private const val PULL_STIFFNESS = 1800f

/** Spring that brings the released island back into shape. */
private const val PULL_RELEASE_STIFFNESS = 260f

/**
 * Touch handling of the empty island. Resting on it gives the light click and lets the finger pull
 * the island out of shape. A quick swipe keeps its meaning: down for the notifications, up to close
 * them, sideways to bring back a hidden activity.
 */
private suspend fun PointerInputScope.holdAndPull(
    press: PressFeedback,
    onClick: () -> Unit,
    onRest: () -> Unit,
    onRestEnd: () -> Unit,
    onPull: (travelDp: Offset) -> Unit,
    onRelease: () -> Unit,
    onSwipeDown: () -> Unit,
    onSwipeUp: () -> Unit,
    onSwipeSideways: () -> Unit,
) = awaitEachGesture {
    val down = awaitFirstDown()
    var travel = Offset.Zero
    var moved = false
    var swipe = false
    var lifted = false
    var opened = false
    press.down(onClick)
    onRest()
    try {
        while (true) {
            val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
            if (change.changedToUpIgnoreConsumed()) {
                lifted = !change.isConsumed
                break
            }
            travel += change.positionChange()
            change.consume()
            if (!moved && travel.getDistance() > viewConfiguration.touchSlop) {
                moved = true
                onRestEnd()
                swipe = change.uptimeMillis - down.uptimeMillis < PULL_HOLD_MS
                if (swipe) press.cancelClick()
            }
            // Opening the shade should react to the finger, not to letting go.
            if (swipe && travel.y > 16.dp.toPx() && travel.y > abs(travel.x)) {
                opened = true
                onSwipeDown()
                break
            }
            onPull(travel / density)
        }
    } finally {
        press.up(tapped = lifted && !moved)
        onRestEnd()
        onRelease()
    }
    if (lifted && swipe && !opened) {
        when {
            abs(travel.x) > 44.dp.toPx() && abs(travel.x) > abs(travel.y) -> onSwipeSideways()
            travel.y < -26.dp.toPx() -> onSwipeUp()
        }
    }
}

/** Touch feedback of one shape: it grows under the finger and gives one light click. */
private class PressFeedback(private val scope: CoroutineScope) {
    var pressed by mutableStateOf(false)
        private set
    private var release: Job? = null
    private var start = 0L

    /** The click that is still due, or null once it was given or called off. */
    private var click: (() -> Unit)? = null
    private var clickTimer: Job? = null

    suspend fun track(gesture: PressGestureScope, onClick: () -> Unit) {
        down(onClick)
        var tapped = false
        try {
            tapped = gesture.tryAwaitRelease()
        } finally {
            up(tapped)
        }
    }

    fun down(onClick: () -> Unit) {
        release?.cancel()
        pressed = true
        start = SystemClock.uptimeMillis()
        click = onClick
        clickTimer?.cancel()
        clickTimer = scope.launch {
            delay(PRESS_CLICK_DELAY_MS)
            giveClick()
        }
    }

    fun up(tapped: Boolean) {
        if (tapped) giveClick() else cancelClick()
        val shownFor = SystemClock.uptimeMillis() - start
        release = scope.launch {
            if (tapped) delay(PRESS_MIN_MS - shownFor)
            pressed = false
        }
    }

    fun cancelClick() {
        click = null
        clickTimer?.cancel()
    }

    private fun giveClick() {
        val due = click ?: return
        click = null
        due()
    }
}

/**
 * Horizontal centre of a bubble relative to the pill's centre (px). When pill or bubble grow under
 * a finger the bubble moves outwards, so the gap between them never closes.
 */
private fun bubbleOffset(
    side: Float, progress: Float, pillWidth: Float, size: Float, fullSize: Float, gap: Float, pillScale: Float, bubbleScale: Float,
): Float {
    val inside = side * (pillWidth / 2f - size / 2f)
    val outside = side * (pillWidth / 2f * pillScale + gap + fullSize / 2f * bubbleScale)
    return mix(inside, outside, progress)
}

private class BubbleState(
    val progress: State<Float>,
    val shown: LiveActivity?,
    val press: PressFeedback,
    val scale: State<Float>,
) {
    /**
     * Strength of the liquid effect for this bubble: full while it is still close to the pill,
     * fading out as it separates, zero once it has settled at its spot.
     */
    val goo: Float
        get() {
            if (shown == null) return 0f
            val p = progress.value
            if (p <= 0.002f) return 0f
            val t = ((p - 0.45f) / (0.93f - 0.45f)).coerceIn(0f, 1f)
            return 1f - t * t * (3f - 2f * t)
        }
}

@Composable
private fun rememberBubble(target: LiveActivity?, motion: IslandMotion): BubbleState {
    val last = remember { arrayOfNulls<LiveActivity>(1) }
    if (target != null) last[0] = target
    val progress = animateFloatAsState(
        targetValue = if (target != null) 1f else 0f,
        animationSpec = if (target != null) {
            spring(dampingRatio = mix(0.8f, 0.55f, motion.bounce), stiffness = motion.stiffness(0.62f))
        } else {
            spring(dampingRatio = 0.95f, stiffness = motion.stiffness(0.4f))
        },
        label = "bubble",
    )
    val shown = target ?: if (progress.value > 0.002f) last[0] else null
    val scope = rememberCoroutineScope()
    val press = remember { PressFeedback(scope) }
    val scale = animateFloatAsState(
        if (press.pressed) PRESS_MAX_SCALE else 1f,
        spring(dampingRatio = 0.55f, stiffness = 520f),
        label = "bubble-press",
    )
    return BubbleState(progress, shown, press, scale)
}
