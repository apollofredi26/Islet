package app.islet.core

import app.islet.core.NotificationPacer.Show
import app.islet.core.Skip.Moment
import app.islet.core.Skip.Way
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SkipTest {
    @Test
    fun triesTheOfficialWayFirstAndEveryWayOnce() {
        assertEquals(listOf(Way.Command, Way.Button, Way.Key, Way.Headset), Skip.ways(announced = true, button = true, custom = false))
        assertEquals(listOf(Way.Button, Way.Custom, Way.Command, Way.Key, Way.Headset), Skip.ways(announced = false, button = true, custom = true))
        assertEquals(listOf(Way.Key, Way.Command, Way.Headset), Skip.ways(announced = true, button = false, custom = false, learned = Way.Key))
    }

    @Test
    fun knowsTheButtons() {
        for (s in listOf("Next", "Skip to next track", "Nächster Titel", "下一首", "com.example.ACTION_NEXT")) assertTrue(s, Skip.isNext(s) && !Skip.isPrevious(s))
        for (s in listOf("Previous", "Vorheriger Titel", "上一首", "prev")) assertTrue(s, Skip.isPrevious(s) && !Skip.isNext(s))
        for (s in listOf("Pause", "Like", "Forward 15 seconds", "Shuffle")) assertFalse(s, Skip.isNext(s) || Skip.isPrevious(s))
    }

    @Test
    fun seesWhetherItHelped() {
        val before = Moment("A", 40_000)
        assertFalse(Skip.worked(before, Moment("A", 41_700)))
        assertTrue(Skip.worked(before, Moment("B", 200)))
        assertTrue("starts over", Skip.worked(before, Moment("A", 300)))
        assertTrue("is loading", Skip.worked(before, Moment("A", 40_000, changing = true)))
    }

    @Test
    fun onlyTheFirstOfManyNotificationsGetsTheBigEntrance() {
        val p = NotificationPacer()
        assertEquals(Show.Full, p.next("chat", visible = false, now = 0))
        assertEquals(Show.Update, p.next("chat", visible = true, now = 1_000))
        assertEquals("another app is not affected", Show.Full, p.next("mail", visible = false, now = 1_500))
        assertEquals(Show.Quiet, p.next("chat", visible = false, now = 9_000))
        assertEquals(Show.Quiet, p.next("chat", visible = false, now = 15_000))
        assertEquals(Show.Quiet, p.next("chat", visible = false, now = 21_000))
        assertEquals("a flood is left out", Show.Skip, p.next("chat", visible = false, now = 27_000))
        assertEquals("but not for ever", Show.Quiet, p.next("chat", visible = false, now = 67_000))
        assertEquals("after a pause everything starts again", Show.Full, p.next("chat", visible = false, now = 67_000 + 45_001))
    }
}
