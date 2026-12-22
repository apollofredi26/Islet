package app.islet

import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Process
import android.service.notification.StatusBarNotification
import app.islet.core.ActionRole
import app.islet.core.CallActivity
import app.islet.core.LineKind
import app.islet.core.LiveActivity
import app.islet.core.LiveUpdateActivity
import app.islet.core.NavigationActivity
import app.islet.core.TravelMode
import app.islet.examples.IslandExamples
import app.islet.service.NotificationParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** The examples in /examples do what the documentation says. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExamplesTest {
    private val context: Context get() = RuntimeEnvironment.getApplication()

    @Suppress("DEPRECATION")
    private fun read(n: Notification): LiveActivity? = NotificationParser.parse(
        context, StatusBarNotification("com.example.app", "com.example.app", 1, null, 10_000, 0, 0, n, Process.myUserHandle(), System.currentTimeMillis()),
    )

    @Test fun delivery() {
        val a = read(IslandExamples.delivery(context, "c", 62)) as LiveUpdateActivity
        assertEquals("Pizza is on its way", a.title)
        assertEquals(0.62f, a.progress!!, 0.001f)
    }

    @Test fun countdown() {
        val end = System.currentTimeMillis() + 180_000
        val a = read(IslandExamples.countdown(context, "c", end)) as LiveUpdateActivity
        assertEquals(end, a.chronoBase)
        assertTrue(a.chronoCountDown)
    }

    @Test fun turn() {
        val a = read(IslandExamples.turn(context, "c")) as NavigationActivity
        assertEquals(350f, a.meters!!, 0.1f)
        assertEquals(1f, a.turn!!, 0f)
        assertEquals(TravelMode.Drive, a.mode)
        assertEquals("14:32", a.trip.arrival)
    }

    @Test fun ride() {
        val a = read(IslandExamples.ride(context, "c", 3)) as NavigationActivity
        assertEquals(TravelMode.Transit, a.mode)
        assertEquals("Q", a.trip.line)
        assertEquals(LineKind.Subway, a.trip.kind)
        assertEquals("Union Square", a.trip.stop)
        assertEquals(3, a.trip.stopsLeft)
        assertEquals("2", a.trip.platform)
        assertEquals("2:26 PM", a.trip.arrival)
    }

    @Test fun call() {
        val tap = PendingIntent.getActivity(context, 0, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val a = read(IslandExamples.call(context, "c", "Mila Summers", tap, tap)) as CallActivity
        assertEquals("Mila Summers", a.caller)
        assertTrue(a.incoming)
        assertEquals(listOf(ActionRole.Decline, ActionRole.Answer), a.actions.map { it.role })
    }
}
