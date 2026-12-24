package app.islet.core

/**
 * The buttons of a player. Not every player listens to the official command: some don't announce it, some
 * announce it and ignore it. So there are several ways, and what counts is whether something really changes.
 */
object Skip {
    enum class Press(val skips: Boolean) { Next(true), Previous(true), Play(false), Pause(false) }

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

    /**
     * What to try, best way first. [learned] worked for this player before. The button for playing is often the
     * same as the one for pausing. If a slow player gets it on top of the command, it stops again, so for these two
     * the ways that say clearly what they want come first.
     */
    fun ways(press: Press, announced: Boolean, button: Boolean, custom: Boolean, learned: Way? = null): List<Way> = buildList {
        learned?.let(::add)
        if (press.skips) {
            if (announced) add(Way.Command)
            if (button) add(Way.Button)
            if (custom) add(Way.Custom)
            add(Way.Command)
            add(Way.Key)
        } else {
            add(Way.Command)
            add(Way.Key)
            if (button) add(Way.Button)
            if (custom) add(Way.Custom)
        }
        add(Way.Headset)
    }.distinct()

    private val NEXT = Regex("next|nächst|naechst|siguiente|suivant|下一", RegexOption.IGNORE_CASE)
    private val PREVIOUS = Regex("prev|vorherig|vorig|anterior|précédent|上一", RegexOption.IGNORE_CASE)
    // Whole words: "Add to playlist" and "Playback speed" are something else.
    private val PLAY = Regex("(?<![a-zäöü])(play|resume|abspielen|wiedergeben|wiedergabe|fortsetzen|lire|faire jouer|reprendre|reproducir)(?![a-zäöü]| ensuite)|(?<!(?:liste|file|vitesse) de )(?<![a-zà-ÿ])lecture(?! (?:aléatoire|en boucle|automatique))(?![a-zà-ÿ])|播放|继续|繼續", RegexOption.IGNORE_CASE)
    private val PAUSE = Regex("(?<![a-zäöü])(pause|pausieren|anhalten|pausar|suspendre|interrompre)(?![a-zäöü])|暂停|暫停", RegexOption.IGNORE_CASE)

    fun means(press: Press, label: String): Boolean = when (press) {
        Press.Next -> NEXT.containsMatchIn(label)
        Press.Previous -> PREVIOUS.containsMatchIn(label)
        // "Play next" doesn't start anything.
        Press.Play -> PLAY.containsMatchIn(label) && !NEXT.containsMatchIn(label) && !PREVIOUS.containsMatchIn(label)
        Press.Pause -> PAUSE.containsMatchIn(label)
    }

    /** What a player shows at one moment. */
    data class Moment(val track: String, val positionMs: Long, val changing: Boolean = false, val playing: Boolean = true)

    /** Another track, a track that starts over, or a player that is just loading: the command arrived. */
    fun worked(press: Press, before: Moment, after: Moment): Boolean = when (press) {
        Press.Next, Press.Previous -> after.changing || after.track != before.track || after.positionMs < before.positionMs - 1_500
        Press.Play -> after.playing || after.changing
        Press.Pause -> !after.playing
    }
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
