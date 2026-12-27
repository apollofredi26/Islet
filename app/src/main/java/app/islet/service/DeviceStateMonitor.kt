package app.islet.service

import androidx.core.content.ContextCompat
import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.media.AudioRecordingConfiguration
import android.net.ConnectivityManager
import android.net.Network
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import app.islet.core.AirplaneAlert
import app.islet.core.HotspotActivity
import app.islet.core.IslandHub
import app.islet.core.NetworkAlert
import app.islet.core.PrivacyState
import app.islet.core.Detail
import app.islet.data.SettingsStore

/** Aeroplane mode, internet, hotspot and the microphone / camera indicator. */
class DeviceStateMonitor(private val context: Context) {
    private val handler = Handler(Looper.getMainLooper())
    private val connectivity = context.getSystemService(ConnectivityManager::class.java)
    private val audio = context.getSystemService(AudioManager::class.java)
    private val camera = context.getSystemService(CameraManager::class.java)
    private val keyguard = context.getSystemService(KeyguardManager::class.java)

    private var offline = false

    /** Someone saw that the connection was gone. Only then it is worth saying that it is back. */
    private var told = false
    private val reportOffline = Runnable {
        if (airplaneOn()) return@Runnable
        offline = true
        told = !IslandHub.asleep && SettingsStore.current.network
        if (told && SettingsStore.current.on(Detail.NetLost)) IslandHub.showAlert(NetworkAlert(online = false))
    }

    private val camerasInUse = HashSet<String>()
    private var recording = false
    private val publishPrivacy = Runnable {
        // While the phone is locked the front camera only runs to look for a face.
        val cam = camerasInUse.isNotEmpty() && !keyguard.isKeyguardLocked
        IslandHub.privacy.value = PrivacyState(microphone = recording, camera = cam)
    }

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context, intent: Intent) {
            when (intent.action) {
                Intent.ACTION_AIRPLANE_MODE_CHANGED ->
                    if (SettingsStore.current.airplane) IslandHub.showAlert(AirplaneAlert(intent.getBooleanExtra("state", airplaneOn())))
                HOTSPOT_CHANGED -> when (intent.getIntExtra("wifi_state", 0)) {
                    HOTSPOT_ON -> IslandHub.put(HotspotActivity(open = ::openHotspotSettings))
                    HOTSPOT_OFF, HOTSPOT_STOPPING -> IslandHub.remove("hotspot")
                }
            }
        }
    }

    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            handler.removeCallbacks(reportOffline)
            if (offline) {
                offline = false
                if (told && SettingsStore.current.network && SettingsStore.current.on(Detail.NetBack)) IslandHub.showAlert(NetworkAlert(online = true))
            }
        }

        override fun onLost(network: Network) {
            // Switching between Wi-Fi and mobile data leaves a short gap that nobody wants to hear about.
            handler.removeCallbacks(reportOffline)
            handler.postDelayed(reportOffline, OFFLINE_AFTER_MS)
        }
    }

    private val recordingCallback = object : AudioManager.AudioRecordingCallback() {
        override fun onRecordingConfigChanged(configs: List<AudioRecordingConfiguration>) {
            recording = configs.any { !it.isClientSilenced }
            schedulePrivacy()
        }
    }

    private val cameraCallback = object : CameraManager.AvailabilityCallback() {
        override fun onCameraUnavailable(cameraId: String) {
            camerasInUse += cameraId
            schedulePrivacy()
        }

        override fun onCameraAvailable(cameraId: String) {
            camerasInUse -= cameraId
            schedulePrivacy()
        }
    }

    private fun schedulePrivacy() {
        handler.removeCallbacks(publishPrivacy)
        handler.postDelayed(publishPrivacy, 250)
    }

    fun start() {
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_AIRPLANE_MODE_CHANGED)
            addAction(HOTSPOT_CHANGED)
        }
        ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_EXPORTED)
        runCatching { connectivity.registerDefaultNetworkCallback(networkCallback, handler) }
        runCatching { audio.registerAudioRecordingCallback(recordingCallback, handler) }
        runCatching { camera.registerAvailabilityCallback(cameraCallback, handler) }
        recording = audio.activeRecordingConfigurations.isNotEmpty()
        schedulePrivacy()
    }

    fun stop() {
        handler.removeCallbacksAndMessages(null)
        runCatching { context.unregisterReceiver(receiver) }
        runCatching { connectivity.unregisterNetworkCallback(networkCallback) }
        runCatching { audio.unregisterAudioRecordingCallback(recordingCallback) }
        runCatching { camera.unregisterAvailabilityCallback(cameraCallback) }
        IslandHub.privacy.value = PrivacyState()
        IslandHub.remove("hotspot")
    }

    private fun airplaneOn() = Settings.Global.getInt(context.contentResolver, Settings.Global.AIRPLANE_MODE_ON, 0) == 1

    private fun openHotspotSettings() {
        for (action in listOf("android.settings.TETHER_SETTINGS", Settings.ACTION_WIRELESS_SETTINGS)) {
            if (runCatching { context.startActivity(Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess) return
        }
    }

    companion object {
        /** Not public API, but broadcast by every Android version so far. */
        private const val HOTSPOT_CHANGED = "android.net.wifi.WIFI_AP_STATE_CHANGED"
        private const val HOTSPOT_STOPPING = 10
        private const val HOTSPOT_OFF = 11
        private const val HOTSPOT_ON = 13
        private const val OFFLINE_AFTER_MS = 3_500L
    }
}
