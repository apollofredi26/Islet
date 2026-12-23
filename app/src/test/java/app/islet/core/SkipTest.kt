package app.islet.core

import app.islet.core.NotificationPacer.Show
import app.islet.core.Skip.Moment
import app.islet.core.Skip.Press
import app.islet.core.Skip.Way
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SkipTest {
    @Test
    fun triesTheOfficialWayFirstAndEveryWayOnce() {
        for (p in listOf(Press.Next, Press.Previous)) {
            assertEquals(listOf(Way.Command, Way.Button, Way.Key, Way.Headset), Skip.ways(p, announced = true, button = true, custom = false))
            assertEquals(listOf(Way.Button, Way.Custom, Way.Command, Way.Key, Way.Headset), Skip.ways(p, announced = false, button = true, custom = true))
            assertEquals(listOf(Way.Key, Way.Command, Way.Headset), Skip.ways(p, announced = true, button = false, custom = false, learned = Way.Key))
        }
    }

    @Test
    fun playAndPauseTryTheClearWaysBeforeTheButtonThatOnlySwitches() {
        for (p in listOf(Press.Play, Press.Pause)) {
            assertEquals(listOf(Way.Command, Way.Key, Way.Button, Way.Headset), Skip.ways(p, announced = true, button = true, custom = false))
            assertEquals(listOf(Way.Button, Way.Command, Way.Key, Way.Headset), Skip.ways(p, announced = true, button = true, custom = false, learned = Way.Button))
        }
    }

    @Test
    fun knowsTheButtons() {
        fun only(press: Press, vararg labels: String) = labels.forEach { s ->
            for (p in Press.entries) assertEquals("$s means $p", p == press, Skip.means(p, s))
        }
        only(Press.Next, "Next", "Skip to next track", "Nächster Titel", "下一首", "com.example.ACTION_NEXT", "Play next")
        only(Press.Previous, "Previous", "Vorheriger Titel", "上一首", "prev")
        only(Press.Play, "Play", "Resume", "Wiedergabe", "Abspielen", "播放", "com.example.ACTION_PLAY play")
        only(Press.Pause, "Pause", "Anhalten", "暂停", "com.example.ACTION_PAUSE")
        for (s in listOf("Like", "Forward 15 seconds", "Shuffle", "Add to playlist", "Playback speed", "Wiedergabeliste", "Paused devices"))
            for (p in Press.entries) assertFalse("$s is not $p", Skip.means(p, s))
        assertTrue(Skip.means(Press.Play, "Play/Pause") && Skip.means(Press.Pause, "Play/Pause"))
    }

    @Test
    fun seesWhetherItHelped() {
        val before = Moment("A", 40_000)
        for (p in listOf(Press.Next, Press.Previous)) {
            assertFalse(Skip.worked(p, before, Moment("A", 41_700)))
            assertTrue(Skip.worked(p, before, Moment("B", 200)))
            assertTrue("starts over", Skip.worked(p, before, Moment("A", 300)))
            assertTrue("is loading", Skip.worked(p, before, Moment("A", 40_000, changing = true)))
        }
        val paused = Moment("A", 40_000, playing = false)
        assertTrue(Skip.worked(Press.Pause, before, paused))
        assertFalse("still plays", Skip.worked(Press.Pause, before, Moment("A", 40_900)))
        assertTrue(Skip.worked(Press.Play, paused, before))
        assertTrue("is loading", Skip.worked(Press.Play, paused, Moment("A", 40_000, changing = true, playing = false)))
        assertFalse("still silent", Skip.worked(Press.Play, paused, paused))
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
