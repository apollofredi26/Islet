package app.islet.core

/**
 * Next and previous track. Not every player listens to the official command: some don't announce it, some
 * announce it and ignore it. So there are several ways, and what counts is whether the track really changes.
 */
object Skip {
    enum class Way {
        /** The official command of the media session. */
        Command,
        /** The button in the player's own notification. */
        Button,
        /** A command the player invented itself. */
        Custom,
        /** The key of a headset, sent to this player. */
        Key,
        /** The key of a headset, sent to whoever plays. */
        Headset,
    }

    /** What to try, best way first. [learned] worked for this player before. */
    fun ways(announced: Boolean, button: Boolean, custom: Boolean, learned: Way? = null): List<Way> = buildList {
        learned?.let(::add)
        if (announced) add(Way.Command)
        if (button) add(Way.Button)
        if (custom) add(Way.Custom)
        add(Way.Command)
        add(Way.Key)
        add(Way.Headset)
    }.distinct()

    private val NEXT = Regex("next|nächst|naechst|siguiente|suivant|下一", RegexOption.IGNORE_CASE)
    private val PREVIOUS = Regex("prev|vorherig|vorig|anterior|précédent|上一", RegexOption.IGNORE_CASE)

    fun isNext(label: String) = NEXT.containsMatchIn(label)
    fun isPrevious(label: String) = PREVIOUS.containsMatchIn(label)

    /** What a player shows at one moment. */
    data class Moment(val track: String, val positionMs: Long, val changing: Boolean = false)

    /** Another track, a track that starts over, or a player that is just loading: the command arrived. */
    fun worked(before: Moment, after: Moment): Boolean =
        after.changing || after.track != before.track || after.positionMs < before.positionMs - 1_500
}

/**
 * How often one app may show its notifications. The big entrance is for the first one. If more follow, they
 * swap the text or come in quietly, and a flood is left out.
 */
class NotificationPacer {
    enum class Show { Full, Quiet, Update, Skip }

    private class App(var arrived: Long, var shown: Long, var quiet: Int)

    private val apps = HashMap<String, App>()

    /** [visible] = a notification of this app is in the island right now. */
    fun next(app: String, visible: Boolean, now: Long): Show {
        val a = apps[app]
        if (a == null || now - a.arrived > PAUSE_MS) {
            apps[app] = App(now, now, 0)
            // Nothing else is worth remembering for longer.
            if (apps.size > 40) apps.entries.removeAll { now - it.value.arrived > PAUSE_MS }
            return if (visible) Show.Update else Show.Full
        }
        a.arrived = now
        return when {
            visible -> Show.Update
            a.quiet < MAX_QUIET || now - a.shown > PAUSE_MS -> {
                a.quiet++
                a.shown = now
                Show.Quiet
            }
            else -> Show.Skip
        }
    }

    companion object {
        /** After this long without news from an app the next one gets the big entrance again. */
        const val PAUSE_MS = 45_000L
        private const val MAX_QUIET = 3
    }
}
