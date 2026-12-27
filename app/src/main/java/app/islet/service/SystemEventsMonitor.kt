package app.islet.service

import androidx.core.content.ContextCompat
import app.islet.R
import app.islet.core.Texts
import android.Manifest
import android.app.KeyguardManager
import android.app.NotificationManager
import android.bluetooth.BluetoothClass
import android.bluetooth.BluetoothDevice
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.os.BatteryManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.view.WindowManager
import app.islet.core.BluetoothAlert
import app.islet.core.BtDeviceType
import app.islet.core.ChargingAlert
import app.islet.core.FlashlightActivity
import app.islet.core.FocusAlert
import app.islet.core.IslandHub
import app.islet.core.RingerAlert
import app.islet.core.ScreenRecordingActivity
import app.islet.core.SoundNews
import app.islet.core.UnlockAlert
import app.islet.core.UnlockStage
import app.islet.core.parcelableCompat
import app.islet.core.Detail
import app.islet.data.SettingsStore
import java.util.function.Consumer

/** Listens to the system events the original island reacts to. */
class SystemEventsMonitor(
    private val context: Context,
    private val onLockChanged: (Boolean) -> Unit,
) {
    private val audio = context.getSystemService(AudioManager::class.java)
    private val notifications = context.getSystemService(NotificationManager::class.java)
    private val camera = context.getSystemService(CameraManager::class.java)
    private val keyguard = context.getSystemService(KeyguardManager::class.java)
    private val windows = context.getSystemService(WindowManager::class.java)
    private val battery = context.getSystemService(BatteryManager::class.java)
    private val power = context.getSystemService(PowerManager::class.java)

    private var lastLevel = -1
    private var sound = SoundNews(-1, false, null)
    private var chargingShownAt = 0L

    /** Wireless pads and weak cables connect several times in a row. One alert is enough. */
    private val reportCharging = Runnable {
        val state = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val plug = state?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0
        val now = SystemClock.elapsedRealtime()
        val wireless = plug == BatteryManager.BATTERY_PLUGGED_WIRELESS
        if ((chargingShownAt == 0L || now - chargingShownAt > CHARGING_AGAIN_MS) && SettingsStore.current.on(if (wireless) Detail.ChargeWireless else Detail.ChargeCable))
            IslandHub.showAlert(ChargingAlert(batteryLevel(), wireless = wireless))
        chargingShownAt = now
    }

    private val reportRinger = Runnable {
        val mode = audio.ringerMode
        val wanted = SettingsStore.current.on(when (mode) { AudioManager.RINGER_MODE_SILENT -> Detail.RingSilent; AudioManager.RINGER_MODE_VIBRATE -> Detail.RingVibrate; else -> Detail.RingLoud })
        if (sound.ringerAlone(focusOn(), SystemClock.elapsedRealtime()) && wanted) IslandHub.showAlert(RingerAlert(mode))
    }

    private fun focusOn(): Boolean = notifications.currentInterruptionFilter.let {
        it != NotificationManager.INTERRUPTION_FILTER_ALL && it != NotificationManager.INTERRUPTION_FILTER_UNKNOWN
    }

    private var wasLocked = false

    // ---- Face unlock -------------------------------------------------------------------------
    // Android has no "face recognised" broadcast. But after a successful face unlock the device
    // is *unlocked* (isDeviceLocked == false) while the lock screen is still showing, so we poll
    // that flag for a moment after the screen turns on.
    private val handler = Handler(Looper.getMainLooper())
    private var scanning = false
    private var scanDeadline = 0L
    private var unlockShown = false
    private val pollUnlock = object : Runnable {
        override fun run() {
            if (!scanning) return
            when {
                !keyguard.isDeviceLocked || !keyguard.isKeyguardLocked -> unlocked()
                SystemClock.elapsedRealtime() > scanDeadline -> {
                    // No face: fold the square back up the same way it opened.
                    stopScan(dismiss = false)
                    IslandHub.replaceAlertInPlace(UnlockAlert(UnlockStage.Closing))
                }
                else -> handler.postDelayed(this, 80)
            }
        }
    }

    private fun startScan() {
        val s = SettingsStore.current
        if (!s.unlock || !s.faceScan || unlockShown) return
        if (!keyguard.isKeyguardLocked || !keyguard.isDeviceLocked) return
        scanning = true
        scanDeadline = SystemClock.elapsedRealtime() + 3_500
        IslandHub.showAlert(UnlockAlert(UnlockStage.Scanning))
        handler.removeCallbacks(pollUnlock)
        handler.postDelayed(pollUnlock, 80)
    }

    private fun stopScan(dismiss: Boolean) {
        val wasScanning = scanning
        scanning = false
        handler.removeCallbacks(pollUnlock)
        if (dismiss && wasScanning) IslandHub.dismissAlertOfType("unlock")
    }

    /** Recognised – morph the scan into the success state (once per wake-up). */
    private fun unlocked() {
        val wasScanning = scanning
        stopScan(dismiss = false)
        if (unlockShown || !SettingsStore.current.unlock) return
        unlockShown = true
        IslandHub.replaceAlertInPlace(UnlockAlert(UnlockStage.Success, direct = !wasScanning))
    }
    private var torchId: String? = null
    private var torchMax = 1
    private var registered = false

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context, intent: Intent) {
            val s = SettingsStore.current
            when (intent.action) {
                Intent.ACTION_BATTERY_CHANGED -> onBattery(intent)
                // The kind of charger is only known a moment after the plug.
                Intent.ACTION_POWER_CONNECTED -> if (s.charging) {
                    handler.removeCallbacks(reportCharging)
                    handler.postDelayed(reportCharging, 220)
                }
                AudioManager.RINGER_MODE_CHANGED_ACTION -> {
                    val mode = intent.getIntExtra(AudioManager.EXTRA_RINGER_MODE, audio.ringerMode)
                    val news = sound.ringer(mode, SystemClock.elapsedRealtime())
                    handler.removeCallbacks(reportRinger)
                    if (!isInitialStickyBroadcast && news && s.ringer) handler.postDelayed(reportRinger, SoundNews.WAIT_MS)
                }
                NotificationManager.ACTION_INTERRUPTION_FILTER_CHANGED -> {
                    val on = focusOn()
                    if (sound.focus(on, SystemClock.elapsedRealtime()) && s.focus) IslandHub.showAlert(FocusAlert(on))
                }
                BluetoothDevice.ACTION_ACL_CONNECTED -> if (s.bluetooth) onBluetoothConnected(intent)
                ACTION_BT_BATTERY -> onBluetoothBattery(intent)
                Intent.ACTION_SCREEN_OFF -> {
                    sound.screen(on = false, SystemClock.elapsedRealtime())
                    IslandHub.setAsleep(true)
                    wasLocked = true
                    unlockShown = false
                    stopScan(dismiss = true)
                    refreshLock()
                }
                Intent.ACTION_SCREEN_ON -> {
                    sound.screen(on = true, SystemClock.elapsedRealtime())
                    IslandHub.setAsleep(false)
                    IslandNotificationListener.onAwake(context)
                    refreshLock()
                    startScan()
                }
                Intent.ACTION_USER_PRESENT -> {
                    IslandHub.setAsleep(false)
                    IslandNotificationListener.onAwake(context)
                    // Fingerprint/PIN – or face unlock we didn't catch while polling.
                    if (wasLocked) unlocked()
                    wasLocked = false
                    refreshLock()
                }
            }
        }
    }

    private val torchCallback = object : CameraManager.TorchCallback() {
        override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
            if (cameraId != torchId) return
            if (enabled) publishTorch(currentTorchLevel(cameraId)) else IslandHub.remove("torch")
        }

        override fun onTorchStrengthLevelChanged(cameraId: String, newStrengthLevel: Int) {
            if (cameraId == torchId && IslandHub["torch"] != null) publishTorch(newStrengthLevel)
        }
    }

    private val recordingCallback = Consumer<Int> { state ->
        onRecording(state == WindowManager.SCREEN_RECORDING_STATE_VISIBLE)
    }

    fun start() {
        val on = power.isInteractive
        sound = SoundNews(audio.ringerMode, focusOn(), if (on) SystemClock.elapsedRealtime() else null)
        IslandHub.setAsleep(!on)
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_BATTERY_CHANGED)
            addAction(Intent.ACTION_POWER_CONNECTED)
            addAction(AudioManager.RINGER_MODE_CHANGED_ACTION)
            addAction(NotificationManager.ACTION_INTERRUPTION_FILTER_CHANGED)
            addAction(BluetoothDevice.ACTION_ACL_CONNECTED)
            addAction(ACTION_BT_BATTERY)
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_USER_PRESENT)
        }
        ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_EXPORTED)
        registered = true

        runCatching {
            torchId = camera.cameraIdList.firstOrNull { id ->
                val c = camera.getCameraCharacteristics(id)
                c.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true &&
                    c.get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_BACK
            }
            torchId?.let { id ->
                if (Build.VERSION.SDK_INT >= 33) {
                    torchMax = camera.getCameraCharacteristics(id)
                        .get(CameraCharacteristics.FLASH_INFO_STRENGTH_MAXIMUM_LEVEL) ?: 1
                }
            }
            camera.registerTorchCallback(context.mainExecutor, torchCallback)
        }

        if (Build.VERSION.SDK_INT >= 35) {
            runCatching {
                val initial = windows.addScreenRecordingCallback(context.mainExecutor, recordingCallback)
                onRecording(initial == WindowManager.SCREEN_RECORDING_STATE_VISIBLE)
            }
        }
        refreshLock()
    }

    fun stop() {
        stopScan(dismiss = false)
        handler.removeCallbacksAndMessages(null)
        IslandHub.setAsleep(false)
        if (registered) runCatching { context.unregisterReceiver(receiver) }
        registered = false
        runCatching { camera.unregisterTorchCallback(torchCallback) }
        if (Build.VERSION.SDK_INT >= 35) runCatching { windows.removeScreenRecordingCallback(recordingCallback) }
        IslandHub.remove("torch")
        IslandHub.remove("screenrec")
    }

    private fun refreshLock() {
        val locked = keyguard.isKeyguardLocked
        if (locked) wasLocked = true
        onLockChanged(locked)
    }

    private fun batteryLevel(): Int = battery.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY).coerceIn(0, 100)

    private fun onBattery(intent: Intent) {
        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
        if (level < 0 || scale <= 0) return
        val pct = level * 100 / scale
        val plugged = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0
        val prev = lastLevel
        lastLevel = pct
        if (prev < 0 || plugged || !SettingsStore.current.lowBattery) return
        val s = SettingsStore.current
        if ((prev > 20 && pct <= 20 && s.on(Detail.Low20)) || (prev > 10 && pct <= 10 && s.on(Detail.Low10))) {
            IslandHub.showAlert(ChargingAlert(pct, low = true))
        }
    }

    private fun hasBluetoothPermission() =
        context.checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED

    private fun onBluetoothConnected(intent: Intent) {
        if (!hasBluetoothPermission()) return
        val device = intent.parcelableCompat<BluetoothDevice>(BluetoothDevice.EXTRA_DEVICE) ?: return
        try {
            val type = when (device.bluetoothClass?.deviceClass) {
                BluetoothClass.Device.AUDIO_VIDEO_LOUDSPEAKER, BluetoothClass.Device.AUDIO_VIDEO_PORTABLE_AUDIO -> BtDeviceType.Speaker
                BluetoothClass.Device.AUDIO_VIDEO_CAR_AUDIO, BluetoothClass.Device.AUDIO_VIDEO_HANDSFREE -> BtDeviceType.Car
                else -> when (device.bluetoothClass?.majorDeviceClass) {
                    BluetoothClass.Device.Major.AUDIO_VIDEO -> BtDeviceType.Headphones
                    BluetoothClass.Device.Major.WEARABLE -> BtDeviceType.Watch
                    else -> return // phones, laptops, keyboards… the original doesn't announce those either
                }
            }
            val wanted = when (type) {
                BtDeviceType.Headphones -> Detail.SoundHeadphones
                BtDeviceType.Speaker -> Detail.SoundSpeaker
                BtDeviceType.Watch -> Detail.SoundWatch
                BtDeviceType.Car -> Detail.SoundCar
                BtDeviceType.Other -> null
            }
            if (wanted != null && !SettingsStore.current.on(wanted)) return
            val name = device.alias ?: device.name ?: Texts.get(R.string.bluetooth_device)
            IslandHub.showAlert(BluetoothAlert(device.address, name, type, readBatteryLevel(device)))
        } catch (_: SecurityException) {
        }
    }

    private fun onBluetoothBattery(intent: Intent) {
        val device = intent.parcelableCompat<BluetoothDevice>(BluetoothDevice.EXTRA_DEVICE) ?: return
        val level = intent.getIntExtra(EXTRA_BT_BATTERY, -1).takeIf { it in 0..100 } ?: return
        val address = runCatching { device.address }.getOrNull() ?: return
        IslandHub.updateAlert { a -> (a as? BluetoothAlert)?.takeIf { it.address == address }?.copy(battery = level) }
    }

    /** Not public API – works on many builds, silently ignored where it doesn't. */
    private fun readBatteryLevel(device: BluetoothDevice): Int? = runCatching {
        (device.javaClass.getMethod("getBatteryLevel").invoke(device) as Int).takeIf { it in 0..100 }
    }.getOrNull()

    private fun currentTorchLevel(id: String): Int =
        if (Build.VERSION.SDK_INT >= 33 && torchMax > 1) runCatching { camera.getTorchStrengthLevel(id) }.getOrDefault(torchMax) else 1

    private fun publishTorch(level: Int) {
        val id = torchId ?: return
        IslandHub.put(
            FlashlightActivity(
                level = level,
                maxLevel = torchMax,
                setLevel = { l ->
                    if (Build.VERSION.SDK_INT >= 33 && torchMax > 1) {
                        runCatching { camera.turnOnTorchWithStrengthLevel(id, l.coerceIn(1, torchMax)) }
                    }
                },
                turnOff = { runCatching { camera.setTorchMode(id, false) } },
            )
        )
    }

    private fun onRecording(visible: Boolean) {
        if (visible) {
            if (IslandHub["screenrec"] == null) IslandHub.put(ScreenRecordingActivity("screenrec", SystemClock.elapsedRealtime(), stop = null))
        } else {
            IslandHub.remove("screenrec")
        }
    }

    companion object {
        private const val CHARGING_AGAIN_MS = 6_000L
        private const val ACTION_BT_BATTERY = "android.bluetooth.device.action.BATTERY_LEVEL_CHANGED"
        private const val EXTRA_BT_BATTERY = "android.bluetooth.device.extra.BATTERY_LEVEL"
    }
}
