package app.islet

import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontListFontFamily
import app.islet.ui.theme.Fonts
import org.junit.Assert.assertTrue
import org.junit.Test

/** With bold text turned on, Android asks for every weight plus 300. A cut that is missing gets thickened artificially. */
class BoldTextTest {
    @Test
    fun everyWeightHasItsBoldCut() {
        for ((name, family) in mapOf<String, FontFamily>("Text" to Fonts.Text, "Rounded" to Fonts.Rounded, "Display" to Fonts.Display, "Island" to Fonts.Island, "IslandNumbers" to Fonts.IslandNumbers, "Stretched" to Fonts.Stretched)) {
            val weights = (family as FontListFontFamily).fonts.map { it.weight.weight }
            for (w in weights) assertTrue("$name: $w has no ${w + 300}", (w + 300).coerceAtMost(1000) in weights)
        }
    }
}
