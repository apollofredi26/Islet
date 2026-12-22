package app.islet.service

import app.islet.R
import app.islet.core.Texts
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.MediaRouter2
import android.media.session.MediaController
import android.media.session.MediaSession
import android.os.Build
import app.islet.core.AudioOutput
import app.islet.core.OutputType

/** Where the music plays, and the way to Android's own output switcher. */
object AudioOutputs {
    private val MEDIA = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build()

    fun current(context: Context, controller: MediaController?): AudioOutput {
        if (controller?.playbackInfo?.playbackType == MediaController.PlaybackInfo.PLAYBACK_TYPE_REMOTE) return AudioOutput(Texts.get(R.string.cast), OutputType.Cast)
        val audio = context.getSystemService(AudioManager::class.java)
        val device = if (Build.VERSION.SDK_INT >= 33) {
            runCatching { audio.getAudioDevicesForAttributes(MEDIA).firstOrNull() }.getOrNull()
        } else {
            audio.getDevices(AudioManager.GET_DEVICES_OUTPUTS).firstOrNull { typeOf(it) != OutputType.Phone }
        }
        val type = device?.let(::typeOf) ?: OutputType.Phone
        if (type == OutputType.Phone) return AudioOutput(Texts.get(R.string.this_phone), OutputType.Phone)
        return AudioOutput(device?.productName?.toString()?.takeIf { it.isNotBlank() } ?: Texts.get(R.string.headphones), type)
    }

    private fun typeOf(d: AudioDeviceInfo): OutputType = when (d.type) {
        AudioDeviceInfo.TYPE_BUILTIN_SPEAKER, AudioDeviceInfo.TYPE_BUILTIN_EARPIECE, AudioDeviceInfo.TYPE_BUILTIN_SPEAKER_SAFE,
        AudioDeviceInfo.TYPE_TELEPHONY -> OutputType.Phone
        AudioDeviceInfo.TYPE_BLE_SPEAKER, AudioDeviceInfo.TYPE_HDMI, AudioDeviceInfo.TYPE_LINE_ANALOG, AudioDeviceInfo.TYPE_DOCK -> OutputType.Speaker
        AudioDeviceInfo.TYPE_REMOTE_SUBMIX, AudioDeviceInfo.TYPE_IP -> OutputType.Cast
        else -> OutputType.Headphones
    }

    fun openSwitcher(context: Context, packageName: String, token: MediaSession.Token) {
        // Android 17 can open its switcher for any media session.
        val shown = Build.VERSION.SDK_INT >= 37 &&
            runCatching { MediaRouter2.getInstance(context).showSystemOutputSwitcher(token) }.getOrDefault(false)
        if (shown) return
        // The dialog SystemUI opens for the button in its own media player.
        runCatching {
            context.sendBroadcast(
                Intent("com.android.systemui.action.LAUNCH_MEDIA_OUTPUT_DIALOG")
                    .setPackage("com.android.systemui")
                    .putExtra("package_name", packageName)
            )
        }
    }
}
