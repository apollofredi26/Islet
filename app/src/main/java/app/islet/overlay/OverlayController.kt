package app.islet.overlay

import android.os.SystemClock
import app.islet.core.AppChoice
import app.islet.core.Detail
import app.islet.core.Style
import app.islet.core.topic
import app.islet.core.AppInfo
import app.islet.core.CallActivity
import app.islet.core.LiveUpdateActivity
import app.islet.core.TimerActivity
import app.islet.core.TransferActivity
import app.islet.core.ChargingActivity
import app.islet.core.MediaActivity
import app.islet.core.TrackSense
import app.islet.core.enabledIn
import app.islet.core.TravelMode
import app.islet.core.Season
import app.islet.core.UnlockAlert
import app.islet.data.UnlockLook
import app.islet.core.NavigationActivity
import android.os.Build
import android.view.RoundedCorner
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableLongStateOf
import app.islet.overlay.halo.EdgeLight
import app.islet.overlay.halo.LightStyle
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChangedBy
import app.islet.core.PaymentAlert
import app.islet.core.TransferDoneAlert
import app.islet.core.PrivacyState
import app.islet.overlay.model.ModelWarmUp
import android.accessibilityservice.AccessibilityService
import android.annotation.SuppressLint
import android.content.Context
import android.content.res.Configuration
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.util.DisplayMetrics
import android.view.Display
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowInsets
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import app.islet.core.ActivityKind
import app.islet.core.DeviceInfo
import app.islet.core.FlashlightActivity
import app.islet.core.Haptics
import app.islet.core.IslandHub
import app.islet.core.IslandLayout
import app.islet.core.IslandMetrics
import app.islet.core.IslandScene
import app.islet.core.LiveActivity
import app.islet.core.NotificationAlert
import app.islet.core.SceneBuilder
import app.islet.core.UiFlags
import app.islet.data.SettingsStore
import app.islet.data.TapAction
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.math.ceil
import kotlin.math.roundToInt

/**
 * Two overlay windows (TYPE_ACCESSIBILITY_OVERLAY – above the status bar and the lock screen):
 *
 *  • the **visual** window spans the full screen width and never changes its width. Resizing a
 *    window for every state change made Android briefly show the old buffer in the new bounds,
 *    which looked like the island jumping sideways for one frame. It ignores touches.
 *  • an invisible **touch** window that is exactly as large as the island and forwards every
 *    touch to the visual window. It can be moved and resized freely – nobody sees it – so touches
 *    everywhere else keep reaching the apps and the status bar below.
 */
class IslandOverlayController(private val service: AccessibilityService) {
    private val wm = service.getSystemService(WindowManager::class.java)
    private val display: Display = service.getSystemService(DisplayManager::class.java).getDisplay(Display.DEFAULT_DISPLAY)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val owner = OverlayLifecycleOwner()
    private val visualRoot = FrameLayout(service)
    private val touchView = TouchProxyView(service, visualRoot)
    private val ui = MutableStateFlow(UiFlags(front = IslandHub.frontPackage))
    private val device = MutableStateFlow(DeviceInfo.from(service))
    private var statusBarSeen = false
    private var autoCollapseJob: Job? = null
    private var attached = false
    private var lastMeters: Float? = null
    private var lastStops: Int? = null

    /** App whose window is in front, as far as its name was seen. */
    var frontPackage: String?
        get() = ui.value.front
        set(value) = ui.update { it.copy(front = value) }
    private val tracks = TrackSense()

    /** The player is open because a new song started, not because someone opened it. */
    private var openForSong = false

    /** Navigations that have already opened once. */
    private val introduced = HashSet<String>()

    val metrics: StateFlow<IslandMetrics> = combine(device, SettingsStore.state) { d, s -> IslandMetrics.compute(d, s) }
        .stateIn(scope, SharingStarted.Eagerly, IslandMetrics.compute(device.value, SettingsStore.current))

    val scene: StateFlow<IslandScene> = combine(
        IslandHub.activities, IslandHub.alert, ui, SettingsStore.state, metrics,
    ) { acts, alert, flags, s, m ->
        SceneBuilder.build(acts.values, alert, flags, s, m.maxBubbles, IslandHub::since)
    }.stateIn(scope, SharingStarted.Eagerly, IslandScene.Idle)

    private val visualParams = baseParams().apply {
        flags = VISUAL_FLAGS
        width = WindowManager.LayoutParams.MATCH_PARENT
        height = 2
        title = "Islet"
    }

    private val touchParams = baseParams().apply {
        flags = TOUCH_FLAGS or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        width = 1
        height = 1
        title = "Islet touch"
    }

    private fun baseParams() = WindowManager.LayoutParams().apply {
        type = WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY
        format = PixelFormat.TRANSLUCENT
        gravity = Gravity.TOP or Gravity.LEFT
        x = 0
        y = 0
        layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        fitInsetsTypes = 0
        isFitInsetsIgnoringVisibility = true
        windowAnimations = 0
    }

    /** Open the assistant / put the light out – handled by GeminiMonitor. */
    var onGeminiRequested: () -> Unit = {}
    var onGeminiDismissed: () -> Unit = {}

    val callbacks = object : IslandCallbacks {
        override fun onPress() = Haptics.press(service)

        override fun onHoldStart() = Haptics.charge(service)

        override fun onUnlocked() = Haptics.unlock(service)

        override fun onHoldCancelled() = Haptics.cancel(service)

        override fun onHold() {
            Haptics.ignite(service)
            onGeminiRequested()
        }

        override fun onTap(scene: IslandScene) {
            when (scene) {
                is IslandScene.Compact -> {
                    val a = scene.primary
                    if (opensApp(a)) {
                        a.open?.invoke()
                    } else {
                        expand(a, haptic = false)
                    }
                }
                is IslandScene.Expanded -> {
                    val open = scene.primary.open
                    open?.invoke()
                    // Nothing to open: the same press that opened the details closes them.
                    if (open != null || scene.primary is ChargingActivity) collapse()
                }
                is IslandScene.Alert -> {
                    when (val a = scene.entry.alert) {
                        is NotificationAlert -> a.open?.invoke()
                        is PaymentAlert -> a.open?.invoke()
                        is TransferDoneAlert -> a.open?.invoke()
                        else -> Unit
                    }
                    IslandHub.dismissAlert()
                }
                is IslandScene.Gemini -> onGeminiDismissed()
                else -> Unit
            }
        }

        /** During a call the buttons are what counts. Opening the phone app would only take the island away. */
        private fun opensApp(a: LiveActivity) = SettingsStore.current.tapAction == TapAction.OpenApp && a.open != null && a !is CallActivity

        override fun onLongPress(scene: IslandScene) {
            when (scene) {
                is IslandScene.Compact -> expand(scene.primary)
                is IslandScene.Expanded -> askTurnOff(scene.primary)
                is IslandScene.Alert -> (scene.entry.alert as? NotificationAlert)?.packageName?.let {
                    IslandHub.dismissAlert()
                    askTurnOff(it)
                }
                else -> Unit
            }
        }

        override fun onTurnOff(app: AppChoice?) {
            Haptics.press(service)
            if (app != null) {
                SettingsStore.update { it.copy(offApps = it.offApps + app.packageName) }
                collapse()
            } else {
                ui.update { it.copy(turnOff = null) }
                scheduleAutoCollapse()
            }
        }

        override fun onBubbleTap(activity: LiveActivity) {
            if (opensApp(activity)) {
                activity.open?.invoke()
            } else {
                expand(activity, haptic = false)
            }
        }

        override fun onBubbleLongPress(activity: LiveActivity) = expand(activity)

        override fun onSwipeSideways(scene: IslandScene) {
            when (scene) {
                is IslandScene.Compact -> {
                    Haptics.tick(service)
                    ui.update { it.copy(snoozed = it.snoozed + scene.primary.key) }
                }
                IslandScene.Idle -> ui.update { it.copy(snoozed = emptySet()) }
                is IslandScene.Alert -> IslandHub.dismissAlert()
                else -> Unit
            }
        }

        override fun onSwipeUp(scene: IslandScene) {
            when (scene) {
                is IslandScene.Expanded -> {
                    val k = scene.primary.kind
                    if (k == ActivityKind.IncomingCall || k == ActivityKind.Alarm) {
                        ui.update { it.copy(minimized = it.minimized + scene.primary.key, expandedKey = null) }
                    } else {
                        collapse()
                    }
                }
                is IslandScene.Alert -> IslandHub.dismissAlert()
                is IslandScene.Gemini -> onGeminiDismissed()
                is IslandScene.TurnOff -> collapse()
                IslandScene.Idle -> service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_DISMISS_NOTIFICATION_SHADE)
                else -> Unit
            }
        }

        override fun onSwipeDown(scene: IslandScene) {
            when (scene) {
                is IslandScene.Compact -> expand(scene.primary)
                // The empty island covers the middle of the status bar, so it passes this one on.
                IslandScene.Idle -> service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_NOTIFICATIONS)
                else -> Unit
            }
        }

        override fun onInteraction() {
            openForSong = false
            scheduleAutoCollapse()
        }

        override fun onOpenedElsewhere() = collapse()

        override fun onAlertHandled() {
            Haptics.press(service)
            IslandHub.dismissAlert()
        }
    }

    fun attach() {
        if (attached) return
        owner.start()
        visualRoot.setViewTreeLifecycleOwner(owner)
        visualRoot.setViewTreeSavedStateRegistryOwner(owner)
        visualRoot.setViewTreeViewModelStoreOwner(owner)
        val compose = ComposeView(service).apply { setContent { OverlayRoot() } }
        visualRoot.addView(compose, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        visualRoot.setOnApplyWindowInsetsListener { _, insets ->
            onInsets(insets)
            insets
        }
        touchView.onOutsideTouch = { if (ui.value.expandedKey != null || ui.value.turnOff != null) collapse() }

        visualParams.height = visualHeightPx(metrics.value)
        wm.addView(visualRoot, visualParams)
        layoutTouchWindow(scene.value, metrics.value)
        wm.addView(touchView, touchParams)
        attached = true

        // The visual window only changes its height (anchored at the top) when the geometry
        // settings change – never during animations.
        scope.launch {
            metrics.collect { m ->
                val h = visualHeightPx(m)
                if (h != visualParams.height) {
                    visualParams.height = h
                    runCatching { wm.updateViewLayout(visualRoot, visualParams) }
                }
            }
        }
        scope.launch {
            combine(scene, metrics) { s, m -> s to m }.collect { (s, m) ->
                layoutTouchWindow(s, m)
                runCatching { wm.updateViewLayout(touchView, touchParams) }
            }
        }
        scope.launch { runEdgeLight() }
        scope.launch {
            var last = -1L
            IslandHub.alert.collect { entry ->
                if (entry != null && entry.id != last && scene.value !is IslandScene.Hidden && (entry.alert as? NotificationAlert)?.quiet != true) Haptics.alert(service, entry.alert)
                last = entry?.id ?: last
            }
        }
        scope.launch {
            IslandHub.gemini.collect { g ->
                // Gemini takes the stage: an open panel folds up for it.
                ui.update { f -> f.copy(gemini = g, expandedKey = if (g != null && f.gemini == null) null else f.expandedKey) }
            }
        }
        scope.launch {
            var known = IslandHub.activities.value.keys
            IslandHub.activities.collect { acts ->
                ui.update { f ->
                    f.copy(
                        expandedKey = f.expandedKey?.takeIf { it in acts },
                        snoozed = f.snoozed.intersect(acts.keys),
                        minimized = f.minimized.intersect(acts.keys),
                    )
                }
                // The street opens when the drive begins and again shortly before every turn.
                val nav = acts.values.firstNotNullOfOrNull { it as? NavigationActivity }
                val meters = nav?.meters
                if (nav != null && SettingsStore.current.navigationPopup && nav.enabledIn(SettingsStore.current)) {
                    // On foot – or while that is still open – nothing opens by itself.
                    val shows = nav.mode == TravelMode.Drive || nav.mode == TravelMode.Transit || nav.mode == TravelMode.Ride
                    val before = lastMeters
                    val turnsSoon = nav.mode == TravelMode.Drive && meters != null && before != null && before > TURN_SOON && meters <= TURN_SOON && (nav.turn ?: 1f) != 0f
                    val stops = nav.trip.stopsLeft
                    val exitSoon = nav.mode == TravelMode.Transit && stops == 1 && (lastStops ?: 1) > 1
                    if (shows && introduced.add(nav.key)) expand(nav, autoCollapseMs = 7_000)
                    else if (exitSoon) {
                        expand(nav, autoCollapseMs = 14_000, haptic = false)
                        Haptics.nextStop(service)
                    } else if (turnsSoon && ui.value.expandedKey == null) expand(nav, autoCollapseMs = 9_000)
                    lastStops = stops
                }
                (acts["media"] ?: acts["demo:media"])?.let { onSong(it as? MediaActivity ?: return@let, acts.values) }

                introduced.retainAll(acts.keys)
                lastMeters = meters

                // Turning the flashlight on opens the beam panel for a moment, then it settles.
                val torch = acts.values.firstOrNull { it is FlashlightActivity && it.key !in known }
                known = acts.keys
                if (torch != null && torch.enabledIn(SettingsStore.current) && SettingsStore.current.on(Detail.TorchOpens)) {
                    expand(torch, autoCollapseMs = 4_500)
                }
            }
        }
    }

    // ---- Light around the display -----------------------------------------------------------------
    // Lives in a window of its own that only exists while the light runs.
    private val edgeStyle = mutableStateOf<LightStyle?>(null)
    private val edgeDelay = mutableLongStateOf(0L)
    private var edgeWindow: FrameLayout? = null

    private suspend fun runEdgeLight() {
        if (Build.VERSION.SDK_INT < 33) return
        combine(scene, SettingsStore.state) { sc, s ->
            val style = if (s.edgeLight && s.on(sc.topic, Style.Edge)) lightFor(sc, s.lights && s.on(sc.topic, Style.Light), s.christmas && Season.isChristmas())?.takeIf { it.edge > 0f } else null
            val unlock = (sc as? IslandScene.Alert)?.entry?.alert as? UnlockAlert
            style to when {
                // The run around the display starts when the padlock springs open.
                unlock != null -> if (s.unlockLook == UnlockLook.Rings) 0L else if (unlock.direct) UNLOCK_PINCH_MS + 310L else 530L
                s.big(sc.topic) && (sc is IslandScene.Alert || sc is IslandScene.Expanded) -> HeroTiming.LAUNCH.toLong()
                else -> 0L
            }
        }.distinctUntilChangedBy { it.first?.key }.collectLatest { (style, wait) ->
            if (style == null) {
                if (edgeWindow == null) return@collectLatest
                edgeStyle.value = null
                delay(700)
                removeEdgeWindow()
                return@collectLatest
            }
            edgeDelay.longValue = wait
            edgeStyle.value = style
            addEdgeWindow()
            if (style.repeat == 0f) {
                delay((2_600 / SettingsStore.current.animationSpeed).toLong())
                removeEdgeWindow()
            }
        }
    }

    private fun addEdgeWindow() {
        if (edgeWindow != null || !attached) return
        val root = FrameLayout(service)
        root.setViewTreeLifecycleOwner(owner)
        root.setViewTreeSavedStateRegistryOwner(owner)
        root.setViewTreeViewModelStoreOwner(owner)
        val corner = display.getRoundedCorner(RoundedCorner.POSITION_TOP_LEFT)?.radius?.div(density()) ?: 0f
        val view = ComposeView(service).apply {
            setContent {
                val settings by SettingsStore.state.collectAsState()
                EdgeLight(edgeStyle.value, corner, Modifier.fillMaxSize(), edgeDelay.longValue, settings.animationSpeed)
            }
        }
        root.addView(view, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        val params = baseParams().apply {
            flags = VISUAL_FLAGS
            width = WindowManager.LayoutParams.MATCH_PARENT
            height = WindowManager.LayoutParams.MATCH_PARENT
            title = "Islet edge"
        }
        if (runCatching { wm.addView(root, params) }.isSuccess) edgeWindow = root
    }

    private fun removeEdgeWindow() {
        edgeWindow?.let { runCatching { wm.removeView(it) } }
        edgeWindow = null
        edgeStyle.value = null
    }

    fun detach() {
        scope.cancel()
        removeEdgeWindow()
        if (attached) {
            runCatching { wm.removeViewImmediate(touchView) }
            runCatching { wm.removeViewImmediate(visualRoot) }
        }
        attached = false
        owner.destroy()
    }

    fun onConfigurationChanged(config: Configuration) {
        device.value = DeviceInfo.from(service)
        ui.update { it.copy(turnOff = null, landscape = config.orientation == Configuration.ORIENTATION_LANDSCAPE) }
        if (attached) {
            layoutTouchWindow(scene.value, metrics.value)
            runCatching { wm.updateViewLayout(touchView, touchParams) }
        }
    }

    fun setLocked(locked: Boolean) = ui.update { it.copy(locked = locked) }

    /** A new song shows itself for a moment – unless something more important is going on. */
    private fun onSong(m: MediaActivity, all: Collection<LiveActivity>) {
        val fresh = tracks.isNew(m.title, m.playing, m.durationMs, m.positionNow(), SystemClock.elapsedRealtime())
        val s = SettingsStore.current
        if (!fresh || !s.songPopup || !m.enabledIn(s)) return
        val f = ui.value
        val away = f.locked || (f.landscape && s.hideInLandscape) || (f.fullscreen && s.hideInFullscreen) || m.key in f.snoozed
        val busy = IslandHub.alert.value != null || f.gemini != null ||
            all.any { it.kind == ActivityKind.IncomingCall || it.kind == ActivityKind.Call || it.kind == ActivityKind.Alarm }
        // In the player itself the song is on screen already.
        val inPlayer = m.packageName != null && m.packageName == frontPackage
        if (away || busy || inPlayer) return
        when (f.expandedKey) {
            null -> {
                expand(m, autoCollapseMs = s.songSeconds * 1_000L, haptic = false)
                openForSong = true
            }
            // Skipping through songs keeps it open. Someone who opened it by hand keeps their own time.
            m.key -> if (openForSong) scheduleAutoCollapse(s.songSeconds * 1_000L)
            else -> Unit
        }
    }

    private fun openMs() = SettingsStore.current.openSeconds * 1_000L

    /** [haptic] is off for taps: touching the island already gave its light click. */
    fun expand(a: LiveActivity, autoCollapseMs: Long = openMs(), haptic: Boolean = true) {
        openForSong = false
        if (haptic) Haptics.heavy(service)
        ui.update { it.copy(expandedKey = a.key, minimized = it.minimized - a.key) }
        scheduleAutoCollapse(autoCollapseMs)
    }

    fun collapse() {
        autoCollapseJob?.cancel()
        openForSong = false
        ui.update { it.copy(expandedKey = null, turnOff = null) }
    }

    /** Calls and alarms can't be turned off by accident, and what belongs to the phone itself has a switch of its own. */
    private fun askTurnOff(a: LiveActivity) {
        if (a is MediaActivity || a is NavigationActivity || a is LiveUpdateActivity || a is TimerActivity || a is TransferActivity) a.packageName?.let(::askTurnOff)
    }

    private fun askTurnOff(packageName: String) {
        if (packageName == service.packageName) return
        Haptics.heavy(service)
        ui.update { it.copy(turnOff = AppChoice(packageName, AppInfo.label(service, packageName), AppInfo.icon(service, packageName))) }
        scheduleAutoCollapse()
    }

    /** 0 = stays open until it is closed by hand. */
    private fun scheduleAutoCollapse(ms: Long = openMs()) {
        autoCollapseJob?.cancel()
        if (ms <= 0) return
        autoCollapseJob = scope.launch {
            delay(ms)
            collapse()
        }
    }

    private fun onInsets(insets: WindowInsets) {
        val visible = insets.isVisible(WindowInsets.Type.statusBars())
        if (visible) statusBarSeen = true
        // Only trust "hidden" once the status bar has been reported visible at least once.
        ui.update { it.copy(fullscreen = statusBarSeen && !visible) }
    }

    private fun density() = service.resources.displayMetrics.density

    private fun screenWidthPx(): Int {
        val dm = DisplayMetrics()
        @Suppress("DEPRECATION")
        display.getRealMetrics(dm)
        return dm.widthPixels
    }

    private fun visualHeightPx(m: IslandMetrics): Int =
        ceil((m.top + IslandLayout.maxHeight(m) * 1.1f + 24f) * density()).toInt()

    private fun layoutTouchWindow(scene: IslandScene, m: IslandMetrics) {
        val d = density()
        val screenW = screenWidthPx()
        val (wDp, hDp) = IslandLayout.windowSize(scene, m)
        val w = ceil(wDp * d).toInt().coerceIn(1, screenW)
        val h = ceil(hDp * d).toInt().coerceAtLeast(1)
        val centerX = screenW / 2f + m.offsetX * d
        // The empty island takes its touches too. If they fell through, taps on it would reach the
        // status bar and a double tap would open the quick settings.
        val touchable = scene !is IslandScene.Hidden
        touchParams.x = (centerX - w / 2f).roundToInt()
        touchParams.y = (IslandLayout.windowTop(scene, m) * d).roundToInt()
        touchParams.width = w
        touchParams.height = h
        touchParams.flags = if (touchable) TOUCH_FLAGS else TOUCH_FLAGS or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
    }

    @Composable
    private fun OverlayRoot() {
        val s by scene.collectAsState()
        val m by metrics.collectAsState()
        val settings by SettingsStore.state.collectAsState()
        val privacy by IslandHub.privacy.collectAsState()
        val motion = remember(settings.animationSpeed, settings.bounce) { IslandMotion(settings.animationSpeed, settings.bounce) }
        Box(
            Modifier
                .fillMaxSize()
                .pointerInput(Unit) { detectTapGestures { if (ui.value.expandedKey != null) collapse() } }
        ) {
            IslandSurface(
                s, m, motion, Modifier.fillMaxSize(),
                applyHorizontalOffset = true, outline = settings.outline, holdForGemini = settings.holdForGemini,
                lights = settings.lights, privacy = if (settings.privacyDots) privacy else PrivacyState(), callbacks = callbacks,
            )
            ModelWarmUp(rememberFestive(s).objects)
        }
    }

    companion object {
        /** Metres before a turn at which the navigation opens by itself. */
        private const val TURN_SOON = 180f

        private const val VISUAL_FLAGS =
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED

        private const val TOUCH_FLAGS =
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH
    }
}

/**
 * Invisible view of the touch window. Re-dispatches every touch to the visual window in that
 * window's coordinates (derived from raw screen positions, so moving the touch window while a
 * finger is down is harmless).
 */
@SuppressLint("ViewConstructor")
class TouchProxyView(context: Context, private val target: View) : View(context) {
    var onOutsideTouch: (() -> Unit)? = null
    private val location = IntArray(2)

    init {
        setWillNotDraw(true)
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        if (ev.actionMasked == MotionEvent.ACTION_OUTSIDE) {
            onOutsideTouch?.invoke()
            return false
        }
        target.getLocationOnScreen(location)
        val copy = MotionEvent.obtain(ev)
        copy.offsetLocation(ev.rawX - ev.x - location[0], ev.rawY - ev.y - location[1])
        target.dispatchTouchEvent(copy)
        copy.recycle()
        return true
    }
}

/** Minimal lifecycle so Compose can live inside a window owned by a service. */
class OverlayLifecycleOwner : LifecycleOwner, SavedStateRegistryOwner, ViewModelStoreOwner {
    private val registry = LifecycleRegistry(this)
    private val savedState = SavedStateRegistryController.create(this)
    override val lifecycle: Lifecycle get() = registry
    override val savedStateRegistry: SavedStateRegistry get() = savedState.savedStateRegistry
    override val viewModelStore: ViewModelStore = ViewModelStore()

    fun start() {
        savedState.performAttach()
        savedState.performRestore(null)
        registry.currentState = Lifecycle.State.RESUMED
    }

    fun destroy() {
        registry.currentState = Lifecycle.State.DESTROYED
        viewModelStore.clear()
    }
}
