package app.islet

import app.islet.core.AirplaneAlert
import app.islet.core.AlertEntry
import app.islet.core.ChargingAlert
import app.islet.core.FocusAlert
import app.islet.core.IslandAlert
import app.islet.core.IslandScene
import app.islet.core.RingerAlert
import app.islet.core.Season
import app.islet.core.TransferDoneAlert
import app.islet.data.IslandSettings
import app.islet.data.SettingsStore
import app.islet.demo.Demo
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

/** The Christmas look: every object once, and that it comes and goes with the calendar. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "en-rUS-w411dp-h923dp-420dpi")
class ChristmasTest : RenderHarness() {
    override val day: LocalDate = LocalDate.of(2026, 12, 24)

    private fun shown(a: IslandAlert) = IslandScene.Alert(AlertEntry(a, 7))

    @After fun reset() = SettingsStore.update { IslandSettings() }

    @Test fun sleigh() = play("xmas-sleigh", shown(AirplaneAlert(true)), 260, 420, 620, 800, 960, 1150, 1700, 2600, heightDp = 380, edge = true)
    @Test fun landed() = play("xmas-landed", shown(AirplaneAlert(false)), 1700, heightDp = 380)
    @Test fun candle() = play("xmas-candle", shown(ChargingAlert(78)), 620, 1900, heightDp = 380)
    @Test fun candleLow() = play("xmas-low", shown(ChargingAlert(9, low = true)), 1900, heightDp = 380)
    @Test fun globe() = play("xmas-globe", shown(ChargingAlert(64, wireless = true)), 620, 2100, heightDp = 380)
    @Test fun bell() = play("xmas-bell", shown(RingerAlert(2)), 620, 1700, heightDp = 380)
    @Test fun silent() = play("xmas-silent", shown(RingerAlert(0)), 1700, heightDp = 380)
    @Test fun moon() = play("xmas-moon", shown(FocusAlert(true)), 620, 1700, heightDp = 380)
    @Test fun gift() = play("xmas-gift", shown(TransferDoneAlert("Photo.jpg", true)), 620, 1200, 2100, heightDp = 380)
    @Test fun message() = play("xmas-message", shown(Demo.message()), 620, 1700, heightDp = 380)
    @Test fun idle() = play("xmas-idle", IslandScene.Idle, 400, light = true)
    @Test fun small() = play("xmas-small", IslandScene.Compact(Demo.media(1), listOf(Demo.timer(3))), 1200)
    @Test fun large() = play("xmas-large", IslandScene.Expanded(Demo.media(1)), 1700)

    @Test fun withoutDecor() = SettingsStore.update { it.copy(christmasDecor = false) }.also { play("xmas-plain", IslandScene.Compact(Demo.media(1), emptyList()), 1200) }

    @Test fun comesAndGoesByItself() {
        assertFalse(Season.isChristmas(LocalDate.of(2026, 11, 30)))
        assertTrue(Season.isChristmas(LocalDate.of(2026, 12, 1)))
        assertTrue(Season.isChristmas(LocalDate.of(2027, 1, 3)))
        assertFalse(Season.isChristmas(LocalDate.of(2027, 1, 4)))
        assertTrue("next year again", Season.isChristmas(LocalDate.of(2027, 12, 24)))
        assertEquals(LocalDate.of(2026, 12, 24), Season.today())
    }
}
