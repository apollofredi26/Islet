package app.islet

import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.os.Process
import android.service.notification.StatusBarNotification
import app.islet.core.ActionRole
import app.islet.core.CallActivity
import app.islet.service.HangUp
import app.islet.service.HangUp.Way
import app.islet.service.NotificationParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** Which notifications are a call, and how it ends. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "en-rUS")
class CallTest {
    private val context: Context = RuntimeEnvironment.getApplication()
    private val tap = PendingIntent.getActivity(context, 0, Intent("x"), PendingIntent.FLAG_IMMUTABLE)

    private fun parse(pkg: String = "com.samsung.android.incallui", build: Notification.Builder.() -> Unit): Any? {
        val n = Notification.Builder(context, "calls").setSmallIcon(android.R.drawable.ic_menu_call).setCategory(Notification.CATEGORY_CALL)
            .setContentTitle("Mila Summers").setContentIntent(tap).apply(build).build()
        @Suppress("DEPRECATION")
        val sbn = StatusBarNotification(pkg, pkg, 1, null, 10_123, 0, 0, n, Process.myUserHandle(), System.currentTimeMillis())
        return NotificationParser.parse(context, sbn)
    }

    private fun roles(a: Any?) = (a as CallActivity).actions.map { it.role }

    @Test
    fun aRunningCallCanAlwaysBeEnded() {
        assertEquals("the phone app has no button", listOf(ActionRole.HangUp), roles(parse { setOngoing(true) }))
        val own = parse { setOngoing(true).addAction(Notification.Action.Builder(null, "End call", tap).build()) }
        assertEquals("one button, not two", listOf(ActionRole.HangUp), roles(own))
        context.getSystemService(AudioManager::class.java).mode = AudioManager.MODE_IN_CALL
        assertEquals(listOf(ActionRole.HangUp), roles(parse("com.example.phone") { setOngoing(true) }))
    }

    @Test
    fun aCallOverTheInternetOnlyHasTheButtonsOfItsApp() {
        assertTrue(roles(parse("com.example.chat") { setOngoing(true) }).isEmpty())
    }

    @Test
    fun whatIsOverIsNoCall() {
        assertNull(parse { setContentText("Call ended") })
        assertNull(parse("com.example.chat") { setContentText("Missed voice call") })
    }

    @Test
    fun endsPhoneCallsDirectlyButNeverAnswersASecondOne() {
        assertEquals(Way.Direct, HangUp.way(phoneCall = true, direct = true, ringing = false, own = true))
        assertEquals(Way.Direct, HangUp.way(phoneCall = true, direct = true, ringing = false, own = false))
        assertEquals("the headset button would answer", Way.Own, HangUp.way(phoneCall = true, direct = true, ringing = true, own = true))
        assertEquals(Way.Open, HangUp.way(phoneCall = true, direct = true, ringing = true, own = false))
        assertEquals("over the internet", Way.Own, HangUp.way(phoneCall = false, direct = true, ringing = false, own = true))
        assertEquals("service is off", Way.Own, HangUp.way(phoneCall = true, direct = false, ringing = false, own = true))
    }
}
