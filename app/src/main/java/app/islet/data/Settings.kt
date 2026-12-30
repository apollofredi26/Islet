package app.islet.data

import android.content.Context
import android.content.SharedPreferences
import app.islet.core.Choices
import app.islet.core.Style
import app.islet.core.Topic
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Classic = the wider island used before the 18 Pro, Slim = the narrower 18 Pro / Pro Max island. */
enum class IslandStyle { Classic, Slim }

enum class TapAction { OpenApp, Expand }

/** What stands left and right of the camera while the island is empty. */
enum class RestInfo {
    None, Time, Battery, Internet;

    /** Width (dp) it needs: the time with four digits, the battery with the bolt next to it. */
    val room: Float get() = when (this) { None -> 0f; Time -> 50f; Battery -> 46f; Internet -> 20f }
}

/** Hologram = scanned head and padlock, Rings = the rings with the check mark. */
enum class UnlockLook { Hologram, Rings }

data class IslandSettings(
    val enabled: Boolean = true,
    val style: IslandStyle = IslandStyle.Classic,
    val autoAlign: Boolean = true,
    val widthDelta: Float = 0f,
    val heightDelta: Float = 0f,
    val offsetX: Float = 0f,
    val offsetY: Float = 0f,
    /** Size of the empty island: 0 = as small as the camera, 1 = like the others, 2 = as wide as with something in it. */
    val restSize: Float = 1f,
    val restLeft: RestInfo = RestInfo.None,
    val restRight: RestInfo = RestInfo.None,
    /** Extra distance (dp) between the camera hole and the content of tall layouts. */
    val contentNudge: Float = 0f,
    /** Brightness of the grey hairline around the island (0 = off). Only noticeable on dark backgrounds. */
    val outline: Float = 0.5f,
    val animationSpeed: Float = 1f,
    val bounce: Float = 0.5f,
    val haptics: Boolean = true,
    val tapAction: TapAction = TapAction.OpenApp,
    val pausedMediaTimeout: Int = 30,
    /** Seconds after which a panel opened by hand closes by itself, 0 = stays open. */
    val openSeconds: Int = 9,
    /** Opens the player for a moment when the next song starts. */
    val songPopup: Boolean = false,
    val songSeconds: Int = 4,
    /** Small island with the battery level for as long as the phone charges. */
    val chargingIsland: Boolean = false,
    /** Newest "What's new" page that has been read. */
    val newsSeen: Int = 0,
    /** Asks every few weeks, inside the app, to look for a new version. */
    val updateReminder: Boolean = true,
    /** Wall clock time of the last look for updates, or of the update itself. */
    val updateLookedAt: Long = 0L,
    /** Version that was running then. */
    val updateVersion: Int = 0,
    /** Looks for new versions by itself. The only thing Islet ever uses the internet for, so it is off until someone wants it. */
    val autoUpdate: Boolean = false,
    /** Wall clock time of the last search. */
    val updateSearchedAt: Long = 0L,
    /** Version that is not offered any more. */
    val updateSkipped: String = "",
    /** Wall clock time until which nothing is offered. */
    val updateLaterUntil: Long = 0L,
    /** Version the island or the app has already pointed out. */
    val updateMentioned: String = "",
    val showIdle: Boolean = true,
    val hideInLandscape: Boolean = true,
    val hideInFullscreen: Boolean = true,
    val showOnLockscreen: Boolean = true,
    /** The empty island is there while the phone is locked. Off: it waits in the camera, where face unlock draws its ring. */
    val restLocked: Boolean = true,
    // Live activities
    val media: Boolean = true,
    /** The music makes room while its own app is on screen. */
    val mediaAway: Boolean = false,
    val timers: Boolean = true,
    val calls: Boolean = true,
    val navigation: Boolean = true,
    /** Speed in the navigation panel; needs the location permission. */
    val speed: Boolean = true,
    /** Opens the navigation at the start and before every turn. */
    val navigationPopup: Boolean = true,
    val liveUpdates: Boolean = true,
    val flashlight: Boolean = true,
    val screenRecording: Boolean = true,
    val transfers: Boolean = true,
    val hotspot: Boolean = true,
    /** Orange / green dot while an app uses the microphone or camera. */
    val privacyDots: Boolean = true,
    /** Light up while Gemini is open. */
    val gemini: Boolean = true,
    /** Resting a finger on the empty island opens the assistant. */
    val holdForGemini: Boolean = true,
    // Short alerts
    val charging: Boolean = true,
    val lowBattery: Boolean = true,
    val ringer: Boolean = true,
    val focus: Boolean = true,
    val bluetooth: Boolean = true,
    val airplane: Boolean = true,
    val network: Boolean = true,
    val payments: Boolean = true,
    /** Light around the island for everything except Gemini, which has its own switch. */
    val lights: Boolean = true,
    /** Big moments also run around the edge of the display. */
    val edgeLight: Boolean = true,
    /** Sleigh, candle, present and hats around Christmas. Ends by itself, see [app.islet.core.Season]. */
    val christmas: Boolean = true,
    /** Snow and a string of lights on the island itself. */
    val christmasDecor: Boolean = true,
    /** Alerts as a stage with 3D objects (true) or as a slim pill. */
    val bigAlerts: Boolean = true,
    val unlock: Boolean = true,
    val unlockLook: UnlockLook = UnlockLook.Hologram,
    /** Show the scan animation as soon as the locked screen wakes up (face unlock). */
    val faceScan: Boolean = true,
    val notifications: Boolean = false,
    /** Apps that never show up in the island. */
    val offApps: Set<String> = emptySet(),
    /** Apps that have been in the island, the latest first. Only to find them again in the list of apps. */
    val seenApps: List<String> = emptyList(),
    /** Seconds a notification stays, 0 = until it is swiped away. */
    val noteSeconds: Int = NOTE_SECONDS,
    /** Every single part and look that was turned off, see [app.islet.core.Detail] and [app.islet.core.Style]. */
    override val off: Set<String> = emptySet(),
) : Choices {
    /** Large with a 3D object, or slim and plain. */
    fun big(topic: Topic?) = bigAlerts && on(topic, Style.Big)

    fun isOff(packageName: String?) = packageName != null && packageName in offApps

    companion object {
        const val SEEN_MOST = 12
        const val NOTE_SECONDS = 5
    }
}

object SettingsStore {
    private var prefs: SharedPreferences? = null
    private val _state = MutableStateFlow(IslandSettings())
    val state: StateFlow<IslandSettings> = _state.asStateFlow()
    val current: IslandSettings get() = _state.value

    fun init(context: Context) {
        if (prefs != null) return
        val p = context.applicationContext.getSharedPreferences("islet_settings", Context.MODE_PRIVATE)
        prefs = p
        _state.value = read(p)
    }

    fun update(block: (IslandSettings) -> IslandSettings) {
        val next = block(_state.value)
        if (next == _state.value) return
        _state.value = next
        prefs?.edit()?.let { write(it, next); it.apply() }
    }

    /** Remembers an app that was in the island. [IslandSettings.seenApps] only changes for a new one, so this costs nothing. */
    fun seen(packageName: String?) {
        if (packageName == null || packageName in PHONE_ITSELF || packageName in current.seenApps) return
        update { it.copy(seenApps = (listOf(packageName) + it.seenApps).take(IslandSettings.SEEN_MOST)) }
    }

    /** What they show belongs to the phone and has a switch of its own. */
    private val PHONE_ITSELF = setOf("android", "app.islet", "com.android.systemui", "com.google.android.gms", "com.android.bluetooth", "com.google.android.bluetooth")

    fun resetGeometry() = update {
        it.copy(widthDelta = 0f, heightDelta = 0f, restSize = 1f, offsetX = 0f, offsetY = 0f, contentNudge = 0f, autoAlign = true)
    }

    private fun read(p: SharedPreferences): IslandSettings {
        val d = IslandSettings()
        fun b(k: String, def: Boolean) = p.getBoolean(k, def)
        fun f(k: String, def: Float) = p.getFloat(k, def)
        fun info(k: String) = runCatching { RestInfo.valueOf(p.getString(k, null) ?: "") }.getOrDefault(RestInfo.None)
        return IslandSettings(
            enabled = b("enabled", d.enabled),
            style = runCatching { IslandStyle.valueOf(p.getString("style", null) ?: d.style.name) }.getOrDefault(d.style),
            autoAlign = b("autoAlign", d.autoAlign),
            widthDelta = f("widthDelta", d.widthDelta),
            heightDelta = f("heightDelta", d.heightDelta),
            offsetX = f("offsetX", d.offsetX),
            offsetY = f("offsetY", d.offsetY),
            restSize = f("restSize", d.restSize),
            restLeft = info("restLeft"),
            restRight = info("restRight"),
            contentNudge = f("contentNudge", d.contentNudge),
            outline = f("outline", d.outline),
            animationSpeed = f("animationSpeed", d.animationSpeed),
            bounce = f("bounce", d.bounce),
            haptics = b("haptics", d.haptics),
            tapAction = runCatching { TapAction.valueOf(p.getString("tapAction", null) ?: d.tapAction.name) }.getOrDefault(d.tapAction),
            pausedMediaTimeout = p.getInt("pausedMediaTimeout", d.pausedMediaTimeout),
            openSeconds = p.getInt("openSeconds", d.openSeconds),
            songPopup = b("songPopup", d.songPopup),
            songSeconds = p.getInt("songSeconds", d.songSeconds),
            chargingIsland = b("chargingIsland", d.chargingIsland),
            newsSeen = p.getInt("newsSeen", d.newsSeen),
            updateReminder = b("updateReminder", d.updateReminder),
            updateLookedAt = p.getLong("updateLookedAt", d.updateLookedAt),
            updateVersion = p.getInt("updateVersion", d.updateVersion),
            autoUpdate = b("autoUpdate", d.autoUpdate),
            updateSearchedAt = p.getLong("updateSearchedAt", d.updateSearchedAt),
            updateSkipped = p.getString("updateSkipped", null) ?: d.updateSkipped,
            updateLaterUntil = p.getLong("updateLaterUntil", d.updateLaterUntil),
            updateMentioned = p.getString("updateMentioned", null) ?: d.updateMentioned,
            showIdle = b("showIdle", d.showIdle),
            hideInLandscape = b("hideInLandscape", d.hideInLandscape),
            hideInFullscreen = b("hideInFullscreen", d.hideInFullscreen),
            showOnLockscreen = b("showOnLockscreen", d.showOnLockscreen),
            restLocked = b("restLocked", d.restLocked),
            media = b("media", d.media),
            mediaAway = b("mediaAway", d.mediaAway),
            timers = b("timers", d.timers),
            calls = b("calls", d.calls),
            navigation = b("navigation", d.navigation),
            speed = b("speed", d.speed),
            navigationPopup = b("navigationPopup", d.navigationPopup),
            liveUpdates = b("liveUpdates", d.liveUpdates),
            flashlight = b("flashlight", d.flashlight),
            screenRecording = b("screenRecording", d.screenRecording),
            transfers = b("transfers", d.transfers),
            hotspot = b("hotspot", d.hotspot),
            privacyDots = b("privacyDots", d.privacyDots),
            gemini = b("gemini", d.gemini),
            holdForGemini = b("holdForGemini", d.holdForGemini),
            charging = b("charging", d.charging),
            lowBattery = b("lowBattery", d.lowBattery),
            ringer = b("ringer", d.ringer),
            focus = b("focus", d.focus),
            bluetooth = b("bluetooth", d.bluetooth),
            airplane = b("airplane", d.airplane),
            network = b("network", d.network),
            payments = b("payments", d.payments),
            lights = b("lights", d.lights),
            edgeLight = b("edgeLight", d.edgeLight),
            christmas = b("christmas", d.christmas),
            christmasDecor = b("christmasDecor", d.christmasDecor),
            bigAlerts = b("bigAlerts", d.bigAlerts),
            unlock = b("unlock", d.unlock),
            unlockLook = runCatching { UnlockLook.valueOf(p.getString("unlockLook", null) ?: d.unlockLook.name) }.getOrDefault(d.unlockLook),
            faceScan = b("faceScan", d.faceScan),
            notifications = b("notifications", d.notifications),
            offApps = p.getStringSet("offApps", null)?.toSet() ?: d.offApps,
            noteSeconds = p.getInt("noteSeconds", d.noteSeconds),
            off = p.getStringSet("off", null)?.toSet() ?: d.off,
            seenApps = p.getString("seenApps", null)?.split('\n')?.filter(String::isNotEmpty) ?: d.seenApps,
        )
    }

    private fun write(e: SharedPreferences.Editor, s: IslandSettings) {
        e.putBoolean("enabled", s.enabled)
        e.putString("style", s.style.name)
        e.putBoolean("autoAlign", s.autoAlign)
        e.putFloat("widthDelta", s.widthDelta)
        e.putFloat("heightDelta", s.heightDelta)
        e.putFloat("offsetX", s.offsetX)
        e.putFloat("offsetY", s.offsetY)
        e.putFloat("restSize", s.restSize)
        e.putString("restLeft", s.restLeft.name)
        e.putString("restRight", s.restRight.name)
        e.putFloat("contentNudge", s.contentNudge)
        e.putFloat("outline", s.outline)
        e.putFloat("animationSpeed", s.animationSpeed)
        e.putFloat("bounce", s.bounce)
        e.putBoolean("haptics", s.haptics)
        e.putString("tapAction", s.tapAction.name)
        e.putInt("pausedMediaTimeout", s.pausedMediaTimeout)
        e.putInt("openSeconds", s.openSeconds)
        e.putBoolean("songPopup", s.songPopup)
        e.putInt("songSeconds", s.songSeconds)
        e.putBoolean("chargingIsland", s.chargingIsland)
        e.putInt("newsSeen", s.newsSeen)
        e.putBoolean("updateReminder", s.updateReminder)
        e.putLong("updateLookedAt", s.updateLookedAt)
        e.putInt("updateVersion", s.updateVersion)
        e.putBoolean("autoUpdate", s.autoUpdate)
        e.putLong("updateSearchedAt", s.updateSearchedAt)
        e.putString("updateSkipped", s.updateSkipped)
        e.putLong("updateLaterUntil", s.updateLaterUntil)
        e.putString("updateMentioned", s.updateMentioned)
        e.putBoolean("showIdle", s.showIdle)
        e.putBoolean("hideInLandscape", s.hideInLandscape)
        e.putBoolean("hideInFullscreen", s.hideInFullscreen)
        e.putBoolean("showOnLockscreen", s.showOnLockscreen)
        e.putBoolean("restLocked", s.restLocked)
        e.putBoolean("media", s.media)
        e.putBoolean("mediaAway", s.mediaAway)
        e.putBoolean("timers", s.timers)
        e.putBoolean("calls", s.calls)
        e.putBoolean("navigation", s.navigation)
        e.putBoolean("speed", s.speed)
        e.putBoolean("navigationPopup", s.navigationPopup)
        e.putBoolean("liveUpdates", s.liveUpdates)
        e.putBoolean("flashlight", s.flashlight)
        e.putBoolean("screenRecording", s.screenRecording)
        e.putBoolean("transfers", s.transfers)
        e.putBoolean("hotspot", s.hotspot)
        e.putBoolean("privacyDots", s.privacyDots)
        e.putBoolean("gemini", s.gemini)
        e.putBoolean("holdForGemini", s.holdForGemini)
        e.putBoolean("charging", s.charging)
        e.putBoolean("lowBattery", s.lowBattery)
        e.putBoolean("ringer", s.ringer)
        e.putBoolean("focus", s.focus)
        e.putBoolean("bluetooth", s.bluetooth)
        e.putBoolean("airplane", s.airplane)
        e.putBoolean("network", s.network)
        e.putBoolean("payments", s.payments)
        e.putBoolean("lights", s.lights)
        e.putBoolean("edgeLight", s.edgeLight)
        e.putBoolean("christmas", s.christmas)
        e.putBoolean("christmasDecor", s.christmasDecor)
        e.putBoolean("bigAlerts", s.bigAlerts)
        e.putBoolean("unlock", s.unlock)
        e.putString("unlockLook", s.unlockLook.name)
        e.putBoolean("faceScan", s.faceScan)
        e.putBoolean("notifications", s.notifications)
        e.putStringSet("offApps", s.offApps)
        e.putInt("noteSeconds", s.noteSeconds)
        e.putStringSet("off", s.off)
        e.putString("seenApps", s.seenApps.joinToString("\n"))
    }
}
