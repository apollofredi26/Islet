package app.islet.service

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.telecom.TelecomManager
import app.islet.core.CallActivity
import app.islet.core.IslandHub

/**
 * Ends a running call. The button in the notification of the phone app is not reliable: some phone apps have
 * none, others open their own screen first. Android can end a phone call directly, just like the button on a
 * headset, and needs no further permission for it. Calls over the internet end with the button of their app.
 */
object HangUp {
    /** Set while the accessibility service is running. */
    var service: AccessibilityService? = null
    private val handler = Handler(Looper.getMainLooper())

    enum class Way { Direct, Own, Open }

    /** [ringing]: a second call is waiting. The headset button would answer that one, so it is out of the question then. */
    fun way(phoneCall: Boolean, direct: Boolean, ringing: Boolean, own: Boolean): Way = when {
        phoneCall && direct && !ringing -> Way.Direct
        own -> Way.Own
        else -> Way.Open
    }

    /** Whether to offer the button although the app has none itself. */
    fun possible(context: Context, pkg: String): Boolean =
        inPhoneCall(context) || pkg.contains("incallui") || pkg == context.getSystemService(TelecomManager::class.java)?.defaultDialerPackage

    fun press(context: Context, key: String, own: (() -> Unit)?, open: (() -> Unit)?) {
        val call = IslandHub[key] as? CallActivity
        val ringing = IslandHub.activities.value.values.any { it is CallActivity && it.incoming }
        when (way(inPhoneCall(context), service != null, ringing, own != null)) {
            Way.Direct -> {
                service?.performGlobalAction(AccessibilityService.GLOBAL_ACTION_KEYCODE_HEADSETHOOK)
                handler.postDelayed({
                    // Only if it is still the same call. With two calls the other one has its turn now.
                    if (inPhoneCall(context) && same(call, IslandHub[key] as? CallActivity)) (own ?: open)?.invoke()
                }, CHECK_MS)
            }
            Way.Own -> own?.invoke()
            Way.Open -> open?.invoke()
        }
    }

    private fun same(a: CallActivity?, b: CallActivity?) =
        a != null && b != null && !b.incoming && a.caller == b.caller && a.startedAt == b.startedAt

    private fun inPhoneCall(context: Context) = context.getSystemService(AudioManager::class.java).mode == AudioManager.MODE_IN_CALL

    private const val CHECK_MS = 1_200L
}
