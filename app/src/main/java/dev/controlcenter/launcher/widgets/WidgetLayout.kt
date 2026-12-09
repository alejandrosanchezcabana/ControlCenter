package dev.controlcenter.launcher.widgets

/**
 * Where hosted widgets live: a row of cells under the clock on Main (each cell is a
 * swipeable stack, so widgets can sit side by side) and one full-height stack on the
 * Widgets page.
 */
data class WidgetLayout(
    val row: List<List<Int>> = emptyList(),
    val page: List<Int> = emptyList(),
    /** Row cell widths, keyed by a widget in the cell; see [WidgetIds.widthOf]. */
    val widths: Map<Int, CellWidth> = emptyMap(),
    /** Height of Main's widget row; every cell shares it. */
    val height: RowHeight = RowHeight.Tall,
    /** Pages added to the right of the Widgets page, each one stack. Empty pages are kept. */
    val extraPages: List<List<Int>> = emptyList(),
) {
    val allIds: List<List<Int>> get() = row + listOf(page) + extraPages

    fun widthOf(cell: List<Int>): CellWidth = WidgetIds.widthOf(cell, widths)

    /** The stack (row cell, Widgets page or added page) holding [id], or null if it's nowhere. */
    fun stackOf(id: Int): List<Int>? = allIds.firstOrNull { id in it }

    /** [id] moved [delta] places within its own stack (clamped); the stack's place is unchanged. */
    fun movingInStack(id: Int, delta: Int): WidgetLayout {
        fun List<Int>.moved() = WidgetIds.moveWithin(this, id, delta)
        return copy(row = row.map { it.moved() }, page = page.moved(), extraPages = extraPages.map { it.moved() })
    }

    /**
     * [new] takes [old]'s place: same cell, stack position and cell width. Null when [old] is no
     * longer anywhere (removed while the new widget's setup screen was open).
     */
    fun replacing(old: Int, new: Int): WidgetLayout? {
        if (allIds.none { old in it }) return null
        fun List<Int>.swap() = map { if (it == old) new else it }.distinct()
        return copy(
            row = row.map { it.swap() },
            page = page.swap(),
            extraPages = extraPages.map { it.swap() },
            widths = widths[old]?.let { widths - old + (new to it) } ?: widths,
        )
    }
}

/** Relative width of a row cell: two cells give 50/50, 70/30 or 30/70. */
enum class CellWidth(val weight: Int) {
    Narrow(3),
    Half(5),
    Wide(7),
}

/** Height of Main's widget row, in dp. Tall is the original fixed height and the default. */
enum class RowHeight(val dp: Int) {
    Short(96),
    Medium(128),
    Tall(168),
    ;

    companion object {
        /** A stored name back to a height; unknown or missing falls back to [Tall]. */
        fun parse(name: String?): RowHeight = entries.firstOrNull { it.name == name } ?: Tall

        /**
         * The stored height: [current] if set, else [legacy], a name from when the heights were
         * Short 128, Medium 168 and Tall 224, mapped so the row keeps (or, for the old Tall, comes
         * closest to) its height on screen.
         */
        fun read(current: String?, legacy: String?): RowHeight = when {
            current != null -> parse(current)
            legacy == "Short" -> Medium
            else -> Tall
        }
    }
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

    /** The stack of extra page [index] (0 is the first page after Widgets). */
    data class ExtraPage(val index: Int) : AddTarget

    /** In place of widget [old], which is then deleted; e.g. one whose app was uninstalled. */
    data class Replace(val old: Int) : AddTarget

    /** Compact form for saved state. */
    fun encode(): String = when (this) {
        Page -> "page"
        is RowCell -> "cell:$anchor"
        is RowNewCell -> "new:${after ?: "start"}"
        is ExtraPage -> "extra:$index"
        is Replace -> "replace:$old"
    }

    companion object {
        fun decode(value: String?): AddTarget? {
            if (value == "page") return Page
            val (kind, arg) = value?.split(':')?.takeIf { it.size == 2 } ?: return null
            return when (kind) {
                "cell" -> arg.toIntOrNull()?.let(::RowCell)
                "new" -> if (arg == "start") RowNewCell(null) else arg.toIntOrNull()?.let(::RowNewCell)
                "extra" -> arg.toIntOrNull()?.takeIf { it >= 0 }?.let(::ExtraPage)
                "replace" -> arg.toIntOrNull()?.let(::Replace)
                else -> null
            }
        }
    }
}
