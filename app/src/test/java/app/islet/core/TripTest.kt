package app.islet.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TripTest {
    private val maps = "com.google.android.apps.maps"

    @Test
    fun readsASubwayRide() {
        val t = TripParser.parse(maps, listOf("Aussteigen: Stadtmitte", "U2 Richtung Pankow · 3 Haltestellen", "18 min · Ankunft 14:26"))
        assertEquals(TravelMode.Transit, t.mode)
        assertEquals("U2", t.line)
        assertEquals(LineKind.Subway, t.kind)
        assertEquals("Pankow", t.direction)
        assertEquals(3, t.stopsLeft)
        assertEquals(StopAction.Exit, t.action)
        assertEquals("Stadtmitte", t.stop)
        assertEquals(18, t.minutes)
        assertEquals("14:26", t.arrival)
        assertNull(t.departure)
    }

    @Test
    fun readsADeparture() {
        val t = TripParser.parse("de.hafas.android.db", listOf("ICE 577 → München Hbf", "Abfahrt 14:05 +3 · Gleis 8 · in 6 Min", "Ankunft 18:12 · 4 h 7 min"))
        assertEquals("ICE 577", t.line)
        assertEquals(LineKind.LongDistance, t.kind)
        assertEquals("München Hbf", t.direction)
        assertEquals("14:05", t.departure)
        assertEquals("8", t.platform)
        assertEquals(3, t.delay)
        assertEquals(6, t.departsIn)
        assertEquals("18:12", t.arrival)
        assertEquals(247, t.minutes)
    }

    @Test
    fun readsEnglishAndSplitVerbs() {
        val t = TripParser.parse(maps, listOf("Get off at Union Square", "2 stops · Bus 14 towards Downtown", "ETA 9:41"))
        assertEquals("14", t.line)
        assertEquals(LineKind.Bus, t.kind)
        assertEquals("Union Square", t.stop)
        assertEquals(2, t.stopsLeft)
        assertEquals("9:41", t.arrival)
        assertEquals("Alexanderplatz", TripParser.parse(maps, listOf("Steig an der Haltestelle Alexanderplatz aus", "S7")).stop)
        assertEquals(1, TripParser.parse(maps, listOf("Nächste Haltestelle: Zoo", "S7")).stopsLeft)
    }

    @Test
    fun tellsWalkingFromDriving() {
        assertEquals(TravelMode.Walk, TripParser.parse(maps, listOf("80 m", "Rechts abbiegen auf Lindenallee", "12 min · 950 m · 14:32")).mode)
        assertEquals(TravelMode.Drive, TripParser.parse(maps, listOf("350 m", "Rechts abbiegen auf Lindenallee", "12 min · 7,4 km · 14:32")).mode)
        assertEquals(TravelMode.Drive, TripParser.parse(maps, listOf("2 km", "Ausfahrt 14 nehmen")).mode)
        assertEquals(TravelMode.Unknown, TripParser.parse(maps, listOf("350 m", "Rechts abbiegen auf Lindenallee")).mode)
        val t = TripParser.parse(maps, listOf("350 m", "Rechts abbiegen auf Lindenallee", "12 min · 7,4 km · 14:32"))
        assertEquals("14:32", t.arrival)
        assertEquals(12, t.minutes)
        assertEquals(7400f, t.meters!!, 1f)
    }

    @Test
    fun readsARide() {
        val t = TripParser.parse("com.ubercab", listOf("Abholung in 4 Min.", "Toyota Corolla · B-RD 4821", "Jonas"))
        assertEquals(TravelMode.Ride, t.mode)
        assertEquals(4, t.departsIn)
        assertEquals("B-RD 4821", t.plate)
    }

    @Test
    fun sensesThePaceFromTheCountdown() {
        val s = TravelSense()
        assertEquals(TravelMode.Unknown, s.refine("a", TravelMode.Unknown, 200f, 0))
        assertEquals(TravelMode.Walk, s.refine("a", TravelMode.Unknown, 180f, 15_000))
        assertEquals(TravelMode.Walk, s.refine("a", TravelMode.Unknown, 400f, 20_000))
        assertEquals(TravelMode.Unknown, s.refine("b", TravelMode.Unknown, 500f, 0))
        assertEquals(TravelMode.Drive, s.refine("b", TravelMode.Unknown, 400f, 8_000))
        // Waiting at a red light doesn't turn a driver into a pedestrian.
        assertEquals(TravelMode.Drive, s.refine("b", TravelMode.Unknown, 380f, 60_000))
    }
}
