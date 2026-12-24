package app.islet

import app.islet.core.HotspotActivity
import app.islet.core.TimerActivity
import app.islet.core.TimerKeeper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** A timer whose notification disappears in the dark keeps running in the island. */
class TimerKeeperTest {
    private val now = 1_800_000_000_000L
    private val minute = 60_000L
    private val clock = "com.google.android.deskclock"
    private fun timer(key: String = "n:1", ends: Long = now + 10 * minute, running: Boolean = true, countDown: Boolean = true, app: String = clock) =
        TimerActivity(key, app, "Tea", countDown, running, ends, null, emptyList(), null)

    private fun TimerKeeper.dark(a: TimerActivity = timer(), at: Long = now) = lost(a, awakeFor = null, inFront = false, now = at)

    @Test fun staysWhenItVanishesInTheDark() {
        assertTrue(TimerKeeper().dark())
        assertTrue("a stopwatch too", TimerKeeper().dark(timer(ends = now - 5 * minute, countDown = false)))
        assertTrue("reported right after waking up", TimerKeeper().lost(timer(), awakeFor = 200, inFront = false, now = now))
    }

    @Test fun goesWhenSomeoneCouldHaveStoppedIt() {
        assertFalse(TimerKeeper().lost(timer(), awakeFor = 30_000, inFront = false, now = now))
        assertFalse("its app is open", TimerKeeper().lost(timer(), awakeFor = 200, inFront = true, now = now))
        assertFalse("paused", TimerKeeper().dark(timer(running = false)))
        assertFalse("over", TimerKeeper().dark(timer(ends = now - 1)))
        assertFalse("no timer", TimerKeeper().lost(HotspotActivity(null), awakeFor = null, inFront = false, now = now))
        assertFalse(TimerKeeper().lost(null, awakeFor = null, inFront = false, now = now))
    }

    @Test fun theAppKnowsBetter() {
        val k = TimerKeeper().apply { dark() }
        assertEquals("opened", listOf("n:1"), k.opened(clock))
        assertEquals("only once", emptyList<String>(), k.opened(clock))

        k.dark()
        assertEquals("another app", emptyList<String>(), k.opened("com.android.chrome"))
        assertEquals("the same timer under another name", listOf("n:1"), k.posted(timer("n:2", ends = now + 10 * minute + 400)))

        k.dark()
        assertEquals("another timer of the app", emptyList<String>(), k.posted(timer("n:3", ends = now + 25 * minute)))
        assertEquals("the same one again replaces itself", emptyList<String>(), k.posted(timer("n:1")))
        assertNull("nothing is kept any more", k.nextEnd())
    }

    @Test fun endsOnTime() {
        val k = TimerKeeper().apply { dark(); dark(timer("n:9", ends = now + 3 * minute)) }
        assertEquals(now + 3 * minute, k.nextEnd())
        assertEquals(emptyList<String>(), k.over(now + 2 * minute))
        assertEquals(listOf("n:9"), k.over(now + 3 * minute))
        assertEquals(listOf("n:1"), k.over(now + 7 * 60 * minute))
        assertNull(k.nextEnd())
    }
}
