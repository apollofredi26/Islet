package app.islet.core

import java.time.LocalDate

/** Christmas starts on the first of December and is over after the third of January, all by itself and every year again. */
object Season {
    /** Replaced in tests. */
    internal var today: () -> LocalDate = LocalDate::now

    fun isChristmas(day: LocalDate = today()): Boolean = day.monthValue == 12 || (day.monthValue == 1 && day.dayOfMonth <= 3)
}
