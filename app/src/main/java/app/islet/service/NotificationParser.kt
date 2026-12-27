package app.islet.service

import app.islet.R
import app.islet.core.Texts
import app.islet.core.Trip
import app.islet.core.TripParser
import app.islet.core.Directions
import androidx.compose.ui.graphics.asAndroidBitmap
import android.app.Notification
import android.app.PendingIntent
import android.app.Person
import android.content.Context
import android.graphics.Color
import android.os.Build
import android.os.SystemClock
import android.service.notification.StatusBarNotification
import android.view.View
import android.view.ViewGroup
import android.widget.Chronometer
import android.widget.FrameLayout
import android.widget.ProgressBar
import android.widget.RemoteViews
import android.widget.TextView
import app.islet.core.ActionRole
import app.islet.core.AlarmActivity
import app.islet.core.AppInfo
import app.islet.core.ArtColors
import app.islet.core.CallActivity
import app.islet.core.IconLoader
import app.islet.core.IslandAction
import app.islet.core.IslandColors
import app.islet.core.Launch
import app.islet.core.LiveActivity
import app.islet.core.LiveUpdateActivity
import app.islet.core.NavigationActivity
import app.islet.core.ScreenRecordingActivity
import app.islet.core.TimerActivity
import app.islet.core.TransferActivity
import app.islet.core.clockMillis
import app.islet.core.formatCountdown
import app.islet.core.formatElapsed
import app.islet.core.parcelableCompat
import app.islet.core.roleFor

/** Turns ongoing notifications of other apps into live activities for the island. */
object NotificationParser {
    private val CLOCK_PACKAGES = setOf(
        "com.google.android.deskclock", "com.android.deskclock", "com.sec.android.app.clockpackage",
        "com.oneplus.deskclock", "com.miui.clock", "com.huawei.deskclock", "com.coloros.alarmclock",
    )
    private val NAV_PACKAGES = setOf(
        "com.google.android.apps.maps", "com.waze", "com.here.app.maps", "com.sygic.aura",
        "net.osmand", "net.osmand.plus", "com.tomtom.gplay.navapp", "de.komoot.android",
    )
    private val TIME = Regex("(?<!\\d)-?(\\d{1,2}:)?\\d{1,2}:\\d{2}(?!\\d)")

    fun isClock(packageName: String) = packageName in CLOCK_PACKAGES

    fun parse(context: Context, sbn: StatusBarNotification): LiveActivity? {
        val n = sbn.notification ?: return null
        val e = n.extras ?: return null
        val pkg = sbn.packageName
        val key = "n:" + sbn.key
        val template = e.getString(Notification.EXTRA_TEMPLATE).orEmpty()
        if (template.contains("MediaStyle") || template.contains("MediaCustomViewStyle")) return null

        val title = e.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val text = e.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim().orEmpty()
        val sub = e.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString()?.trim().orEmpty()
        val showChrono = e.getBoolean(Notification.EXTRA_SHOW_CHRONOMETER)
        val countDown = e.getBoolean(Notification.EXTRA_CHRONOMETER_COUNT_DOWN)
        val ongoing = sbn.isOngoing || n.flags and Notification.FLAG_FOREGROUND_SERVICE != 0
        val channel = n.channelId.orEmpty().lowercase()
        val open: (() -> Unit)? = n.contentIntent?.let { pi -> { Launch.pendingIntent(context, pi) } }
        val actions = n.actions.orEmpty().mapNotNull { a ->
            val pi = a.actionIntent ?: return@mapNotNull null
            IslandAction(a.title?.toString().orEmpty(), roleFor(a.title)) { Launch.pendingIntent(context, pi) }
        }
        val accent = n.color.takeIf { it != Notification.COLOR_DEFAULT && Color.alpha(it) > 0 }?.let { ArtColors.forDarkBackground(it) }

        // ---- Calls ---------------------------------------------------------------------------
        // "Call ended" and missed calls are in the same category, but there is nothing left to answer or to end.
        val call = template.endsWith("CallStyle") || n.category == Notification.CATEGORY_CALL &&
            (ongoing || n.fullScreenIntent != null || actions.any { it.role == ActionRole.Answer || it.role == ActionRole.Decline || it.role == ActionRole.HangUp })
        if (call) {
            return parseCall(context, n, key, pkg, title, text, showChrono, actions, open)
        }

        // ---- Clock: alarm, timer, stopwatch --------------------------------------------------
        if (pkg in CLOCK_PACKAGES || n.category == Notification.CATEGORY_STOPWATCH) {
            // "Missed timer" stays until someone swipes it away. There is nothing left to count, so it is none of the island's business.
            return parseClock(context, n, key, pkg, title, text, sub, channel, showChrono, countDown, actions, open)
                ?.takeUnless { !ongoing && it is TimerActivity && it.over() }
        }

        val bar = if (ongoing || n.category == Notification.CATEGORY_PROGRESS || e.getInt(Notification.EXTRA_PROGRESS_MAX) > 0) Progress.read(context, n) else null
        // Some download managers put the bar into the heading of their group, see IslandNotificationListener.
        if (n.flags and Notification.FLAG_GROUP_SUMMARY != 0 && bar?.fraction == null) return null

        // ---- Navigation ----------------------------------------------------------------------
        if (n.category == Notification.CATEGORY_NAVIGATION || (ongoing && (pkg in NAV_PACKAGES || TripParser.isTransit(pkg) || TripParser.isRide(pkg)))) {
            val primary = title.ifEmpty { text }
            val secondary = if (title.isEmpty()) sub else text
            val arrow = IconLoader.load(context, n.getLargeIcon(), 112)
            return NavigationActivity(
                key = key,
                packageName = pkg,
                primary = primary,
                secondary = secondary,
                maneuver = arrow,
                appIcon = AppInfo.icon(context, pkg),
                open = open,
                trip = trip(context, n, pkg),
                turn = Directions.turn("$primary $secondary") ?: arrow?.let { runCatching { Directions.turnOfArrow(it.asAndroidBitmap()) }.getOrNull() },
            )
        }

        // ---- System screen recorder ------------------------------------------------------------
        if (pkg == "com.android.systemui" && channel.contains("record") && ongoing) {
            val stop = actions.firstOrNull { it.role == ActionRole.Stop }
            val started = if (showChrono) SystemClock.elapsedRealtime() - (System.currentTimeMillis() - n.`when`) else SystemClock.elapsedRealtime()
            return ScreenRecordingActivity(key, started, stop = stop?.run)
        }

        // ---- Quick Share, Nearby Share, Bluetooth transfers -----------------------------------------
        parseTransfer(context, n, key, pkg, title, text, sub, channel, ongoing, actions, open)?.let { return it }

        // ---- Generic live updates (Android 16 promoted notifications, chronometers, progress) ----
        // A bar that is on its way counts as well: not every download is marked as running.
        if (!ongoing && (bar?.fraction ?: 1f) >= 1f) return null
        if (pkg == "android" || pkg == "com.android.systemui") return null
        val promoted = Build.VERSION.SDK_INT >= 36 && n.flags and Notification.FLAG_PROMOTED_ONGOING != 0
        val metricStyle = template.endsWith("MetricStyle")
        if (!(showChrono || bar != null || promoted || metricStyle)) return null
        var shortText = if (Build.VERSION.SDK_INT >= 36) runCatching { n.shortCriticalText }.getOrNull() else null
        var chronoBase: Long? = if (showChrono) n.`when` else null
        var chronoCountDown = countDown
        var liveTitle = title
        if (Build.VERSION.SDK_INT >= 37 && metricStyle) {
            val t = MetricReader.timing(context, n)
            when {
                t?.pausedMs != null -> shortText = if (t.isTimer) formatCountdown(t.pausedMs) else formatElapsed(t.pausedMs)
                t?.zeroWall != null -> {
                    chronoBase = t.zeroWall
                    chronoCountDown = t.isTimer
                }
                shortText == null -> shortText = MetricReader.shortText(context, n)
            }
            if (liveTitle.isEmpty()) liveTitle = t?.label ?: MetricReader.firstLabel(context, n).orEmpty()
        }
        return LiveUpdateActivity(
            key = key,
            packageName = pkg,
            title = liveTitle.ifEmpty { AppInfo.label(context, pkg) },
            text = text,
            shortText = shortText,
            appIcon = AppInfo.icon(context, pkg),
            largeIcon = IconLoader.load(context, n.getLargeIcon(), 112),
            progress = bar?.fraction,
            indeterminate = bar != null && bar.fraction == null,
            chronoBase = chronoBase,
            chronoCountDown = chronoCountDown,
            actions = actions,
            open = open,
            accent = accent ?: IslandColors.Blue,
        )
    }

    /** Every text of a notification, the important ones first. */
    fun texts(n: Notification): List<String> {
        val e = n.extras
        return buildList {
            for (k in listOf(Notification.EXTRA_TITLE, Notification.EXTRA_TITLE_BIG, Notification.EXTRA_TEXT, Notification.EXTRA_BIG_TEXT, Notification.EXTRA_SUB_TEXT, Notification.EXTRA_INFO_TEXT, Notification.EXTRA_SUMMARY_TEXT))
                e.getCharSequence(k)?.toString()?.let(::add)
            e.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)?.forEach { add(it.toString()) }
            if (Build.VERSION.SDK_INT >= 36) runCatching { n.shortCriticalText }.getOrNull()?.let(::add)
        }.filter { it.isNotBlank() }.distinct()
    }

    /** Facts of a journey, plus the progress bar with its stops if the app draws one (Android 16). */
    fun trip(context: Context, n: Notification, pkg: String): Trip {
        val e = n.extras
        var max = e.getInt(Notification.EXTRA_PROGRESS_MAX)
        var progress = e.getInt(Notification.EXTRA_PROGRESS)
        var marks = emptyList<Float>()
        if (Build.VERSION.SDK_INT >= 36) runCatching {
            (Notification.Builder.recoverBuilder(context, n).style as? Notification.ProgressStyle)?.let { style ->
                val length = style.progressSegments.sumOf { it.length }.takeIf { it > 0 } ?: style.progressMax
                if (length > 0) {
                    max = length
                    progress = style.progress
                    marks = style.progressPoints.map { (it.position / length.toFloat()).coerceIn(0f, 1f) }.distinct().sorted()
                    // Start and end belong to the line as well.
                    if (marks.isNotEmpty()) marks = (listOf(0f) + marks.filter { it in 0.02f..0.98f } + 1f)
                }
            }
        }
        return TripParser.parse(pkg, texts(n), if (max > 0) (progress / max.toFloat()).coerceIn(0f, 1f) else null, marks)
    }

    private val SHARE_PACKAGES = setOf(
        "com.google.android.gms", "com.google.android.apps.nbu.files", "com.samsung.android.app.sharelive",
        "com.samsung.android.aware.service", "com.android.bluetooth", "com.google.android.bluetooth",
    )
    private val SHARE_WORDS = listOf("share", "nearby", "teil", "send", "empfang", "empfäng", "receiv", "opp", "transfer", "übertrag", "partag", "envoi", "envoy", "récep", "reçu", "分享", "共享", "接收", "发送", "傳送", "传输", "傳輸")
    private val INCOMING_WORDS = listOf("empfang", "empfäng", "receiv", "eingehend", "incoming", "récep", "reçu", "entrant", "接收")
    private val DONE_WORDS = listOf("empfangen", "gesendet", "received", "sent", "abgeschlossen", "complete", "geteilt", "reçu", "reçus", "reçue", "reçues", "envoyé", "envoyés", "envoyée", "envoyées", "terminé", "terminée")
    private val DONE_WORDS_ZH = listOf("已接收", "已收到", "已发送", "已傳送", "已完成", "已分享")

    private fun parseTransfer(
        context: Context, n: Notification, key: String, pkg: String, title: String, text: String, sub: String, channel: String,
        ongoing: Boolean, actions: List<IslandAction>, open: (() -> Unit)?,
    ): TransferActivity? {
        if (pkg !in SHARE_PACKAGES || !ongoing) return null
        val all = "$channel $title $text $sub".lowercase()
        if (SHARE_WORDS.none { it in all }) return null
        val e = n.extras
        val max = e.getInt(Notification.EXTRA_PROGRESS_MAX)
        val indeterminate = e.getBoolean(Notification.EXTRA_PROGRESS_INDETERMINATE)
        if (max <= 0 && !indeterminate) return null
        return TransferActivity(
            key = key,
            packageName = pkg,
            title = title.ifEmpty { Texts.get(R.string.quick_share) },
            text = text.ifEmpty { sub },
            progress = if (max > 0 && !indeterminate) (e.getInt(Notification.EXTRA_PROGRESS).toFloat() / max).coerceIn(0f, 1f) else null,
            incoming = INCOMING_WORDS.any { it in all },
            actions = actions,
            open = open,
        )
    }

    private val NOT_DONE_WORDS = listOf("pas été ", "non envoyé", "non reçu")

    /** True if the text says that a transfer has finished (not that it failed). */
    fun saysDone(text: String): Boolean = text.lowercase().let { t -> NOT_DONE_WORDS.none { it in t } && (DONE_WORDS.any { Regex("(?<!\\p{L})$it(?!\\p{L})").containsMatchIn(t) } || DONE_WORDS_ZH.any { it in t }) }

    /**
     * The Clock app puts its running time into a custom view (a Chronometer inside RemoteViews)
     * and flags timer notifications with CATEGORY_ALARM. We inflate that view to read the
     * chronometer, and derive running/paused from the offered buttons. Samsung's clock keeps that view
     * in an extra for the Now Bar. Others show the time as text and write it again every second.
     */
    private fun parseClock(
        context: Context,
        n: Notification,
        key: String,
        pkg: String,
        title: String,
        text: String,
        sub: String,
        channel: String,
        usesChrono: Boolean,
        countDownExtra: Boolean,
        buttons: List<IslandAction>,
        open: (() -> Unit)?,
    ): LiveActivity? {
        val nowWall = System.currentTimeMillis()
        val nowEl = SystemClock.elapsedRealtime()
        val hasLap = buttons.any { it.role == ActionRole.Lap }
        // A stopwatch with "Lap" and "Stop" only pauses: "Resume" and "Reset" come next.
        val stopPauses = hasLap && buttons.none { it.role == ActionRole.Pause || it.role == ActionRole.Resume }
        val actions = if (stopPauses) buttons.map { if (it.role == ActionRole.Stop) IslandAction(it.label, ActionRole.Pause, it.run) else it } else buttons
        // A countdown to a moment that is still to come, even if the app hides it.
        val showChrono = usesChrono || countDownExtra && n.`when` > nowWall && buttons.none { it.role == ActionRole.Resume }
        val custom = if (showChrono) null else CustomViewReader.read(context, n)
        val texts = (listOf(title, text, sub) + custom?.texts.orEmpty()).filter { it.isNotBlank() }
        val hasPause = actions.any { it.role == ActionRole.Pause }
        val hasResume = actions.any { it.role == ActionRole.Resume }

        // Ringing alarm or a timer that has run out: full-screen intent and no pause/resume button.
        if (n.fullScreenIntent != null && !hasPause && !hasResume) {
            val label = texts.firstOrNull { !TIME.containsMatchIn(it) } ?: Texts.get(R.string.alarm)
            val detail = texts.firstOrNull { it != label }.orEmpty()
            return AlarmActivity(key, pkg, label, detail, actions, open)
        }

        // Android 17: the Clock app posts timers/stopwatches as MetricStyle with a TimeDifference.
        if (Build.VERSION.SDK_INT >= 37) {
            val t = MetricReader.timing(context, n)
            if (t != null) {
                val isPaused = t.pausedMs != null
                val frozen = t.pausedMs?.let { if (t.isTimer) formatCountdown(it) else formatElapsed(it) }
                val label = t.label ?: texts.firstOrNull { !TIME.containsMatchIn(it) } ?: if (t.isTimer) Texts.get(R.string.timer) else Texts.get(R.string.stopwatch)
                return TimerActivity(
                    key, pkg, label,
                    countDown = t.isTimer,
                    running = !isPaused && t.zeroWall != null,
                    baseWallTime = t.zeroWall ?: System.currentTimeMillis(),
                    staticText = frozen,
                    actions = actions,
                    open = open,
                )
            }
        }

        val paused = hasResume && !hasPause
        val chronoBase = custom?.base
        val countDown: Boolean? = when {
            showChrono -> countDownExtra
            chronoBase != null -> custom.countDown
            else -> null
        }
        fun mentions(vararg words: String) = texts.any { t -> words.any { t.contains(it, ignoreCase = true) } } ||
            words.any { channel.contains(it) }
        // Android has no category for timers, so some apps say "stopwatch" for them as well.
        val stopwatch = hasLap || mentions("stopwatch", "stoppuhr", "chronomètre", "秒表", "碼錶", "碼表", "計時秒錶") ||
            (n.category == Notification.CATEGORY_STOPWATCH || countDown == false) && !mentions("timer", "minuteur", "minuterie", "计时器", "計時器", "倒數")
        val label = texts.firstOrNull { !TIME.containsMatchIn(it) } ?: if (stopwatch) Texts.get(R.string.stopwatch) else Texts.get(R.string.timer)

        // The running clock knows its direction best. And what ends in the future can only count down.
        if (showChrono) {
            val cd = countDownExtra || n.`when` > nowWall
            val frozen = if (paused) (if (cd) formatCountdown(n.`when` - nowWall) else formatElapsed(nowWall - n.`when`)) else null
            return TimerActivity(key, pkg, label, countDown = cd, running = !paused, baseWallTime = n.`when`,
                staticText = frozen, actions = actions, open = open)
        }

        if (custom != null && chronoBase != null) {
            val cd = custom.countDown || chronoBase > nowEl || paused && !stopwatch
            // Chronometer.base is on the elapsedRealtime clock; convert it to wall time.
            val wall = nowWall + (chronoBase - nowEl)
            val frozen = if (paused) {
                custom.text?.let(::time)
                    ?: if (cd) formatCountdown(chronoBase - nowEl) else formatElapsed(nowEl - chronoBase)
            } else null
            return TimerActivity(key, pkg, label, countDown = cd, running = !paused, baseWallTime = wall,
                staticText = frozen, actions = actions, open = open)
        }

        // Text-only fallback: needs a pause/resume button, otherwise it's e.g. "upcoming alarm".
        // Shown even without a readable time, so a running timer never silently disappears.
        if (!hasPause && !hasResume) return null
        val frozen = texts.firstNotNullOfOrNull(::time)
        if (stopPauses) {
            val elapsed = frozen?.let(::clockMillis) ?: return null
            // Always "0:00" means that the start is in the notification's own time.
            val start = if (elapsed == 0L && n.`when` in 1..nowWall) n.`when` else nowWall - elapsed
            return TimerActivity(key, pkg, label, countDown = false, running = true, baseWallTime = start, staticText = null, actions = actions, open = open, rough = true)
        }
        return TimerActivity(key, pkg, label, countDown = !stopwatch, running = false, baseWallTime = nowWall,
            staticText = frozen, actions = actions, open = open)
    }

    /** The first time in a text, written like the running ones: "5:26" instead of "05:26". */
    private fun time(text: String): String? = TIME.find(text)?.value?.let { t -> if (t.startsWith("-")) t else clockMillis(t)?.let(::formatElapsed) ?: t }

    private fun parseCall(
        context: Context,
        n: Notification,
        key: String,
        pkg: String,
        title: String,
        text: String,
        showChrono: Boolean,
        actions: List<IslandAction>,
        open: (() -> Unit)?,
    ): CallActivity {
        val e = n.extras
        val type = e.getInt(Notification.EXTRA_CALL_TYPE, Notification.CallStyle.CALL_TYPE_UNKNOWN)
        val answer = e.parcelableCompat<PendingIntent>(Notification.EXTRA_ANSWER_INTENT)
        val decline = e.parcelableCompat<PendingIntent>(Notification.EXTRA_DECLINE_INTENT)
        val hangUp = e.parcelableCompat<PendingIntent>(Notification.EXTRA_HANG_UP_INTENT)
        val person = e.parcelableCompat<Person>(Notification.EXTRA_CALL_PERSON)
        val incoming = when (type) {
            Notification.CallStyle.CALL_TYPE_INCOMING, Notification.CallStyle.CALL_TYPE_SCREENING -> true
            Notification.CallStyle.CALL_TYPE_ONGOING -> false
            else -> answer != null || actions.any { it.role == ActionRole.Answer } || (n.fullScreenIntent != null && !showChrono)
        }
        fun pi(p: PendingIntent?, role: ActionRole, label: String) =
            p?.let { IslandAction(label, role) { Launch.pendingIntent(context, it) } }

        val callActions = buildList {
            if (incoming) {
                (pi(decline, ActionRole.Decline, Texts.get(R.string.decline)) ?: actions.firstOrNull { it.role == ActionRole.Decline || it.role == ActionRole.HangUp })?.let(::add)
                (pi(answer, ActionRole.Answer, Texts.get(R.string.answer)) ?: actions.firstOrNull { it.role == ActionRole.Answer })?.let(::add)
            } else {
                actions.filter { it.role == ActionRole.Mute || it.role == ActionRole.Speaker }.forEach(::add)
                val own = pi(hangUp, ActionRole.HangUp, Texts.get(R.string.hang_up)) ?: pi(decline, ActionRole.HangUp, Texts.get(R.string.hang_up))
                    ?: actions.firstOrNull { it.role == ActionRole.HangUp || it.role == ActionRole.Decline || it.role == ActionRole.Stop }
                if (own != null || HangUp.possible(context, pkg)) {
                    add(IslandAction(own?.label ?: Texts.get(R.string.hang_up), ActionRole.HangUp) { HangUp.press(context, key, own?.run, open) })
                }
            }
        }
        val name = person?.name?.toString()?.takeIf { it.isNotBlank() } ?: title.ifEmpty { Texts.get(R.string.call) }
        val avatar = IconLoader.load(context, person?.icon, 128) ?: IconLoader.load(context, n.getLargeIcon(), 128)
        return CallActivity(
            key = key,
            packageName = pkg,
            caller = name,
            subtitle = text.ifEmpty { if (incoming) Texts.get(R.string.incoming_call) else AppInfo.label(context, pkg) },
            avatar = avatar,
            incoming = incoming,
            startedAt = if (showChrono && !incoming) n.`when` else null,
            actions = callActions,
            open = open,
            palette = avatar?.let { runCatching { ArtColors.palette(it.asAndroidBitmap()) }.getOrNull() }.orEmpty(),
        )
    }
}

/** How far something has come. [fraction] is null while nobody knows. */
class Progress(val fraction: Float?) {
    companion object {
        private val PERCENT = Regex("(?<![\\d.,])(\\d{1,3})(?:[.,]\\d+)?\\s?%")
        private val SPEED = Regex("\\d\\s?[KMG]i?[Bo]/s", RegexOption.IGNORE_CASE)
        private val LOADING = listOf("download", "upload", "herunterlad", "hochlad", "télécharg", "下载", "下載", "上传", "上傳")

        /** From the bar of the notification, from a bar the app has drawn itself, or from the text of a download. */
        fun read(context: Context, n: Notification): Progress? {
            val e = n.extras
            val max = e.getInt(Notification.EXTRA_PROGRESS_MAX)
            if (e.getBoolean(Notification.EXTRA_PROGRESS_INDETERMINATE)) return Progress(null)
            if (max > 0) return Progress((e.getInt(Notification.EXTRA_PROGRESS).toFloat() / max).coerceIn(0f, 1f))
            @Suppress("DEPRECATION")
            if (n.contentView != null || n.bigContentView != null) CustomViewReader.bar(context, n)?.let { return it }
            val texts = NotificationParser.texts(n)
            val about = (texts + n.channelId.orEmpty()).joinToString(" ").lowercase()
            // A percentage alone could be anything, the battery for example.
            if (n.category != Notification.CATEGORY_PROGRESS && LOADING.none { it in about } && !SPEED.containsMatchIn(about)) return null
            return texts.firstNotNullOfOrNull { PERCENT.find(it)?.groupValues?.get(1)?.toInt()?.takeIf { p -> p <= 100 } }?.let { Progress(it / 100f) }
        }
    }
}

/** Inflates a notification's custom RemoteViews locally to read its Chronometer and texts. */
object CustomViewReader {
    /** What Samsung's own apps add for the Now Bar. */
    const val SAMSUNG = "android.ongoingActivityNoti."

    /** [base] is null when the view only shows the time as plain text (no Chronometer). */
    class Result(val base: Long?, val countDown: Boolean, val text: String?, val texts: List<String>)

    @Suppress("DEPRECATION")
    fun read(context: Context, n: Notification, errors: MutableList<String>? = null): Result? {
        val nowBar = runCatching { n.extras.parcelableCompat<RemoteViews>(SAMSUNG + "chronometerRemoteView") }.getOrNull()
        val tag = n.extras.getCharSequence(SAMSUNG + "chronometerRemoteViewTag")?.toString()
        val candidates: List<RemoteViews> = listOfNotNull(nowBar, n.contentView, n.bigContentView, n.headsUpContentView)
        var textsOnly: List<String>? = null
        // Notification layouts are inflated by SystemUI with a DeviceDefault theme – do the same.
        val themed = android.view.ContextThemeWrapper(context, android.R.style.Theme_DeviceDefault_DayNight)
        for (rv in candidates) {
            val root = runCatching { rv.apply(themed, FrameLayout(themed)) }
                .onFailure { errors?.add("${it.javaClass.simpleName}: ${it.message}") }
                .getOrNull() ?: continue
            var chrono: Chronometer? = tag?.let { root.findViewWithTag<View>(it) } as? Chronometer
            val texts = mutableListOf<String>()
            fun walk(v: View) {
                if (v is Chronometer) {
                    if (chrono == null) chrono = v
                } else if (v is TextView) {
                    v.text?.toString()?.trim()?.takeIf { it.isNotEmpty() }?.let(texts::add)
                }
                if (v is ViewGroup) for (i in 0 until v.childCount) walk(v.getChildAt(i))
            }
            walk(root)
            val c = chrono
            if (c == null) {
                if (textsOnly == null && texts.isNotEmpty()) textsOnly = texts
                continue
            }
            return Result(c.base, c.isCountDown, c.text?.toString(), texts)
        }
        return textsOnly?.let { Result(null, false, null, it) }
    }

    /** The first visible progress bar in a view of the app's own. */
    @Suppress("DEPRECATION")
    fun bar(context: Context, n: Notification): Progress? {
        val themed = android.view.ContextThemeWrapper(context, android.R.style.Theme_DeviceDefault_DayNight)
        for (rv in listOfNotNull(n.contentView, n.bigContentView)) {
            fun find(v: View): ProgressBar? = when {
                v.visibility != View.VISIBLE -> null
                v is ProgressBar -> v
                v is ViewGroup -> (0 until v.childCount).firstNotNullOfOrNull { find(v.getChildAt(it)) }
                else -> null
            }
            val bar = runCatching { find(rv.apply(themed, FrameLayout(themed))) }.getOrNull() ?: continue
            return Progress(if (bar.isIndeterminate || bar.max <= 0) null else (bar.progress.toFloat() / bar.max).coerceIn(0f, 1f))
        }
        return null
    }
}
