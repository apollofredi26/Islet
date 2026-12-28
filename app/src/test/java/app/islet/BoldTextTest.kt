package app.islet

import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontListFontFamily
import app.islet.ui.theme.Fonts
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** With bold text turned on, Android asks for every weight plus 300. A cut that is missing gets thickened artificially. */
class BoldTextTest {
    @Test
    fun everyWeightHasItsBoldCut() {
        for ((name, family) in mapOf<String, FontFamily>("Text" to Fonts.Text, "Rounded" to Fonts.Rounded, "Display" to Fonts.Display, "Island" to Fonts.Island, "IslandNumbers" to Fonts.IslandNumbers, "Stretched" to Fonts.Stretched)) {
            val weights = (family as FontListFontFamily).fonts.map { it.weight.weight }
            for (w in weights) assertTrue("$name: $w has no ${w + 300}", (w + 300).coerceAtMost(1000) in weights)
        }
    }

    /** Some phones draw variable fonts with missing and broken letters, so every file has to be a fixed one of the right weight. */
    @Test
    fun everyFontFileIsFixed() {
        val files = File("src/main/res/font").listFiles()!!.filter { it.extension == "ttf" }
        assertTrue("${files.size} files", files.size == 32)
        for (file in files) {
            val d = java.nio.ByteBuffer.wrap(file.readBytes())
            val tables = (0 until d.getShort(4)).associate { i -> String(ByteArray(4) { d.get(12 + 16 * i + it) }) to d.getInt(12 + 16 * i + 8) }
            for (table in listOf("fvar", "gvar", "HVAR", "avar")) assertTrue("${file.name} has $table", table !in tables)
            assertTrue(file.name, d.getShort(tables.getValue("OS/2") + 4).toInt() == file.nameWithoutExtension.substringAfter('_').toInt())
        }
    }
}
