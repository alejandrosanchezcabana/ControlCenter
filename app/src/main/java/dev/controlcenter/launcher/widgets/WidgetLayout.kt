package dev.controlcenter.launcher.widgets

/**
 * Where hosted widgets live: a row of cells under the clock on Main (each cell is a
 * swipeable stack, so widgets can sit side by side) and one full-height stack on the
 * Widgets page.
 */
data class WidgetLayout(
    val row: List<List<Int>> = emptyList(),
    val page: List<Int> = emptyList(),
) {
    val allIds: List<List<Int>> get() = row + listOf(page)
}

/** Where a widget being added will go. */
sealed interface AddTarget {
    /** The Widgets page stack. */
    data object Page : AddTarget

    /**
     * Into the row cell that holds widget [anchor], as another page of its stack. Cells are
     * found by a widget they contain, not by position, because the row can change while the
     * widget's setup screen is open.
     */
    data class RowCell(val anchor: Int) : AddTarget

    /** A new row cell right after the cell holding widget [after]; null means first. */
    data class RowNewCell(val after: Int?) : AddTarget

    /** Compact form for saved state. */
    fun encode(): String = when (this) {
        Page -> "page"
        is RowCell -> "cell:$anchor"
        is RowNewCell -> "new:${after ?: "start"}"
    }

    companion object {
        fun decode(value: String?): AddTarget? {
            if (value == "page") return Page
            val (kind, arg) = value?.split(':')?.takeIf { it.size == 2 } ?: return null
            return when (kind) {
                "cell" -> arg.toIntOrNull()?.let(::RowCell)
                "new" -> if (arg == "start") RowNewCell(null) else arg.toIntOrNull()?.let(::RowNewCell)
                else -> null
            }
        }
    }
}
