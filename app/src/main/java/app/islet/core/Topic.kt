package app.islet.core

import app.islet.R
import app.islet.data.IslandSettings

/** The things the island is about. Each has its own look, see [Style], and the big ones have a page of their own in the app. */
enum class Topic {
    Gemini, Music, Clock, Calls, Navigation, Live, Share, Hotspot, Flashlight, Recording,
    Charging, LowBattery, Ringer, Focus, Bluetooth, Airplane, Internet, Payment, Unlock, Messages,
}

/** What can be toned down for a single [Topic]. The switches for all of them together come first. */
enum class Style { Light, Edge, Big, Buzz }

/** Single parts of a topic. All of them are on until someone turns one off. */
enum class Detail {
    MusicWave, MusicColors,
    ClockTimer, ClockStopwatch, ClockAlarm,
    CallIncoming, CallRunning, CallOpens,
    NavDrive, NavTransit, NavRide, NavWalk,
    LiveProgress, LiveOther,
    TorchOpens,
    ChargeCable, ChargeWireless, ChargeTime, ChargePower, ChargeWarmth,
    Low20, Low10,
    RingSilent, RingVibrate, RingLoud,
    SoundHeadphones, SoundSpeaker, SoundWatch, SoundCar,
    NetLost, NetBack,
    PayAmount,
    NotePicture, NoteText, NoteButtons, NoteLocked,
}

/** Remembers only what is off, so that something new is on for everybody. */
interface Choices {
    val off: Set<String>
    fun on(detail: Detail): Boolean = detail.name !in off
    fun on(topic: Topic?, style: Style): Boolean = topic == null || name(topic, style) !in off

    companion object {
        fun name(topic: Topic, style: Style) = "${topic.name}.${style.name}"
    }
}

fun IslandSettings.with(detail: Detail, on: Boolean) = with(detail.name, on)
fun IslandSettings.with(topic: Topic, style: Style, on: Boolean) = with(Choices.name(topic, style), on)
private fun IslandSettings.with(name: String, on: Boolean) = copy(off = if (on) off - name else off + name)

val LiveActivity.topic: Topic
    get() = when (this) {
        is MediaActivity -> Topic.Music
        is TimerActivity, is AlarmActivity -> Topic.Clock
        is CallActivity -> Topic.Calls
        is NavigationActivity -> Topic.Navigation
        is LiveUpdateActivity -> Topic.Live
        is FlashlightActivity -> Topic.Flashlight
        is ScreenRecordingActivity -> Topic.Recording
        is TransferActivity -> Topic.Share
        is HotspotActivity -> Topic.Hotspot
        is ChargingActivity -> Topic.Charging
    }

val IslandAlert.topic: Topic
    get() = when (this) {
        is ChargingAlert -> if (low) Topic.LowBattery else Topic.Charging
        is RingerAlert -> Topic.Ringer
        is FocusAlert -> Topic.Focus
        is BluetoothAlert -> Topic.Bluetooth
        is AirplaneAlert -> Topic.Airplane
        is NetworkAlert -> Topic.Internet
        is PaymentAlert -> Topic.Payment
        is TransferDoneAlert -> Topic.Share
        is UnlockAlert -> Topic.Unlock
        is NotificationAlert -> Topic.Messages
    }

val IslandScene.topic: Topic?
    get() = when (this) {
        IslandScene.Hidden, IslandScene.Idle, is IslandScene.TurnOff -> null
        is IslandScene.Compact -> primary.topic
        is IslandScene.Expanded -> primary.topic
        is IslandScene.Alert -> entry.alert.topic
        is IslandScene.Gemini -> Topic.Gemini
    }

/** Whether this kind of activity is wanted within its topic. */
fun LiveActivity.wantedIn(c: Choices): Boolean = when (this) {
    is TimerActivity -> c.on(if (countDown) Detail.ClockTimer else Detail.ClockStopwatch)
    is AlarmActivity -> c.on(Detail.ClockAlarm)
    is CallActivity -> c.on(if (incoming) Detail.CallIncoming else Detail.CallRunning)
    is NavigationActivity -> when (mode) {
        TravelMode.Drive -> c.on(Detail.NavDrive)
        TravelMode.Transit -> c.on(Detail.NavTransit)
        TravelMode.Ride -> c.on(Detail.NavRide)
        TravelMode.Walk, TravelMode.Bike -> c.on(Detail.NavWalk)
        TravelMode.Unknown -> true
    }
    is LiveUpdateActivity -> c.on(if (progress != null || indeterminate) Detail.LiveProgress else Detail.LiveOther)
    else -> true
}

/** Without what nobody wants to see. */
fun LiveActivity.trimmed(c: Choices): LiveActivity = when (this) {
    is MediaActivity -> if (c.on(Detail.MusicColors)) this else copy(accent = IslandColors.White, palette = emptyList())
    is ChargingActivity -> copy(
        minutes = minutes.takeIf { c.on(Detail.ChargeTime) }, fullAt = fullAt.takeIf { c.on(Detail.ChargeTime) },
        watts = watts.takeIf { c.on(Detail.ChargePower) }, celsius = celsius.takeIf { c.on(Detail.ChargeWarmth) },
    )
    else -> this
}

fun IslandAlert.trimmed(c: Choices): IslandAlert = when (this) {
    is NotificationAlert -> copy(
        icon = icon.takeIf { c.on(Detail.NotePicture) }, text = if (c.on(Detail.NoteText)) text else "",
        actions = if (c.on(Detail.NoteButtons)) actions else emptyList(),
    )
    is PaymentAlert -> if (c.on(Detail.PayAmount)) this else copy(amount = Texts.get(R.string.pay_done))
    else -> this
}

fun IslandScene.trimmed(c: Choices): IslandScene = when (this) {
    is IslandScene.Compact -> copy(primary = primary.trimmed(c), secondary = secondary.map { it.trimmed(c) })
    is IslandScene.Expanded -> copy(primary = primary.trimmed(c))
    is IslandScene.Alert -> copy(entry = entry.copy(alert = entry.alert.trimmed(c)))
    else -> this
}
