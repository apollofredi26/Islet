package app.islet.examples

import android.app.Notification
import android.app.PendingIntent
import android.app.Person
import android.content.Context
import androidx.annotation.RequiresApi

/**
 * How your own app gets into the island.
 *
 * There is no Islet SDK: Islet reads ordinary Android notifications. Post one of these and it shows up.
 * `ExamplesTest` builds every example and checks what the island makes of it.
 *
 * [channel] is the id of a notification channel your app has created.
 */
object IslandExamples {
    /** A delivery with a progress bar. Anything ongoing with a progress becomes a live activity. */
    fun delivery(context: Context, channel: String, percent: Int): Notification =
        Notification.Builder(context, channel)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("Pizza is on its way")
            .setContentText("Arriving in 12 minutes")
            .setProgress(100, percent, false)
            .setColor(0xFFFF7A3C.toInt()) // the color of the ring and the light
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .build()

    /** A countdown. The island keeps counting on its own, there is no need to post every second. */
    fun countdown(context: Context, channel: String, endsAt: Long): Notification =
        Notification.Builder(context, channel)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("Tea")
            .setWhen(endsAt)
            .setShowWhen(true)
            .setUsesChronometer(true)
            .setChronometerCountDown(true)
            .setOngoing(true)
            .build()

    /** Turn-by-turn navigation: distance in the title, instruction in the text. The turn is read from the words. */
    fun turn(context: Context, channel: String): Notification =
        Notification.Builder(context, channel)
            .setSmallIcon(android.R.drawable.ic_dialog_map)
            .setCategory(Notification.CATEGORY_NAVIGATION)
            .setContentTitle("350 m")
            .setContentText("Turn right onto Linden Avenue")
            .setSubText("12 min · 7.4 km · 14:32") // time and distance left tell driving from walking
            .setOngoing(true)
            .build()

    /** A subway ride: line, direction, stops, platform and arrival are all picked out of the text. */
    fun ride(context: Context, channel: String, stopsLeft: Int): Notification =
        Notification.Builder(context, channel)
            .setSmallIcon(android.R.drawable.ic_dialog_map)
            .setCategory(Notification.CATEGORY_NAVIGATION)
            .setContentTitle("Get off at Union Square")
            .setContentText("Q train towards Coney Island · $stopsLeft stops")
            .setSubText("Track 2 · 18 min · Arrive at 2:26 PM")
            .setOngoing(true)
            .build()

    /** An incoming call. CallStyle gives the island its two big buttons. */
    @RequiresApi(31)
    fun call(context: Context, channel: String, caller: String, decline: PendingIntent, answer: PendingIntent): Notification =
        Notification.Builder(context, channel)
            .setSmallIcon(android.R.drawable.ic_menu_call)
            .setContentText("Mobile")
            .setStyle(Notification.CallStyle.forIncomingCall(Person.Builder().setName(caller).build(), decline, answer))
            .setFullScreenIntent(answer, true) // Android demands this (or a foreground service) for CallStyle
            .setOngoing(true)
            .build()
}
