package app.islet.core

import app.islet.data.IslandSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ChargeTest {
    @Test
    fun readsPowerInMicroampereWithEitherSign() {
        assertEquals(23, PowerMeter().add(5_300_000, 4_300, 50))
        assertEquals(23, PowerMeter().add(-5_300_000, 4_300, 50))
        // Almost full: a trickle rounds down to nothing.
        assertNull(PowerMeter().add(60_000, 4_400, 99))
    }

    @Test
    fun readsPhonesThatReportMilliampere() {
        assertEquals(17, PowerMeter().add(4_000, 4_200, 50))
        val m = PowerMeter()
        assertEquals(9, m.add(2_000_000, 4_300, 50))
        // The unit is known by now, so a small reading is a small current.
        assertTrue((m.add(5_000, 4_300, 50) ?: 0) < 9)
    }

    @Test
    fun ignoresNonsense() {
        assertNull(PowerMeter().add(Long.MIN_VALUE, 4_300, 50))
        assertNull(PowerMeter().add(Int.MIN_VALUE.toLong(), 4_300, 50))
        assertNull(PowerMeter().add(5_000_000, 0, 50))
        assertNull(PowerMeter().add(0, 4_300, 50))
        assertNull(PowerMeter().add(90_000_000, 4_300, 50))
    }

    @Test
    fun noticesEveryNewTrackOnce() {
        val t = TrackSense()
        assertFalse("the first song only sets the start", t.isNew("One", true, 200_000, 0, 1_000))
        assertFalse(t.isNew("One", true, 200_000, 5_000, 6_000))
        assertFalse("not while it is still loading", t.isNew("Two", false, 180_000, 0, 7_000))
        assertTrue(t.isNew("Two", true, 180_000, 0, 7_500))
        assertFalse(t.isNew("Two", true, 180_000, 100, 7_600))
        assertFalse(t.isNew("", true, 0, 0, 7_700))
        assertTrue(t.isNew("One", true, 200_000, 0, 9_000))
    }

    @Test
    fun lyricsInTheTitleAreNotANewTrack() {
        val t = TrackSense()
        t.isNew("Song", true, 200_000, 10_000, 1_000)
        assertFalse(t.isNew("first line", true, 200_000, 14_000, 5_000))
        assertFalse(t.isNew("second line", true, 200_000, 18_100, 9_000))
        assertTrue(t.isNew("Next", true, 200_000, 0, 12_000))
    }

    @Test
    fun chargingOnlyShowsIfItIsSwitchedOnAndGivesWayToEverythingElse() {
        val c = ChargingActivity(64, false, ChargeState.Charging, 23, 31, 38, 0, null)
        fun scene(all: List<LiveActivity>, s: IslandSettings) = SceneBuilder.build(all, null, UiFlags(), s, 1) { 0L }
        assertEquals(IslandScene.Idle, scene(listOf(c), IslandSettings()))
        assertEquals(IslandScene.Compact(c, emptyList()), scene(listOf(c), IslandSettings(chargingIsland = true)))
        val hotspot = HotspotActivity(null)
        assertEquals(IslandScene.Compact(hotspot, listOf(c)), scene(listOf(c, hotspot), IslandSettings(chargingIsland = true)))
        assertTrue(c.fast)
        assertFalse(c.copy(watts = 9).fast)
    }
}
