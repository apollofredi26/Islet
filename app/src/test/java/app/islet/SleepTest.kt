package app.islet

import android.os.Looper
import app.islet.core.ChargingAlert
import app.islet.core.FocusAlert
import app.islet.core.IslandHub
import app.islet.core.RingerAlert
import app.islet.core.SoundNews
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowSystemClock
import java.time.Duration

/** What happened while the phone was asleep must not come up when it wakes. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SleepTest {
    private val main get() = shadowOf(Looper.getMainLooper())
    private val shown get() = IslandHub.alert.value?.alert

    /** Hours in which the clock behind every delay stands still, as in deep sleep. */
    private fun night() = ShadowSystemClock.simulateDeepSleep(Duration.ofHours(7))
    private fun screen(on: Boolean) { IslandHub.setAsleep(!on); main.idle() }

    @After fun clear() {
        screen(true)
        repeat(6) { IslandHub.dismissAlert(); main.idleFor(Duration.ofSeconds(8)) }
    }

    @Test fun whatWasOnScreenIsGoneInTheMorning() {
        IslandHub.showAlert(FocusAlert(true))
        IslandHub.showAlert(RingerAlert(0))
        main.idle()
        assertEquals(FocusAlert(true), shown)
        screen(false)
        assertNull(shown)
        night()
        screen(true)
        assertNull("nothing old", shown)
        main.idleFor(Duration.ofSeconds(20))
        assertNull("and nothing afterwards", shown)
    }

    @Test fun whatHappenedAtNightStaysThere() {
        screen(false)
        IslandHub.showAlert(FocusAlert(true))
        IslandHub.showAlert(RingerAlert(0))
        IslandHub.showAlert(ChargingAlert(40))
        main.idle()
        assertNull("nobody looks", shown)
        night()
        screen(true)
        assertNull(shown)
    }

    @Test fun pluggingInWithTheDisplayOffStillShows() {
        screen(false)
        IslandHub.showAlert(ChargingAlert(40))
        main.idleFor(Duration.ofMillis(600))
        // The phone lights up because of the cable.
        screen(true)
        assertEquals(ChargingAlert(40), shown)
    }

    @Test fun alertsWorkAsBeforeWhileAwake() {
        IslandHub.showAlert(FocusAlert(true))
        IslandHub.showAlert(ChargingAlert(40))
        main.idle()
        assertEquals(FocusAlert(true), shown)
        main.idleFor(Duration.ofSeconds(5))
        assertEquals("the next one in line", ChargingAlert(40), shown)
        main.idleFor(Duration.ofSeconds(6))
        assertNull(shown)
    }

    // ---- Ringer and Do Not Disturb

    private val awake = 100_000L
    private fun news(ringer: Int = 2, focus: Boolean = false) = SoundNews(ringer, focus, awakeSince = 0L)

    @Test fun changesByHandAreNews() {
        assertTrue(news().focus(true, awake))
        assertTrue(news().ringer(0, awake))
        assertTrue(news().ringerAlone(false, awake))
        assertFalse("nothing changed", news().focus(false, awake))
        assertFalse("nothing changed", news().ringer(2, awake))
    }

    @Test fun changesInTheDarkAreNot() {
        val n = news()
        n.screen(on = false, awake)
        assertFalse(n.focus(true, awake + 10_000))
        assertFalse(n.ringer(0, awake + 10_000))
        val morning = awake + 8 * 3_600_000L
        n.screen(on = true, morning)
        assertFalse("Android repeats the state", n.focus(true, morning + 300))
        assertFalse(n.ringer(0, morning + 300))
        assertFalse("switched off by picking it up", n.focus(false, morning + 1_200))
        assertFalse(n.ringer(2, morning + 1_250))
        assertTrue("by hand again", n.focus(true, morning + SoundNews.SETTLE_MS + 500))
    }

    @Test fun doNotDisturbTakesTheRingerAlong() {
        val after = news()
        assertTrue(after.focus(true, awake))
        assertTrue(after.ringer(0, awake + 40))
        assertFalse("one change, one alert", after.ringerAlone(true, awake + 40 + SoundNews.WAIT_MS))

        val before = news()
        assertTrue(before.ringer(0, awake))
        assertTrue(before.focus(true, awake + 60))
        assertFalse("the other way round", before.ringerAlone(true, awake + SoundNews.WAIT_MS))
        assertTrue("later on its own", before.ringer(2, awake + 9_000) && before.ringerAlone(true, awake + 9_000 + SoundNews.WAIT_MS))

        val late = news()
        assertTrue(late.ringer(0, awake))
        assertFalse("Do Not Disturb is on already, its message is still on the way", late.ringerAlone(true, awake + SoundNews.WAIT_MS))
        assertTrue(late.focus(true, awake + 3_000))
    }
}
