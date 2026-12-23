package app.islet.core

import androidx.core.text.util.LocalePreferences
import android.icu.util.LocaleData
import android.icu.util.LocaleData.MeasurementSystem
import android.icu.util.ULocale

/** Miles or kilometres, from the region (or the unit preference) of the device. */
object Units {
    private val system: MeasurementSystem?
        get() = runCatching { LocaleData.getMeasurementSystem(ULocale.getDefault(ULocale.Category.FORMAT)) }.getOrNull()

    /** Fahrenheit or Celsius, from the region or the preference of the device. */
    val fahrenheit: Boolean
        get() = runCatching { LocalePreferences.getTemperatureUnit() == LocalePreferences.TemperatureUnit.FAHRENHEIT }.getOrDefault(false)

    /** Miles on the road: United States and United Kingdom. */
    val imperial: Boolean get() = system.let { it == MeasurementSystem.US || it == MeasurementSystem.UK }

    /** Short distances in yards (UK) rather than feet (US). */
    val yards: Boolean get() = system == MeasurementSystem.UK
}
