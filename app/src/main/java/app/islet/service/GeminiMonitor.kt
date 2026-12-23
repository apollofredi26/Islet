package app.islet.service

import androidx.core.content.ContextCompat
import java.util.Locale
import app.islet.R
import app.islet.core.Texts
import android.accessibilityservice.AccessibilityService
import android.annotation.SuppressLint
import android.app.SearchManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioManager
import android.media.AudioRecordingConfiguration
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.view.inputmethod.InputMethodManager
import android.widget.Toast
import app.islet.core.GeminiState
import app.islet.core.IslandHub
import app.islet.data.SettingsStore

/**
 * Notices when Gemini comes and goes. Android has no public signal for that, so several hints are
 * combined – none of them looks at screen content:
 *  • the *name* of a window that opens (package and class),
 *  • the system's "close dialogs, the assistant is coming" broadcast (long press on power),
 *  • whether some app starts recording (Android reports that without saying which app).
 *
 * It also opens the assistant when the island is held. A start that reports success means nothing: the Google
 * app closes some doors again at once if another app knocks. So there are several, and the light only stays on
 * if the assistant really shows up.
 */
class GeminiMonitor(private val service: AccessibilityService) {
    private val audio = service.getSystemService(AudioManager::class.java)
    private val handler = Handler(Looper.getMainLooper())

    /** elapsedRealtime of the ignition, 0 while dark. */
    private var litAt = 0L
    private var listening = false
    private var hintAt = 0L
    private var appInFront = false

    /** Another app came to the front while the microphone was still in use. */
    private var leaving = false
    private val recordings = HashMap<Int, Long>()

    private val fadeOut = Runnable { finish() }

    /** Ways to open the assistant that are left to try, null = nobody asked for it or it is there. */
    private var knocking: ArrayDeque<Door>? = null
    private var door: Door? = null

    /** What worked last time comes first. */
    private var known: Door? = null
    private val nobodyCame = Runnable { knock() }

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action == Intent.ACTION_SCREEN_OFF) return finish()
            val reason = intent.getStringExtra("reason")
            log("close reason=$reason")
            when (reason) {
                "assist" -> if (googleIsAssistant()) appeared()
                // The assistant itself makes room for its window.
                "voiceinteraction" -> opened()
                else -> if (litFor() > GRACE_MS && knocking == null) finish()
            }
        }
    }

    private val recordingCallback = object : AudioManager.AudioRecordingCallback() {
        override fun onRecordingConfigChanged(configs: List<AudioRecordingConfiguration>) = onRecordings(configs)
    }

    fun start() {
        val filter = IntentFilter().apply {
            addAction(CLOSE_SYSTEM_DIALOGS)
            addAction(Intent.ACTION_SCREEN_OFF)
        }
        ContextCompat.registerReceiver(service, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        audio.registerAudioRecordingCallback(recordingCallback, handler)
        audio.activeRecordingConfigurations.forEach { recordings[it.clientAudioSessionId] = 0L }
    }

    fun stop() {
        runCatching { service.unregisterReceiver(receiver) }
        audio.unregisterAudioRecordingCallback(recordingCallback)
        finish()
    }

    /** A window came to the front (TYPE_WINDOW_STATE_CHANGED). */
    fun onWindow(packageName: String?, className: String?) {
        if (packageName == null || packageName == service.packageName) return
        val name = className.orEmpty()
        if (packageName == GOOGLE_APP || packageName == GEMINI_APP) {
            log("window ${packageName.substringAfterLast('.')} / $name")
            when (kindOf(packageName, name)) {
                Kind.Overlay -> {
                    opened()
                    appeared()
                }
                Kind.App -> {
                    opened()
                    if (!appInFront) appeared()
                    appInFront = true
                }
                Kind.Door -> Unit
                // Could be the overlay, could be search. If a recording starts right away it is Gemini.
                Kind.Unclear -> {
                    hintAt = SystemClock.elapsedRealtime()
                    if (recordings.values.any { hintAt - it < HINT_MS }) appeared()
                    opened()
                }
                // Google came, but with its search. Nothing to glow for, and nothing to open on top of it.
                Kind.Other -> if (knocking != null) finish()
            }
            return
        }
        if (packageName in SYSTEM || isKeyboard(packageName)) return
        if (knocking != null && packageName == assistantPackage()) opened()
        appInFront = false
        if (litFor() > GRACE_MS && knocking == null) {
            // As long as it listens it is still there; go out as soon as the microphone is released.
            if (listening) leaving = true else finish()
        }
    }

    /** The user held the island: light it at once, then open the assistant. */
    fun summon() {
        finish()
        appeared(force = true)
        knocking = ArrayDeque(doors(googleIsAssistant(), known))
        knock()
    }

    /** Tries the next door. If nobody comes in time, the one after that – and in the end the light goes out. */
    private fun knock() {
        val left = knocking ?: return
        handler.removeCallbacks(nobodyCame)
        while (left.isNotEmpty()) {
            val next = left.removeFirst()
            door = next
            val result = runCatching { open(next) }
            log("open $next: ${result.exceptionOrNull()?.let { it.cause ?: it }?.javaClass?.simpleName ?: "ok"}")
            if (result.isSuccess) {
                handler.postDelayed(nobodyCame, if (next == Door.PowerKey) WAIT_LONG_MS else WAIT_MS)
                return
            }
        }
        known = null
        finish()
        Toast.makeText(service, Texts.get(R.string.no_assistant), Toast.LENGTH_SHORT).show()
    }

    /** The assistant is really there. */
    private fun opened() {
        if (knocking == null) return
        log("came through $door")
        known = door
        knocking = null
        handler.removeCallbacks(nobodyCame)
    }

    /**
     * There is no public call for it, but this one is open to apps and does nothing else than the power button.
     * If a phone doesn't have it, the next way is tried.
     */
    @SuppressLint("PrivateApi", "DiscouragedPrivateApi", "SoonBlockedPrivateApi")
    private fun powerKey() {
        val search = service.getSystemService(SearchManager::class.java)
        val args = Bundle().apply { putInt("invocation_type", HELD_POWER_BUTTON) }
        SearchManager::class.java.getDeclaredMethod("launchAssist", Bundle::class.java).apply { isAccessible = true }.invoke(search, args)
    }

    private fun open(door: Door) {
        fun start(intent: Intent?) = service.startActivity(checkNotNull(intent).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        val own = assistantPackage()
        when (door) {
            Door.PowerKey -> powerKey()
            Door.Assist -> start(Intent(Intent.ACTION_ASSIST).setPackage(own))
            Door.Command -> start(Intent(Intent.ACTION_VOICE_COMMAND))
            Door.App -> start(service.packageManager.getLaunchIntentForPackage(GEMINI_APP))
        }
    }

    fun finish() {
        handler.removeCallbacks(fadeOut)
        handler.removeCallbacks(nobodyCame)
        knocking = null
        litAt = 0L
        listening = false
        leaving = false
        IslandHub.gemini.value = null
    }

    private fun appeared(force: Boolean = false) {
        if (!SettingsStore.current.gemini && !force) return
        if (litAt != 0L) return
        litAt = SystemClock.elapsedRealtime()
        listening = recordings.values.any { litAt - it < HINT_MS }
        publish()
    }

    private fun publish(linger: Long = LINGER_MS) {
        IslandHub.gemini.value = GeminiState(listening)
        handler.removeCallbacks(fadeOut)
        handler.postDelayed(fadeOut, if (listening) MAX_LISTENING_MS else linger)
    }

    private fun onRecordings(configs: List<AudioRecordingConfiguration>) {
        val now = SystemClock.elapsedRealtime()
        val sessions = configs.map { it.clientAudioSessionId }.toSet()
        val fresh = sessions - recordings.keys
        recordings.keys.retainAll(sessions)
        fresh.forEach { recordings[it] = now }
        if (fresh.isNotEmpty()) {
            log("recording source=${configs.map { it.clientAudioSource }}")
            opened()
        }
        if (litAt == 0L) {
            if (fresh.isNotEmpty() && now - hintAt < HINT_MS) appeared()
            return
        }
        // Only recordings that began with Gemini count, not a call or voice memo that was already running.
        val hears = recordings.values.any { it >= litAt - HINT_MS }
        if (hears != listening) {
            listening = hears
            if (!hears && leaving) finish() else publish(AFTER_VOICE_MS)
        }
    }

    private fun litFor(): Long = if (litAt == 0L) -1L else SystemClock.elapsedRealtime() - litAt

    /** The assistant chosen in the settings of the phone, null if it can't be read. */
    private fun assistantPackage(): String? =
        runCatching { Settings.Secure.getString(service.contentResolver, "assistant") }.getOrNull()?.substringBefore('/')?.takeIf { it.isNotBlank() }

    /** Unknown counts as yes – Google is the default on a Pixel. */
    private fun googleIsAssistant(): Boolean = assistantPackage().let { it == null || it.startsWith(GOOGLE_APP) || it.startsWith(GEMINI_APP) }

    private fun isKeyboard(packageName: String): Boolean = runCatching {
        service.getSystemService(InputMethodManager::class.java).enabledInputMethodList.any { it.packageName == packageName }
    }.getOrDefault(false)

    enum class Kind { Overlay, App, Door, Unclear, Other }

    /** Ways to open the assistant. */
    enum class Door {
        /** What the phone does itself when the power button is held: the assistant comes up on top of everything. */
        PowerKey,
        /** The official way for apps. */
        Assist,
        /** Made for hands-free kits. The Google app only lets some callers in. */
        Command,
        /** The Gemini app. Doesn't listen by itself, but better than nothing. */
        App,
    }

    companion object {
        /** Best way first. The Gemini app only makes sense if Google is the assistant. */
        fun doors(google: Boolean, known: Door?): List<Door> =
            (listOfNotNull(known) + if (google) Door.entries else listOf(Door.PowerKey, Door.Assist, Door.Command)).distinct()

        fun kindOf(packageName: String, name: String): Kind {
            val n = name.lowercase()
            val app = n.endsWith("activity")
            return when {
                packageName == GEMINI_APP -> Kind.App
                // Invisible helpers that only pass the call on, or turn it away.
                listOf("handsfree", "entrypoint", "gateway").any { it in n } -> Kind.Door
                // Circle to Search and Lens share the Google app but are not Gemini.
                listOf("omnient", "lens", "discover", "searchactivity").any { it in n } -> Kind.Other
                listOf("robin", "gemini", "bard").any { it in n } -> if (app) Kind.App else Kind.Overlay
                n.startsWith("android.service.voice.") || n.endsWith("softinputwindow") -> Kind.Overlay
                app -> Kind.Other
                else -> Kind.Unclear
            }
        }

        const val GOOGLE_APP = "com.google.android.googlequicksearchbox"
        const val GEMINI_APP = "com.google.android.apps.bard"
        private const val CLOSE_SYSTEM_DIALOGS = "android.intent.action.CLOSE_SYSTEM_DIALOGS"
        private val SYSTEM = setOf("com.android.systemui", "android")

        /** Window events right after the ignition still belong to Gemini opening. */
        private const val GRACE_MS = 900L
        private const val HINT_MS = 2_000L

        /** The number Android uses for the held power button. */
        private const val HELD_POWER_BUTTON = 6

        /** How long the assistant may take to show up before the next way is tried. */
        private const val WAIT_MS = 2_000L

        /** This one is right, so it gets more time. Gemini may have to start first. */
        private const val WAIT_LONG_MS = 3_500L
        private const val LINGER_MS = 7_000L
        private const val AFTER_VOICE_MS = 4_500L
        private const val MAX_LISTENING_MS = 60_000L

        private val lines = ArrayDeque<Pair<Long, String>>()

        /** Names and times only, kept in memory for the report in "Fehlersuche". */
        private fun log(line: String) {
            synchronized(lines) {
                lines.addLast(SystemClock.elapsedRealtime() to line)
                while (lines.size > 40) lines.removeFirst()
            }
        }

        fun report(): String = synchronized(lines) {
            val now = SystemClock.elapsedRealtime()
            lines.joinToString("\n") { (at, line) -> "%.1f s ago  %s".format(Locale.ROOT, (now - at) / 1000f, line) }
        }
    }
}
