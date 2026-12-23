package app.islet

import app.islet.data.IslandSettings
import app.islet.ui.Updates
import app.islet.ui.WhatsNew
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdatesTest {
    private val day = 24L * 3_600_000
    private val now = 1_800_000_000_000L

    @Test
    fun remindsAfterThreeWeeks() {
        val s = Updates.started(IslandSettings(), version = 3, now = now)
        assertFalse(Updates.due(s, now))
        assertFalse(Updates.due(s, now + 20 * day))
        assertTrue(Updates.due(s, now + 21 * day))
        assertFalse(Updates.due(s.copy(updateReminder = false), now + 90 * day))
        assertFalse("never before the first start is known", Updates.due(IslandSettings(), now))
    }

    @Test
    fun startsAgainWithEveryVersion() {
        val s = Updates.started(IslandSettings(), version = 3, now = now)
        assertEquals(s, Updates.started(s, version = 3, now = now + 5 * day))
        assertFalse(Updates.due(Updates.started(s, version = 4, now = now + 40 * day), now + 41 * day))
        assertEquals("clock set back", now - day, Updates.started(s, version = 3, now = now - day).updateLookedAt)
    }

    /** Every version shows once what is new. Fails until the page in WhatsNew.kt is about the current version. */
    @Test
    fun everyVersionHasItsPage() = assertEquals(BuildConfig.VERSION_NAME, WhatsNew.VERSION)
}
