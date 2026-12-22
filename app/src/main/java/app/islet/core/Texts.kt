package app.islet.core

import android.annotation.SuppressLint
import android.content.Context
import android.text.format.DateFormat
import androidx.annotation.StringRes
import java.util.Locale

/** Texts in the language of the device for code that is not a composable. */
@SuppressLint("StaticFieldLeak") // the application lives as long as the process
object Texts {
    private var app: Context? = null

    fun init(context: Context) {
        app = context.applicationContext
    }

    fun get(@StringRes id: Int, vararg args: Any): String =
        app?.let { if (args.isEmpty()) it.getString(id) else it.getString(id, *args) }.orEmpty()

    /** "14:05" or "2:05 PM", as set on the device. */
    fun clock(hour: Int, minute: Int): String =
        if (app?.let(DateFormat::is24HourFormat) != false) "%02d:%02d".format(Locale.ROOT, hour, minute)
        else "%d:%02d %s".format(Locale.ROOT, (hour + 11) % 12 + 1, minute, if (hour < 12) "AM" else "PM")
}
