package app.islet.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import app.islet.data.IslandSettings
import app.islet.data.SettingsStore

/**
 * Islet has no internet permission and keeps it that way, so it can't look for new versions itself.
 * It only opens the page with all versions in the browser, and now and then suggests doing so.
 */
object Updates {
    private const val PAGE = "https://github.com/apollofredi26/Islet/releases"
    const val EVERY_MS = 21L * 24 * 3_600_000

    fun open(context: Context) {
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(PAGE)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        looked()
    }

    /** Looked, or not now: the three weeks start again. */
    fun looked(now: Long = System.currentTimeMillis()) = SettingsStore.update { it.copy(updateLookedAt = now) }

    /** The time also starts again with every new version, and if the clock of the phone was set back. */
    fun started(s: IslandSettings, version: Int, now: Long): IslandSettings =
        if (s.updateVersion != version || s.updateLookedAt > now) s.copy(updateVersion = version, updateLookedAt = now) else s

    fun due(s: IslandSettings, now: Long): Boolean = s.updateReminder && s.updateLookedAt > 0 && now - s.updateLookedAt >= EVERY_MS
}
