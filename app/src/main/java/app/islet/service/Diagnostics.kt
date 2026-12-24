package app.islet.service

import java.util.Locale
import app.islet.R
import app.islet.core.Texts
import app.islet.core.NavigationActivity
import app.islet.core.TripParser
import android.app.Notification
import android.os.Build
import android.os.SystemClock
import android.service.notification.StatusBarNotification
import app.islet.core.AlarmActivity
import app.islet.core.IslandHub
import app.islet.core.LiveActivity
import app.islet.core.TimerActivity
import app.islet.core.roleFor

/**
 * Plain-text report of what the Clock app (and anything with a chronometer) posts and what
 * Islet makes of it. Meant to be copied and sent back for debugging.
 */
object Diagnostics {
    private val CLOCK_HINTS = listOf("deskclock", "clock", "alarm")

    fun clockReport(): String {
        val listener = IslandNotificationListener.instance
            ?: return Texts.get(R.string.report_no_access)
        val all: List<StatusBarNotification> = runCatching { listener.activeNotifications?.toList().orEmpty() }
            .getOrElse { return "Could not read notifications: ${it.message}" }

        val sb = StringBuilder()
        sb.appendLine("Islet report: clock · ${Build.MANUFACTURER} ${Build.MODEL} · Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT}) · ${Locale.getDefault().toLanguageTag()}")
        sb.appendLine("Active notifications: ${all.size}")
        val relevant = all.filter { sbn ->
            val n = sbn.notification
            CLOCK_HINTS.any { sbn.packageName.contains(it) } ||
                n.category == Notification.CATEGORY_ALARM ||
                n.category == Notification.CATEGORY_STOPWATCH ||
                n.extras.getBoolean(Notification.EXTRA_SHOW_CHRONOMETER)
        }
        if (relevant.isEmpty()) {
            sb.appendLine()
            sb.appendLine(Texts.get(R.string.report_no_clock))
        }
        for (sbn in relevant) describe(listener, sbn, sb)

        sb.appendLine()
        val acts = IslandHub.activities.value.values
        sb.appendLine("Activities in the island (${acts.size}): " + acts.joinToString { summary(it) }.ifEmpty { "–" })
        IslandNotificationListener.timerLog.forEach { sb.appendLine("lost: $it") }
        return sb.toString()
    }

    /** What navigation, transit and ride apps write, and what Islet makes of it. */
    fun navigationReport(): String = buildString {
        appendLine("Islet report: navigation · ${Build.MANUFACTURER} ${Build.MODEL} · Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT}) · ${Locale.getDefault().toLanguageTag()}")
        appendLine("speed: ${IslandHub.speed.value ?: "–"}")
        val listener = IslandNotificationListener.instance ?: return@buildString Unit.also { appendLine(Texts.get(R.string.report_no_access)) }
        val hits = runCatching { listener.activeNotifications?.toList().orEmpty() }.getOrDefault(emptyList()).filter {
            it.notification.category == Notification.CATEGORY_NAVIGATION || "maps" in it.packageName || TripParser.isTransit(it.packageName) || TripParser.isRide(it.packageName)
        }
        if (hits.isEmpty()) appendLine("\n" + Texts.get(R.string.report_no_navigation))
        for (sbn in hits) {
            val n = sbn.notification
            appendLine("\n— ${sbn.packageName}  category=${n.category}  ongoing=${sbn.isOngoing}  template=${n.extras.getString(Notification.EXTRA_TEMPLATE)?.substringAfterLast('$')}")
            NotificationParser.texts(n).forEach { appendLine("\"$it\"") }
            appendLine("→ ${NotificationParser.trip(listener, n, sbn.packageName)}")
            (IslandHub["n:" + sbn.key] as? NavigationActivity)?.let { appendLine("→ mode: ${it.mode}, turn: ${it.turn}, metres: ${it.meters}, imperial: ${it.imperial}") }
        }
    }

    /** Which windows and signals around Gemini were seen – names and times, no content. */
    fun geminiReport(): String = buildString {
        appendLine("Islet report: Gemini · ${Build.MANUFACTURER} ${Build.MODEL} · Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT}) · ${Locale.getDefault().toLanguageTag()}")
        appendLine("accessibility running: ${IslandHub.accessibilityRunning.value}  glowing: ${IslandHub.gemini.value}")
        appendLine()
        append(GeminiMonitor.report().ifEmpty { Texts.get(R.string.report_no_gemini) })
    }

    private fun describe(listener: IslandNotificationListener, sbn: StatusBarNotification, sb: StringBuilder) {
        val n = sbn.notification
        val e = n.extras
        val now = System.currentTimeMillis()
        sb.appendLine()
        sb.appendLine("— ${sbn.packageName}  id=${sbn.id}  tag=${sbn.tag}")
        sb.appendLine(
            "category=${n.category}  channel=${n.channelId}  ongoing=${sbn.isOngoing}  " +
                "summary=${n.flags and Notification.FLAG_GROUP_SUMMARY != 0}  group=${n.group}  fullScreen=${n.fullScreenIntent != null}"
        )
        sb.appendLine(
            "template=${e.getString(Notification.EXTRA_TEMPLATE)?.substringAfterLast('$')}  " +
                "showChrono=${e.getBoolean(Notification.EXTRA_SHOW_CHRONOMETER)}  " +
                "countDown=${e.getBoolean(Notification.EXTRA_CHRONOMETER_COUNT_DOWN)}  " +
                "when=${(n.`when` - now) / 1000}s  showWhen=${e.getBoolean(Notification.EXTRA_SHOW_WHEN)}"
        )
        if (Build.VERSION.SDK_INT >= 36) {
            sb.appendLine(
                "promoted=${n.flags and Notification.FLAG_PROMOTED_ONGOING != 0}  " +
                    "shortCritical=${runCatching { n.shortCriticalText }.getOrNull()}  " +
                    "progress=${e.getInt(Notification.EXTRA_PROGRESS)}/${e.getInt(Notification.EXTRA_PROGRESS_MAX)}"
            )
        }
        sb.appendLine(
            "title=\"${e.getCharSequence(Notification.EXTRA_TITLE)}\"  text=\"${e.getCharSequence(Notification.EXTRA_TEXT)}\"  " +
                "sub=\"${e.getCharSequence(Notification.EXTRA_SUB_TEXT)}\""
        )
        sb.appendLine("actions: " + n.actions.orEmpty().joinToString { "\"${it.title}\"→${roleFor(it.title)}" }.ifEmpty { "–" })
        if (Build.VERSION.SDK_INT >= 37) sb.appendLine("metrics: " + MetricReader.describe(listener, n))
        @Suppress("DEPRECATION")
        sb.appendLine("views: content=${n.contentView != null}  big=${n.bigContentView != null}  headsUp=${n.headsUpContentView != null}")
        val samsung = e.keySet().filter { it.startsWith(CustomViewReader.SAMSUNG) && "Info" in it || it.endsWith("chronometerRemoteViewTag") || it.endsWith("chipExpandedText") }.sorted()
        @Suppress("DEPRECATION")
        if (samsung.isNotEmpty()) sb.appendLine("now bar: " + samsung.mapNotNull { k -> (e.get(k) as? CharSequence)?.let { "${k.removePrefix(CustomViewReader.SAMSUNG)}=\"$it\"" } }.joinToString("  "))
        val errors = mutableListOf<String>()
        val r = CustomViewReader.read(listener, n, errors)
        sb.appendLine(
            if (r == null) "reader: nothing found" + if (errors.isNotEmpty()) " (${errors.joinToString(" | ")})" else ""
            else "reader: base=${r.base?.let { "${(it - SystemClock.elapsedRealtime()) / 1000}s" }}  countDown=${r.countDown}  " +
                "text=\"${r.text}\"  texts=${r.texts}"
        )
        val parsed = runCatching { NotificationParser.parse(listener, sbn) }
        sb.appendLine("islet: " + parsed.fold({ it?.let(::summary) ?: "ignored" }, { "error ${it.javaClass.simpleName}: ${it.message}" }))
        sb.appendLine("extras: " + e.keySet().sorted().joinToString())
    }

    private fun summary(a: LiveActivity): String = when (a) {
        is TimerActivity -> "${a.kind}(\"${a.label}\", running=${a.running}, shows ${a.display()})"
        is AlarmActivity -> "Alarm(\"${a.title}\")"
        else -> a.kind.name
    }
}
