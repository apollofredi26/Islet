package app.islet

import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.res.Resources
import android.os.Bundle
import android.os.Process
import android.os.SystemClock
import android.service.notification.StatusBarNotification
import android.widget.RemoteViews
import app.islet.core.ActionRole
import app.islet.core.TimerActivity
import app.islet.service.NotificationParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** The timers and stopwatches of apps that write them down in their own way. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31, 36], qualifiers = "en-rUS")
class TimerReadTest {
    private val context: Context = RuntimeEnvironment.getApplication()
    private val tap = PendingIntent.getActivity(context, 0, Intent("x"), PendingIntent.FLAG_IMMUTABLE)
    private val now = System.currentTimeMillis()
    private val minute = 60_000L

    private fun read(pkg: String, channel: String, title: String, vararg buttons: String, more: Notification.Builder.() -> Unit): TimerActivity? {
        val n = Notification.Builder(context, channel).setSmallIcon(android.R.drawable.ic_menu_recent_history).setContentTitle(title).setOngoing(true)
            .apply { buttons.forEach { addAction(Notification.Action.Builder(null, it, tap).build()) } }.apply(more).build()
        @Suppress("DEPRECATION")
        return NotificationParser.parse(context, StatusBarNotification(pkg, pkg, 1, null, 10_123, 0, 0, n, Process.myUserHandle(), now)) as TimerActivity?
    }

    private fun roles(a: TimerActivity?) = a!!.actions.map { it.role }

    // ---- Lucid Alarm: "stopwatch" for everything, the time as text ----

    private fun lucid(title: String, vararg buttons: String, more: Notification.Builder.() -> Unit) =
        read("com.lucid.alarm", if (title == "Stopwatch") "lucid_stopwatch_nowbar" else "lucid_timer_nowbar", title, *buttons) { setCategory(Notification.CATEGORY_STOPWATCH).more() }

    @Test
    fun aTimerInTheStopwatchCategoryCountsDown() {
        val a = lucid("Timer", "Cancel", "Pause") { setContentText("05:32").setWhen(now + 5 * minute).setUsesChronometer(true).setChronometerCountDown(true) }!!
        assertTrue(a.countDown && a.running)
        assertEquals("5:00", a.display(now))
        assertEquals(listOf(ActionRole.Stop, ActionRole.Pause), roles(a))
        val own = lucid("Pasta", "Cancel", "Pause") { setWhen(now + minute).setUsesChronometer(true) }!!
        assertEquals("the end is still to come, so it counts down", "1:00", own.display(now))
        val paused = lucid("Timer", "Cancel", "Resume") { setContentText("04:10") }!!
        assertTrue("still a timer", paused.countDown)
        assertEquals("4:10", paused.display())
    }

    @Test
    fun aStopwatchThatOnlyWritesItsTimeRuns() {
        val a = lucid("Stopwatch", "Lap", "Stop") { setContentText("15:44") }!!
        assertTrue(a.running && !a.countDown)
        assertEquals("15:44", a.display())
        assertEquals("Stop only pauses here", listOf(ActionRole.Lap, ActionRole.Pause), roles(a))
        assertEquals("1:02:03", lucid("Stopwatch", "Lap", "Stop") { setContentText("1:02:03") }!!.display())
        val paused = lucid("Stopwatch", "Cancel", "Resume") { setContentText("15:50") }!!
        assertFalse(paused.running || paused.countDown)
        assertEquals("15:50", paused.display())
        assertNull("no time at all", lucid("Stopwatch", "Lap", "Stop") {})
        val reset = lucid("Stopwatch", "Cancel", "Start") { setContentText("00:00") }!!
        assertEquals("back to zero on purpose", "0:00", reset.after(paused).display())
    }

    @Test
    fun theSecondsDontStumble() {
        fun at(start: Long, running: Boolean = true) = TimerActivity("n:1", "x", "Stopwatch", false, running, start, null, emptyList(), null, rough = true)
        assertEquals("a late text", now, at(now + 900).after(at(now)).baseWallTime)
        assertEquals("a better one", now, at(now).after(at(now + 900)).baseWallTime)
        assertEquals("started again", now + 5_000, at(now + 5_000).after(at(now)).baseWallTime)
        assertEquals("was paused", now + 900, at(now + 900).after(at(now, running = false)).baseWallTime)
    }

    // ---- Samsung's clock: the time is in a view for the Now Bar ----

    private fun view(base: Long, countDown: Boolean, running: Boolean, text: String? = null): RemoteViews {
        val res = Resources.getSystem()
        val id = res.getIdentifier("chronometer", "id", "android")
        return RemoteViews("android", res.getIdentifier("notification_template_part_chronometer", "layout", "android")).apply {
            setChronometer(id, base, null, running)
            setChronometerCountDown(id, countDown)
            if (text != null) setTextViewText(id, text)
        }
    }

    private fun samsung(title: String, view: RemoteViews?, vararg buttons: String, more: Notification.Builder.() -> Unit = {}) =
        read("com.sec.android.app.clockpackage", "notification_channel_" + title.lowercase(), title, *buttons) {
            more()
            addExtras(Bundle().apply {
                if (view != null) putParcelable("android.ongoingActivityNoti.chronometerRemoteView", view)
                putString("android.ongoingActivityNoti.chronometerRemoteViewTag", title.lowercase() + "_ongoing_activity_chronometer")
                putString("android.ongoingActivityNoti.primaryInfo", title)
                putString("android.ongoingActivityNoti.secondaryInfo", "15 m / 14:36")
            })
        }

    @Test
    fun samsungsTimerIsRead() {
        val el = SystemClock.elapsedRealtime()
        val a = samsung("Timer", view(el + 15 * minute, countDown = true, running = true), "Cancel", "Pause") { setWhen(now) }!!
        assertTrue(a.running && a.countDown)
        assertEquals("15:00", a.display(System.currentTimeMillis()))
        assertEquals("Timer", a.label)
        for (flag in listOf(true, false)) {
            val paused = samsung("Timer", view(el, flag, running = false, text = "12:07"), "Cancel", "Resume")!!
            assertTrue(!paused.running && paused.countDown)
            assertEquals("12:07", paused.display())
        }
    }

    @Test
    fun samsungsStopwatchIsRead() {
        val el = SystemClock.elapsedRealtime()
        val a = samsung("Stopwatch", view(el - 75_000, countDown = false, running = true), "Lap", "Stop") { setContentText("00:00:00").setWhen(now - 75_000) }!!
        assertTrue(a.running && !a.countDown)
        assertEquals("1:15", a.display(System.currentTimeMillis()))
        assertEquals(listOf(ActionRole.Lap, ActionRole.Pause), roles(a))
        val blind = samsung("Stopwatch", null, "Lap", "Stop") { setContentText("00:00:00").setWhen(now - 75_000) }!!
        assertEquals("without the view its start helps", "1:15", blind.display(now))
    }

    @Test
    fun aPauseWithoutATimeStopsAtWhatWasShown() {
        val el = SystemClock.elapsedRealtime()
        val before = samsung("Timer", view(el + 5 * minute, countDown = true, running = true), "Cancel", "Pause")!!
        val paused = samsung("Timer", null, "Cancel", "Resume")!!
        assertEquals("–:––", paused.display())
        assertEquals("4:00", paused.after(before, before.baseWallTime - 4 * minute).display())
        assertEquals("the next one too", "4:00", paused.after(paused.after(before, before.baseWallTime - 4 * minute)).display())
        val empty = samsung("Timer", view(el, countDown = true, running = false, text = "00:00"), "Cancel", "Resume")!!
        assertEquals("4:00", empty.after(before, before.baseWallTime - 4 * minute).display())
        val written = samsung("Timer", view(el, countDown = true, running = false, text = "03:59"), "Cancel", "Resume")!!
        assertEquals("the app knows better", "3:59", written.after(before).display())
        val back = samsung("Timer", view(el, countDown = true, running = false, text = "00:01"), "Cancel", "Resume")!!
        assertEquals("its clock already went back", "4:00", back.after(before, before.baseWallTime - 4 * minute).display())
        assertEquals("4:00", back.after(back.after(before, before.baseWallTime - 4 * minute)).display())
    }

    @Test
    fun theOthersStayAsTheyWere() {
        val el = SystemClock.elapsedRealtime()
        val clock = "com.google.android.deskclock"
        val timer = read(clock, "Timers", "Tea", "Pause", "+1:00") { setCustomContentView(view(el + 3 * minute, countDown = true, running = true)) }!!
        assertTrue(timer.countDown && timer.running)
        assertEquals("3:00", timer.display(System.currentTimeMillis()))
        val watch = read(clock, "Stopwatch", "Stopwatch", "Pause", "Lap") { setCustomContentView(view(el - minute, countDown = false, running = true)) }!!
        assertFalse(watch.countDown)
        assertEquals("1:00", watch.display(System.currentTimeMillis()))
        assertEquals(listOf(ActionRole.Pause, ActionRole.Lap), roles(watch))
        assertNull("only announced", read(clock, "Upcoming alarms", "Upcoming alarm", "Dismiss") { setContentText("7:30") })
    }
}
