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

    /** Into the existing row cell at [cell], as another page of its stack. */
    data class RowCell(val cell: Int) : AddTarget

    /** A new row cell inserted at [index], beside the others. */
    data class RowNewCell(val index: Int) : AddTarget

    /** Compact form for saved state. */
    fun encode(): String = when (this) {
        Page -> "page"
        is RowCell -> "cell:$cell"
        is RowNewCell -> "new:$index"
    }

    companion object {
        fun decode(value: String?): AddTarget? {
            if (value == "page") return Page
            val (kind, number) = value?.split(':')?.takeIf { it.size == 2 } ?: return null
            val index = number.toIntOrNull()?.takeIf { it >= 0 } ?: return null
            return when (kind) {
                "cell" -> RowCell(index)
                "new" -> RowNewCell(index)
                else -> null
            }
        }
    }
}
