package app.islet.demo

import app.islet.core.ChargingActivity
import app.islet.core.ChargeState
import app.islet.data.SettingsStore
import java.util.Locale
import app.islet.core.Units
import app.islet.R
import app.islet.core.Texts
import app.islet.core.LineKind
import app.islet.core.StopAction
import app.islet.core.TravelMode
import app.islet.core.Trip
import app.islet.core.AudioOutput
import app.islet.core.OutputType
import app.islet.core.AirplaneAlert
import app.islet.core.NetworkAlert
import app.islet.core.PaymentAlert
import app.islet.core.HotspotActivity
import app.islet.core.TransferActivity
import app.islet.core.TransferDoneAlert
import app.islet.core.PrivacyState
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.media.AudioManager
import android.os.BatteryManager
import android.os.SystemClock
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import app.islet.core.ActionRole
import app.islet.core.AlertEntry
import app.islet.core.ArtColors
import app.islet.core.BluetoothAlert
import app.islet.core.BtDeviceType
import app.islet.core.CallActivity
import app.islet.core.ChargingAlert
import app.islet.core.FlashlightActivity
import app.islet.core.FocusAlert
import app.islet.core.IslandAction
import app.islet.core.GeminiState
import app.islet.core.IslandHub
import app.islet.core.IslandScene
import app.islet.core.LiveActivity
import app.islet.core.MediaActivity
import app.islet.core.MediaControls
import app.islet.core.NavigationActivity
import app.islet.core.NotificationAlert
import app.islet.core.RingerAlert
import app.islet.core.TimerActivity
import app.islet.core.UnlockAlert
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Sample content for the preview and the "try it" buttons. Artwork is generated, names are made up. */
object Demo {
    private data class Track(val title: String, val artist: String, val colors: IntArray, val durationMs: Long)

    private val tracks = listOf(
        Track("Afterglow Avenue", "Neon Harbor", intArrayOf(0xFFFF5F6D.toInt(), 0xFFFFC371.toInt(), 0xFF6A3093.toInt()), 214_000),
        Track("Paper Satellites", "Juno & the Tides", intArrayOf(0xFF00C6FF.toInt(), 0xFF0072FF.toInt(), 0xFF1D2671.toInt()), 187_000),
        Track("Slow Motion Summer", "Velvet Static", intArrayOf(0xFF56AB2F.toInt(), 0xFFA8E063.toInt(), 0xFF134E5E.toInt()), 243_000),
    )
    private val artCache = HashMap<Int, Pair<ImageBitmap, Int>>()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var trackIndex = 0
    private var cleanup: Job? = null

    fun art(index: Int): Pair<ImageBitmap, Int> = artCache.getOrPut(index) {
        val t = tracks[index % tracks.size]
        val size = 256
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.shader = LinearGradient(0f, 0f, size.toFloat(), size.toFloat(), t.colors[0], t.colors[2], Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, size.toFloat(), size.toFloat(), p)
        p.shader = RadialGradient(size * 0.68f, size * 0.32f, size * 0.55f, t.colors[1], 0x00000000, Shader.TileMode.CLAMP)
        c.drawCircle(size * 0.68f, size * 0.32f, size * 0.55f, p)
        p.shader = null
        p.color = 0x33FFFFFF
        c.drawCircle(size * 0.3f, size * 0.74f, size * 0.16f, p)
        bmp.asImageBitmap() to ArtColors.accent(bmp)
    }

    private object NoControls : MediaControls {
        override fun playPause() = Unit
        override fun next() = Unit
        override fun previous() = Unit
        override fun seekTo(positionMs: Long) = Unit
    }

    fun media(index: Int = 0, playing: Boolean = true, controls: MediaControls = NoControls, key: String = "demo:media"): MediaActivity {
        val t = tracks[index % tracks.size]
        val (bmp, accent) = art(index)
        return MediaActivity(
            key = key, packageName = null, title = t.title, artist = t.artist, art = bmp, accent = accent,
            playing = playing, durationMs = t.durationMs, positionMs = 58_000, positionAt = SystemClock.elapsedRealtime(),
            speed = 1f, canPrev = true, canNext = true, canSeek = true, controls = controls, open = null,
            palette = t.colors.toList(), output = AudioOutput(Texts.get(R.string.headphones), OutputType.Headphones), openOutput = {},
        )
    }

    fun timer(minutes: Int = 5, key: String = "demo:timer", actions: List<IslandAction> = emptyList()) = TimerActivity(
        key = key, packageName = null, label = Texts.get(R.string.timer), countDown = true, running = true,
        baseWallTime = System.currentTimeMillis() + minutes * 60_000L + 900, staticText = null, actions = actions, open = null,
    )

    fun call(incoming: Boolean, actions: List<IslandAction> = emptyList(), picture: Boolean = true) = CallActivity(
        key = "demo:call", packageName = null, caller = Texts.get(R.string.demo_caller), subtitle = if (incoming) Texts.get(R.string.demo_caller_detail) else Texts.get(R.string.demo_phone),
        avatar = if (picture) portrait else null, incoming = incoming, startedAt = if (incoming) null else System.currentTimeMillis(),
        actions = actions, open = null, palette = if (picture) listOf(0xFFFFB75E.toInt(), 0xFFED4F8B.toInt(), 0xFF6A5BE8.toInt()) else emptyList(),
    )

    private fun distance(meters: Int) = when {
        !Units.imperial -> Texts.get(R.string.unit_m, meters)
        Units.yards -> Texts.get(R.string.unit_yd, meters)
        meters >= 300 -> Texts.get(R.string.unit_mi, "%.1f".format(Locale.getDefault(), meters / 1609.344f))
        else -> Texts.get(R.string.unit_ft, meters * 3 / 50 * 50)
    }

    fun navigation(meters: Int = 350) = NavigationActivity(
        key = "demo:nav", packageName = null, primary = distance(meters), secondary = Texts.get(R.string.demo_turn_right),
        maneuver = null, appIcon = null, open = null, trip = Trip(TravelMode.Drive, arrival = Texts.clock(14, 32), minutes = 12, meters = 5400f),
    )

    fun walk(meters: Int = 80) = NavigationActivity(
        key = "demo:nav", packageName = null, primary = distance(meters), secondary = Texts.get(R.string.demo_turn_left),
        maneuver = null, appIcon = null, open = null, trip = Trip(TravelMode.Walk, arrival = Texts.clock(14, 41), minutes = 9, meters = 720f),
    )

    fun transit(stopsLeft: Int?, departsIn: Int? = null) = NavigationActivity(
        key = "demo:nav", packageName = null, primary = Texts.get(R.string.demo_stop_to), secondary = Texts.get(R.string.demo_line), maneuver = null, appIcon = null, open = null,
        trip = Trip(
            TravelMode.Transit, line = Texts.get(R.string.demo_line), kind = LineKind.Subway, direction = Texts.get(R.string.demo_direction), stop = if (stopsLeft == null) Texts.get(R.string.demo_stop_from) else Texts.get(R.string.demo_stop_to),
            action = if (stopsLeft == null) StopAction.Board else StopAction.Exit, stopsLeft = stopsLeft, departure = Texts.clock(14, 5), departsIn = departsIn, platform = "2",
            delay = if (stopsLeft == null) 2 else null, minutes = 18, arrival = Texts.clock(14, 26),
        ),
    )

    fun train() = NavigationActivity(
        key = "demo:nav", packageName = null, primary = "ICE 577", secondary = "München Hbf", maneuver = null, appIcon = null, open = null,
        trip = Trip(
            TravelMode.Transit, line = "ICE 577", kind = LineKind.LongDistance, direction = "München Hbf", stop = "Nürnberg Hbf", action = StopAction.Transfer,
            stopsLeft = 2, departure = "16:31", platform = "8", delay = 6, minutes = 74, arrival = "17:52",
        ),
    )

    fun ride(minutes: Int = 4) = NavigationActivity(
        key = "demo:nav", packageName = null, primary = Texts.get(R.string.demo_driver), secondary = Texts.get(R.string.demo_car), maneuver = null, appIcon = null, open = null,
        trip = Trip(TravelMode.Ride, departsIn = minutes, plate = Texts.get(R.string.demo_plate), progress = 1f - minutes / 7f),
    )

    // ---- Scenes for the in-app preview ------------------------------------------------------

    fun previewScenes(): List<Pair<IslandScene, Long>> {
        var id = -100L
        fun alert(a: app.islet.core.IslandAlert) = IslandScene.Alert(AlertEntry(a, id--))
        val m = media(0)
        val t = timer(4)
        return listOf(
            IslandScene.Idle to 1700L,
            IslandScene.Compact(m, emptyList()) to 2400L,
            IslandScene.Expanded(m) to 3200L,
            IslandScene.Compact(m, emptyList()) to 900L,
            IslandScene.Compact(t, listOf(m)) to 2600L,
            IslandScene.Gemini(listening = true) to 4600L,
            IslandScene.Idle to 1300L,
            alert(ChargingAlert(82, wireless = true)) to 3800L,
            alert(RingerAlert(AudioManager.RINGER_MODE_SILENT)) to 2900L,
            alert(BluetoothAlert("p", Texts.get(R.string.headphones), BtDeviceType.Headphones, 76)) to 3600L,
            alert(PaymentAlert(Texts.get(R.string.demo_amount), Texts.get(R.string.demo_shop))) to 3800L,
            IslandScene.Expanded(call(incoming = true)) to 2800L,
            IslandScene.Expanded(transit(3)) to 3800L,
            IslandScene.Compact(navigation(), emptyList()) to 1800L,
            alert(message()) to 4200L,
            alert(UnlockAlert()) to 1700L,
        )
    }

    // ---- Real overlay demos (buttons in the app) ---------------------------------------------

    private fun autoClear() {
        cleanup?.cancel()
        cleanup = scope.launch {
            delay(45_000)
            clear()
        }
    }

    fun clear() {
        IslandHub.removeWhere { it.startsWith("demo:") }
    }

    fun showMedia() {
        val controls = object : MediaControls {
            override fun playPause() {
                val cur = IslandHub["demo:media"] as? MediaActivity ?: return
                IslandHub.put(cur.copy(playing = !cur.playing, positionMs = cur.positionNow(), positionAt = SystemClock.elapsedRealtime()))
            }
            override fun next() = switch(1)
            override fun previous() = switch(-1)
            override fun seekTo(positionMs: Long) {
                val cur = IslandHub["demo:media"] as? MediaActivity ?: return
                IslandHub.put(cur.copy(positionMs = positionMs, positionAt = SystemClock.elapsedRealtime()))
            }
            private fun switch(d: Int) {
                trackIndex = (trackIndex + d + tracks.size) % tracks.size
                IslandHub.put(media(trackIndex, controls = this))
            }
        }
        IslandHub.put(media(trackIndex, controls = controls))
        autoClear()
    }

    fun showTimer() {
        lateinit var toggle: IslandAction
        val stop = IslandAction(Texts.get(R.string.stop), ActionRole.Stop) { IslandHub.remove("demo:timer") }
        toggle = IslandAction(Texts.get(R.string.pause), ActionRole.Pause) {
            val cur = IslandHub["demo:timer"] as? TimerActivity ?: return@IslandAction
            if (cur.running) {
                val resume = IslandAction(Texts.get(R.string.resume), ActionRole.Resume) {
                    val c = IslandHub["demo:timer"] as? TimerActivity ?: return@IslandAction
                    val remaining = c.staticText?.let { parseClock(it) } ?: 60_000L
                    IslandHub.put(c.copy(running = true, baseWallTime = System.currentTimeMillis() + remaining, staticText = null, actions = listOf(toggle, stop)))
                }
                IslandHub.put(cur.copy(running = false, staticText = cur.display(), actions = listOf(resume, stop)))
            }
        }
        IslandHub.put(timer(5, actions = listOf(toggle, stop)))
        autoClear()
    }

    fun showStopwatch() {
        lateinit var pause: IslandAction
        val lap = IslandAction(Texts.get(R.string.lap), ActionRole.Lap) {}
        val reset = IslandAction(Texts.get(R.string.reset), ActionRole.Stop) { IslandHub.remove("demo:stopwatch") }
        pause = IslandAction("Pausieren", ActionRole.Pause) {
            val cur = IslandHub["demo:stopwatch"] as? TimerActivity ?: return@IslandAction
            val elapsed = System.currentTimeMillis() - cur.baseWallTime
            val resume = IslandAction(Texts.get(R.string.resume), ActionRole.Resume) {
                val c = IslandHub["demo:stopwatch"] as? TimerActivity ?: return@IslandAction
                IslandHub.put(c.copy(running = true, baseWallTime = System.currentTimeMillis() - elapsed, staticText = null, actions = listOf(pause, lap)))
            }
            IslandHub.put(cur.copy(running = false, staticText = app.islet.core.formatElapsed(elapsed), actions = listOf(resume, reset)))
        }
        IslandHub.put(
            TimerActivity(
                key = "demo:stopwatch", packageName = null, label = Texts.get(R.string.stopwatch), countDown = false, running = true,
                baseWallTime = System.currentTimeMillis(), staticText = null, actions = listOf(pause, lap), open = null,
            )
        )
        autoClear()
    }

    fun showIncomingCall() {
        val decline = IslandAction(Texts.get(R.string.decline), ActionRole.Decline) { IslandHub.remove("demo:call") }
        val answer = IslandAction(Texts.get(R.string.answer), ActionRole.Answer) {
            val hangUp = IslandAction(Texts.get(R.string.hang_up), ActionRole.HangUp) { IslandHub.remove("demo:call") }
            IslandHub.put(call(incoming = false, actions = listOf(hangUp)))
        }
        IslandHub.put(call(incoming = true, actions = listOf(decline, answer)))
        autoClear()
    }

    private var drive: Job? = null

    private fun journey(steps: suspend CoroutineScope.() -> Unit) {
        drive?.cancel()
        IslandHub.speed.value = null
        IslandHub.remove("demo:nav")
        drive = scope.launch {
            delay(120)
            steps()
            IslandHub.speed.value = null
            IslandHub.remove("demo:nav")
        }
    }

    private fun gone() = IslandHub["demo:nav"] == null

    /** A short drive: towards the turn, braking, around the corner. */
    fun showNavigation() = journey {
        var meters = 420f
        var speed = 11f
        while (meters > 0f) {
            speed = (speed + if (meters > 170f) 0.55f else -0.75f).coerceIn(5.5f, 15.5f)
            IslandHub.speed.value = speed
            IslandHub.put(navigation((meters / 10).toInt() * 10))
            delay(500)
            meters -= speed * 1.15f
            if (gone()) return@journey
        }
        delay(1_200)
    }

    fun showWalk() = journey {
        for (m in 80 downTo 10 step 10) {
            IslandHub.put(walk(m))
            delay(2_200)
            if (gone()) return@journey
        }
    }

    /** Waiting on the platform, riding, "get off at the next stop". */
    fun showTransit() = journey {
        for (m in 3 downTo 1) {
            IslandHub.put(transit(null, departsIn = m))
            delay(1_900)
            if (gone()) return@journey
        }
        for (s in 5 downTo 1) {
            IslandHub.put(transit(s))
            delay(if (s == 1) 6_000 else 2_100)
            if (gone()) return@journey
        }
    }

    fun showRide() = journey {
        for (m in 6 downTo 1) {
            IslandHub.put(ride(m))
            delay(2_400)
            if (gone()) return@journey
        }
    }

    fun showTwo() {
        showMedia()
        showTimer()
    }

    fun showFlashlight() {
        var level = 3
        fun publish() {
            IslandHub.put(FlashlightActivity(level, 5, setLevel = { l -> level = l; publish() }, turnOff = { IslandHub.remove("demo:torch") }, key = "demo:torch"))
        }
        publish()
        autoClear()
    }

    fun showCharging(context: Context, wireless: Boolean) {
        val level = context.getSystemService(BatteryManager::class.java).getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
        IslandHub.showAlert(ChargingAlert(level.coerceIn(0, 100), wireless = wireless))
        // The small island follows if it is switched on and the phone isn't charging for real.
        if (SettingsStore.current.chargingIsland && IslandHub["charge"] == null) {
            IslandHub.put(charging(wireless, level.coerceIn(0, 100)))
            autoClear()
        }
    }

    fun charging(wireless: Boolean = false, level: Int = 64) = ChargingActivity(
        level = level, wireless = wireless, state = ChargeState.Charging, watts = if (wireless) 12 else 23, celsius = 31, minutes = 38,
        fullAt = System.currentTimeMillis() + 38 * 60_000L, openSettings = null, key = "demo:charge",
    )

    fun showLowBattery() = IslandHub.showAlert(ChargingAlert(18, low = true))

    private var airplane = false
    fun showAirplane() {
        airplane = !airplane
        IslandHub.showAlert(AirplaneAlert(airplane))
    }

    private var online = true
    fun showNetwork() {
        online = !online
        IslandHub.showAlert(NetworkAlert(online))
    }

    fun showPayment() = IslandHub.showAlert(PaymentAlert(Texts.get(R.string.demo_amount), Texts.get(R.string.demo_shop)))

    fun showHotspot() {
        IslandHub.put(HotspotActivity(open = null, key = "demo:hotspot"))
        autoClear()
    }

    fun transfer(progress: Float) = TransferActivity(
        key = "demo:transfer", packageName = null, title = Texts.get(R.string.demo_file), text = Texts.get(R.string.demo_file_from), progress = progress,
        incoming = true, actions = listOf(IslandAction(Texts.get(R.string.cancel), ActionRole.Decline) { IslandHub.remove("demo:transfer") }), open = null,
    )

    fun showTransfer() {
        scope.launch {
            for (i in 0..50) {
                if (i > 0 && IslandHub["demo:transfer"] == null) return@launch
                IslandHub.put(transfer(i / 50f))
                delay(110)
            }
            IslandHub.remove("demo:transfer")
            IslandHub.showAlert(TransferDoneAlert(Texts.get(R.string.demo_file), incoming = true))
        }
    }

    fun showPrivacy() {
        scope.launch {
            IslandHub.privacy.value = PrivacyState(microphone = true)
            delay(1_600)
            IslandHub.privacy.value = PrivacyState(microphone = true, camera = true)
            delay(2_600)
            IslandHub.privacy.value = PrivacyState()
        }
    }

    private var silent = false
    fun showSilent() {
        silent = !silent
        IslandHub.showAlert(RingerAlert(if (silent) AudioManager.RINGER_MODE_SILENT else AudioManager.RINGER_MODE_NORMAL))
    }

    private var focus = false
    fun showFocus() {
        focus = !focus
        IslandHub.showAlert(FocusAlert(focus))
    }

    fun showBluetooth() = IslandHub.showAlert(BluetoothAlert("demo", Texts.get(R.string.headphones), BtDeviceType.Headphones, 76))

    /** Scan for a moment, then "recognised" – the same sequence as a real face unlock. */
    fun showUnlock() {
        IslandHub.showAlert(UnlockAlert(app.islet.core.UnlockStage.Scanning))
        scope.launch {
            delay(1_500)
            IslandHub.replaceAlertInPlace(UnlockAlert(app.islet.core.UnlockStage.Success))
        }
    }

    private var geminiJob: Job? = null

    /** Ignition, listening, thinking, out – without opening Gemini. */
    fun showGemini() {
        geminiJob?.cancel()
        geminiJob = scope.launch {
            IslandHub.gemini.value = GeminiState(listening = false)
            // Stop early if the island was tapped away in the meantime.
            for ((wait, listening) in listOf(700L to true, 4_200L to false)) {
                delay(wait)
                if (IslandHub.gemini.value == null) return@launch
                IslandHub.gemini.value = GeminiState(listening)
            }
            delay(2_200)
            IslandHub.gemini.value = null
        }
    }

    /** A sender with a picture, drawn here so the demo needs no contacts. */
    private val portrait: ImageBitmap by lazy {
        val s = 256f
        val bmp = Bitmap.createBitmap(256, 256, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.shader = LinearGradient(0f, 0f, s, s, 0xFFFFB75E.toInt(), 0xFFED4F8B.toInt(), Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, s, s, p)
        p.shader = null
        p.color = 0xFF3A2340.toInt()
        c.drawCircle(s * 0.5f, s * 0.40f, s * 0.235f, p)
        c.drawRoundRect(s * 0.27f, s * 0.38f, s * 0.73f, s * 0.70f, 60f, 60f, p)
        p.color = 0xFF6A5BE8.toInt()
        c.drawOval(s * 0.14f, s * 0.70f, s * 0.86f, s * 1.35f, p)
        p.color = 0xFFF6C9A8.toInt()
        c.drawRoundRect(s * 0.43f, s * 0.56f, s * 0.57f, s * 0.78f, 20f, 20f, p)
        c.drawOval(s * 0.335f, s * 0.24f, s * 0.665f, s * 0.655f, p)
        p.color = 0xFF3A2340.toInt()
        c.drawArc(s * 0.325f, s * 0.20f, s * 0.675f, s * 0.50f, 180f, 180f, true, p)
        bmp.asImageBitmap()
    }

    fun message(withPicture: Boolean = true, answers: Boolean = true) = NotificationAlert(
        key = "demo", packageName = null, appName = Texts.get(R.string.demo_messages), title = Texts.get(R.string.demo_caller),
        text = Texts.get(R.string.demo_message), icon = if (withPicture) portrait else null, appIcon = art(1).first, open = null,
        accent = 0xFFFF7FA5.toInt(), actions = if (answers) listOf(IslandAction(Texts.get(R.string.demo_mark_read), ActionRole.Generic) {}) else emptyList(),
    )

    fun showNotification() = IslandHub.showAlert(message())

    private fun parseClock(s: String): Long? {
        val parts = s.split(":").mapNotNull { it.toLongOrNull() }
        if (parts.isEmpty()) return null
        return parts.fold(0L) { acc, v -> acc * 60 + v } * 1000
    }

    fun isDemo(a: LiveActivity) = a.key.startsWith("demo:")
}
