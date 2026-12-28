package app.islet.ui.theme

import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import app.islet.R

/**
 * Google Sans Flex (SIL OFL 1.1) – one fixed file for every cut. They are made from the variable font by
 * tools/fonts/make_cuts.py, because some phones draw that one with missing and broken letters.
 */
object Fonts {
    private fun cut(weight: Int, file: Int) = Font(resId = file, weight = FontWeight(weight), variationSettings = FontVariation.Settings())

    /**
     * [files] go up in steps of 100 from [lightest] to 900, and [heaviest] is the last weight the design uses.
     * Who turns on bold text in the system adds 300 to every weight. Without a cut for that, Android takes the
     * heaviest one there is and thickens some of them by itself, which looks uneven. So there is one for each,
     * a little lighter than asked for, because the island has no room for more.
     */
    private fun family(lightest: Int, heaviest: Int, vararg files: Int): FontFamily {
        fun drawn(weight: Int) = files[(weight - lightest) / 100]
        return FontFamily((lightest..heaviest step 100).map { cut(it, drawn(it)) } + (heaviest + 100..1000 step 100).map { cut(it, drawn(it - 100)) })
    }

    /** Body copy: normal width, crisp terminals. */
    val Text = family(400, 600, R.font.text_400, R.font.text_500, R.font.text_600, R.font.text_700, R.font.text_800, R.font.text_900)

    /** Titles, buttons, tabs: soft, fully rounded terminals. */
    val Rounded = family(500, 700, R.font.rounded_500, R.font.rounded_600, R.font.rounded_700, R.font.rounded_800, R.font.rounded_900)

    /** Large titles: stretched wide and rounded. */
    val Display = family(600, 800, R.font.display_600, R.font.display_700, R.font.display_800, R.font.display_900)

    /** Text inside the island: a touch wider, slightly rounded. */
    val Island = family(400, 700, R.font.island_400, R.font.island_500, R.font.island_600, R.font.island_700, R.font.island_800, R.font.island_900)

    /** Compact numbers in the island (timers, call duration, battery). */
    val IslandNumbers = family(500, 700, R.font.numbers_500, R.font.numbers_600, R.font.numbers_700, R.font.numbers_800, R.font.numbers_900)

    /** Big expanded numbers (timer, distance): stretched and rounded. */
    val Stretched = family(400, 600, R.font.stretched_400, R.font.stretched_500, R.font.stretched_600, R.font.stretched_700, R.font.stretched_800, R.font.stretched_900)
}
