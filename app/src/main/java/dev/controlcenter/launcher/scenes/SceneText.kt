package dev.controlcenter.launcher.scenes

import java.time.DayOfWeek

/** Plain-text pieces of a scene's summary. */
object SceneText {

    /**
     * Days as runs of consecutive days, Monday first: Mon–Fri, or Mon, Wed, Fri. Runs of two
     * stay separate (Sat, Sun). [name] gives a day's short name.
     */
    fun days(days: Set<DayOfWeek>, name: (DayOfWeek) -> String): String {
        val sorted = days.sorted()
        val runs = ArrayList<List<DayOfWeek>>()
        for (day in sorted) {
            val last = runs.lastOrNull()
            if (last != null && last.last().value + 1 == day.value) runs[runs.lastIndex] = last + day else runs.add(listOf(day))
        }
        return runs.joinToString(", ") { run ->
            if (run.size >= 3) "${name(run.first())}–${name(run.last())}" else run.joinToString(", ") { name(it) }
        }
    }
}
