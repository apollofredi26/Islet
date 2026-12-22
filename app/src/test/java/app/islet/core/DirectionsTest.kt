package app.islet.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DirectionsTest {
    @Test
    fun readsDistances() {
        assertEquals(350f, Directions.meters("350 m · Lindenallee")!!, 0.1f)
        assertEquals(1200f, Directions.meters("In 1,2 km rechts abbiegen")!!, 0.1f)
        assertEquals(152.4f, Directions.meters("500 ft")!!, 0.1f)
        assertEquals(804.5f, Directions.meters("0.5 mi")!!, 0.1f)
        assertNull(Directions.meters("Ankunft 14:20 Uhr"))
        assertNull(Directions.meters("Tempo 50 km/h"))
        assertNull(Directions.meters("3 min"))
    }

    @Test
    fun readsTurns() {
        assertEquals(1f, Directions.turn("Rechts abbiegen auf Lindenallee")!!, 0f)
        assertEquals(-1f, Directions.turn("Turn left onto Main St")!!, 0f)
        assertEquals(0.5f, Directions.turn("Leicht rechts halten")!!, 0f)
        assertEquals(-1.3f, Directions.turn("Scharf links")!!, 0f)
        assertEquals(0f, Directions.turn("Weiter auf A7")!!, 0f)
        assertNull(Directions.turn("Rechtsanwalt-Müller-Straße"))
        assertNull(Directions.turn("Lindenallee"))
    }
}
