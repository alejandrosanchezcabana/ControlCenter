package dev.controlcenter.launcher.clock

/** 5x7 dot-matrix glyphs for the Industrial clock ('#' = lit dot). */
object DotMatrix {

    const val ROWS = 7

    /** Empty columns between two glyphs. */
    const val GAP = 1

    private val glyphs: Map<Char, List<String>> = mapOf(
        '0' to listOf(".###.", "#...#", "#..##", "#.#.#", "##..#", "#...#", ".###."),
        '1' to listOf("..#..", ".##..", "..#..", "..#..", "..#..", "..#..", ".###."),
        '2' to listOf(".###.", "#...#", "....#", "...#.", "..#..", ".#...", "#####"),
        '3' to listOf("#####", "...#.", "..#..", "...#.", "....#", "#...#", ".###."),
        '4' to listOf("...#.", "..##.", ".#.#.", "#..#.", "#####", "...#.", "...#."),
        '5' to listOf("#####", "#....", "####.", "....#", "....#", "#...#", ".###."),
        '6' to listOf("..##.", ".#...", "#....", "####.", "#...#", "#...#", ".###."),
        '7' to listOf("#####", "....#", "...#.", "..#..", ".#...", ".#...", ".#..."),
        '8' to listOf(".###.", "#...#", "#...#", ".###.", "#...#", "#...#", ".###."),
        '9' to listOf(".###.", "#...#", "#...#", ".####", "....#", "...#.", ".##.."),
        ':' to listOf(".", ".", "#", ".", "#", ".", "."),
    )

    /**
     * Glyph rows for [char], or null if it can't be drawn (callers skip it). Digits of any
     * script (Arabic-Indic, Devanagari, ...) map to their 0-9 glyph.
     */
    fun glyph(char: Char): List<String>? {
        val digit = Character.digit(char, 10)
        return glyphs[if (digit >= 0) '0' + digit else char]
    }

    /** Total columns [text] occupies, including gaps between drawable glyphs. */
    fun columns(text: String): Int {
        val widths = text.mapNotNull { glyph(it)?.first()?.length }
        return if (widths.isEmpty()) 0 else widths.sum() + GAP * (widths.size - 1)
    }
}
