package app.islet

import app.islet.service.GeminiMonitor
import app.islet.service.GeminiMonitor.Door
import app.islet.service.GeminiMonitor.Kind
import org.junit.Assert.assertEquals
import org.junit.Test

class GeminiTest {
    private val google = GeminiMonitor.GOOGLE_APP

    @Test
    fun theWayOfThePowerButtonComesFirst() {
        assertEquals(listOf(Door.PowerKey, Door.Assist, Door.Command, Door.App), GeminiMonitor.doors(google = true, known = null))
        assertEquals("what worked comes first, once", listOf(Door.Assist, Door.PowerKey, Door.Command, Door.App), GeminiMonitor.doors(google = true, known = Door.Assist))
        assertEquals("another assistant", listOf(Door.PowerKey, Door.Assist, Door.Command), GeminiMonitor.doors(google = false, known = null))
    }

    /** The light may only stay for the assistant itself, not for a helper that opens and closes at once. */
    @Test
    fun aClosedDoorIsNoAssistant() {
        fun kind(name: String, pkg: String = google) = GeminiMonitor.kindOf(pkg, name)
        for (n in listOf(
            "com.google.android.voicesearch.handsfree.HandsFreeActivity",
            "com.google.android.googlequicksearchbox.GoogleAppVoiceAssistEntrypoint",
            "com.google.android.googlequicksearchbox.GoogleAppImplicitActionAssistGateway",
            "com.google.android.apps.search.assistant.surfaces.voice.deeplinks.handlers.gateway.impl.GeminiGatewayActivity",
        )) assertEquals(n, Kind.Door, kind(n))
        assertEquals(Kind.Overlay, kind("android.service.voice.VoiceInteractionSession"))
        assertEquals(Kind.Overlay, kind("android.inputmethodservice.SoftInputWindow"))
        assertEquals(Kind.App, kind("com.google.android.apps.search.assistant.surfaces.voice.robin.main.MainActivity"))
        assertEquals(Kind.App, kind("com.google.android.apps.bard.shellapp.BardEntryPointActivity", GeminiMonitor.GEMINI_APP))
        assertEquals("voice search", Kind.Other, kind("com.google.android.googlequicksearchbox.SearchActivity"))
    }
}
