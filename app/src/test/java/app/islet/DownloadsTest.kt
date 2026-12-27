package app.islet

import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.res.Resources
import android.os.Process
import android.service.notification.StatusBarNotification
import android.widget.RemoteViews
import app.islet.core.LiveActivity
import app.islet.core.LiveUpdateActivity
import app.islet.core.TimerActivity
import app.islet.service.NotificationParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** Downloads that don't use the bar of the notification, and timers that have nothing left to count. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31, 36], qualifiers = "en-rUS")
class DownloadsTest {
    private val context: Context = RuntimeEnvironment.getApplication()
    private val now = System.currentTimeMillis()

    private fun read(pkg: String = "some.loader", channel: String = "c", ongoing: Boolean = true, more: Notification.Builder.() -> Unit): LiveActivity? {
        val n = Notification.Builder(context, channel).setSmallIcon(android.R.drawable.stat_sys_download).setContentTitle("movie.mp4").setOngoing(ongoing).apply(more).build()
        @Suppress("DEPRECATION")
        return NotificationParser.parse(context, StatusBarNotification(pkg, pkg, 1, null, 10_123, 0, 0, n, Process.myUserHandle(), now))
    }

    private fun share(a: LiveActivity?) = (a as LiveUpdateActivity).progress

    @Test
    fun theUsualBar() {
        assertEquals(0.42f, share(read { setProgress(100, 42, false) })!!, 0.001f)
        val unknown = read { setProgress(0, 0, true) } as LiveUpdateActivity
        assertTrue(unknown.indeterminate && unknown.progress == null)
    }

    @Test
    fun notMarkedAsRunning() {
        assertEquals(0.42f, share(read(ongoing = false) { setProgress(100, 42, false) })!!, 0.001f)
        assertNull("done", read(ongoing = false) { setProgress(100, 100, false) })
        assertNull("an ordinary message", read(ongoing = false) { setContentText("You got 50% off") })
        assertNull("a message about a download", read(ongoing = false) { setContentText("Download complete, 100%") })
    }

    @Test
    fun theHeadingOfAGroup() {
        assertEquals(0.5f, share(read { setGroup("g").setGroupSummary(true).setProgress(10, 5, false) })!!, 0.001f)
        assertNull("an empty heading", read { setGroup("g").setGroupSummary(true) })
    }

    @Test
    fun aBarOfItsOwn() {
        val res = Resources.getSystem()
        val layout = listOf("notification_template_progressbar", "notification_template_progress").map { res.getIdentifier(it, "layout", "android") }.first { it != 0 }
        val view = RemoteViews("android", layout)
        view.setProgressBar(res.getIdentifier("progress", "id", "android"), 200, 50, false)
        assertEquals(0.25f, share(read { setCustomContentView(view) })!!, 0.001f)
    }

    @Test
    fun onlyWrittenDown() {
        assertEquals(0.37f, share(read(channel = "downloads") { setContentText("37% - 2.1 MB/s") })!!, 0.001f)
        assertEquals(0.37f, share(read { setContentText("Téléchargement : 37,5 %") })!!, 0.001f)
        assertEquals(0.08f, share(read { setCategory(Notification.CATEGORY_PROGRESS).setContentText("8 %") })!!, 0.001f)
        assertEquals("a speed says it as well", 0.10f, share(read { setContentText("10% · 850 KB/s") })!!, 0.001f)
        assertNull("the battery is no download", read(pkg = "battery.app") { setContentText("Battery 80%, 31°C") })
        assertNull("something that just runs", read { setContentText("Connected") })
    }

    // ---- A missed timer ----

    private val tap = PendingIntent.getActivity(context, 0, Intent("x"), PendingIntent.FLAG_IMMUTABLE)
    private fun clock(ongoing: Boolean, vararg buttons: String, more: Notification.Builder.() -> Unit) = read("com.google.android.deskclock", "Timers", ongoing) {
        setContentTitle("Timer")
        buttons.forEach { addAction(Notification.Action.Builder(null, it, tap).build()) }
        more()
    } as TimerActivity?

    @Test
    fun aMissedTimerIsNoTimer() {
        assertNull("no time at all", clock(false, "Restart", "Reset") { setContentTitle("Missed timer") })
        assertNull("written down", clock(false, "Restart") { setContentTitle("Missed timer").setContentText("0:00") })
        assertNull("still counting", clock(false, "Restart") { setContentTitle("Missed timer").setWhen(now - 60_000).setUsesChronometer(true).setChronometerCountDown(true) })
        assertNull("over the end", clock(false, "Resume") { setContentText("-0:12") })
    }

    @Test
    fun runningAndPausedOnesStay() {
        assertTrue(clock(true, "Pause", "Add 1 min") { setWhen(now + 60_000).setUsesChronometer(true).setChronometerCountDown(true) }!!.running)
        assertEquals("4:10", clock(true, "Resume", "Reset") { setContentText("4:10") }!!.display())
        assertEquals("can be swiped away, but isn't over", "4:10", clock(false, "Resume", "Reset") { setContentText("4:10") }!!.display())
        assertTrue("a running one without a readable time", clock(true, "Pause") {} != null)
        assertTrue(clock(false, "Pause", "Reset") { setWhen(now + 60_000).setUsesChronometer(true).setChronometerCountDown(true) }!!.running)
    }
}
