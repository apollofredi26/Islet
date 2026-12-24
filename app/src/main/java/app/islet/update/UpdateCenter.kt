package app.islet.update

import android.content.Context
import android.os.SystemClock
import android.util.Log
import app.islet.BuildConfig
import app.islet.R
import app.islet.core.Texts
import app.islet.data.IslandSettings
import app.islet.data.SettingsStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** What the row on the start page says. */
enum class Look { None, Looking, Newest, Unreachable }

sealed interface Step {
    data object Ready : Step
    data class Loading(val progress: Float) : Step
    /** Android asks on its own page. */
    data object Asking : Step
    data class Failed(val wrongFile: Boolean, val refused: Boolean = false) : Step
}

/** Looks for new versions, but only if the user has switched that on. Off, nothing here ever runs. */
object UpdateCenter {
    const val DAY_MS = 24L * 3_600_000
    const val LATER_MS = 2 * DAY_MS
    private const val AGAIN_MS = 15 * 60_000L

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val one = Mutex()
    private var searchedAt = 0L
    private var installing: Job? = null

    /** Replaced in tests, which never use the internet. */
    internal var fetch: () -> String = Github::releases

    private val _look = MutableStateFlow(Look.None)
    val look: StateFlow<Look> = _look.asStateFlow()
    private val _found = MutableStateFlow<Update?>(null)
    val found: StateFlow<Update?> = _found.asStateFlow()
    /** The page with the new version is open. */
    private val _open = MutableStateFlow(false)
    val open: StateFlow<Boolean> = _open.asStateFlow()
    private val _step = MutableStateFlow<Step>(Step.Ready)
    val step: StateFlow<Step> = _step.asStateFlow()

    /** Not for a version that was skipped, and not before the two days are over. */
    fun wanted(s: IslandSettings, version: String, now: Long): Boolean =
        s.autoUpdate && version != s.updateSkipped && (s.updateLaterUntil - now).let { it <= 0 || it > LATER_MS }

    fun daily(s: IslandSettings, now: Long): Boolean = s.autoUpdate && now - s.updateSearchedAt !in 0 until DAY_MS

    fun switch(on: Boolean) {
        SettingsStore.update { it.copy(autoUpdate = on) }
        if (on) appOpened() else {
            installing?.cancel()
            searchedAt = 0L
            _found.value = null
            _open.value = false
            _look.value = Look.None
            _step.value = Step.Ready
        }
    }

    /** The app came to the front: shows what is known, or looks. */
    fun appOpened() {
        if (!SettingsStore.current.autoUpdate) return
        scope.launch {
            if (searchedAt == 0L || SystemClock.elapsedRealtime() - searchedAt > AGAIN_MS) search()
            val update = _found.value ?: return@launch
            if (wanted(SettingsStore.current, update.version, System.currentTimeMillis())) show(update)
        }
    }

    /** Asked for by hand: also shows a version that was skipped or put off. */
    fun lookNow() {
        if (_look.value == Look.Looking) return
        scope.launch {
            _look.value = Look.Looking
            val reached = search()
            val update = _found.value
            _look.value = if (!SettingsStore.current.autoUpdate || update != null) Look.None else if (reached) Look.Newest else Look.Unreachable
            if (update != null) show(update)
        }
    }

    /** Once a day, when the phone is unlocked. Returns a version that the island should mention. */
    suspend fun forIsland(now: Long = System.currentTimeMillis()): Update? {
        if (daily(SettingsStore.current, now)) search()
        val update = _found.value ?: return null
        val s = SettingsStore.current
        if (_open.value || s.updateMentioned == update.version || !wanted(s, update.version, now)) return null
        SettingsStore.update { it.copy(updateMentioned = update.version) }
        return update
    }

    private fun show(update: Update) {
        SettingsStore.update { it.copy(updateMentioned = update.version) }
        // Back from Android's question the page is still open, and what went wrong has to stay readable.
        if (!_open.value && _step.value is Step.Failed) _step.value = Step.Ready
        _open.value = true
    }

    /** False = no connection, or GitHub didn't answer. */
    private suspend fun search(): Boolean = one.withLock {
        val result = runCatching {
            runInterruptible(Dispatchers.IO) { Releases.newest(fetch(), BuildConfig.VERSION_NAME, Texts.get(R.string.language)) }
        }
        result.onFailure { Log.w("Islet", "The search for updates failed", it) }
        if (result.isSuccess && SettingsStore.current.autoUpdate) {
            _found.value = result.getOrNull()
            searchedAt = SystemClock.elapsedRealtime()
            SettingsStore.update { it.copy(updateSearchedAt = System.currentTimeMillis()) }
        }
        result.isSuccess
    }

    fun later(now: Long = System.currentTimeMillis()) {
        // The island may mention it once more when the time is up.
        SettingsStore.update { it.copy(updateLaterUntil = now + LATER_MS, updateMentioned = "") }
        close()
    }

    fun skip() {
        _found.value?.let { u -> SettingsStore.update { it.copy(updateSkipped = u.version) } }
        close()
    }

    private fun close() {
        installing?.cancel()
        _open.value = false
        _step.value = Step.Ready
    }

    fun install(context: Context) {
        val update = _found.value ?: return
        if (installing?.isActive == true) return
        val app = context.applicationContext
        _step.value = Step.Loading(0f)
        installing = scope.launch {
            try {
                runInterruptible(Dispatchers.IO) { Installer.install(app, update) { p -> _step.value.let { if (it is Step.Loading) _step.value = Step.Loading(p) } } }
                if (_step.value is Step.Loading) _step.value = Step.Asking
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("Islet", "The update could not be loaded", e)
                _step.value = Step.Failed(wrongFile = e is Installer.WrongFile)
            }
        }
    }

    internal fun finished(fine: Boolean) {
        _step.value = if (fine) Step.Ready else Step.Failed(wrongFile = false, refused = true)
    }
}
