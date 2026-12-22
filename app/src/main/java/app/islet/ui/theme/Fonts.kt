package app.islet.ui.theme

import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import app.islet.R

/**
 * Google Sans Flex (SIL OFL 1.1) – one variable file, several "cuts" built from its axes:
 * wght 1–1000, wdth 25–151, ROND 0–100, opsz 1–144.
 */
object Fonts {
    private fun cut(weight: Int, width: Float, round: Float, opticalSize: Float?) = Font(
        resId = R.font.google_sans_flex,
        weight = FontWeight(weight),
        variationSettings = FontVariation.Settings(
            *listOfNotNull(
                FontVariation.weight(weight),
                FontVariation.width(width),
                FontVariation.Setting("ROND", round),
                opticalSize?.let { FontVariation.Setting("opsz", it) },
            ).toTypedArray()
        ),
    )

    private fun family(width: Float, round: Float, weights: List<Int>, opticalSize: Float? = null) =
        FontFamily(weights.map { cut(it, width, round, opticalSize) })

    /** Body copy: normal width, crisp terminals. */
    val Text = family(width = 100f, round = 0f, weights = listOf(400, 500, 600))

    /** Titles, buttons, tabs: soft, fully rounded terminals. */
    val Rounded = family(width = 100f, round = 100f, weights = listOf(500, 600, 700))

    /** Large titles: stretched wide and rounded. */
    val Display = family(width = 125f, round = 100f, weights = listOf(600, 700, 800), opticalSize = 40f)

    /** Text inside the island: a touch wider, slightly rounded. */
    val Island = family(width = 104f, round = 45f, weights = listOf(400, 500, 600, 700))

    /** Compact numbers in the island (timers, call duration, battery). */
    val IslandNumbers = family(width = 110f, round = 100f, weights = listOf(500, 600, 700))

    /** Big expanded numbers (timer, distance): stretched and rounded. */
    val Stretched = family(width = 130f, round = 100f, weights = listOf(400, 500, 600), opticalSize = 48f)
}
