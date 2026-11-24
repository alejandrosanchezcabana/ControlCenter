package dev.controlcenter.launcher.clock

/** Long-form date text for the header. */
object DateText {

    /** "st", "nd", "rd" or "th" for a day of the month (11th-13th are always "th"). */
    fun ordinalSuffix(day: Int): String =
        if (day % 100 in 11..13) "th" else when (day % 10) {
            1 -> "st"
            2 -> "nd"
            3 -> "rd"
            else -> "th"
        }

    /** "Saturday 14th of November". */
    fun english(weekday: String, day: Int, month: String): String =
        "$weekday ${englishDayMonth(day, month)}"

    /** "14th of November", the date without its weekday. */
    fun englishDayMonth(day: Int, month: String): String =
        "$day${ordinalSuffix(day)} of $month"
}
