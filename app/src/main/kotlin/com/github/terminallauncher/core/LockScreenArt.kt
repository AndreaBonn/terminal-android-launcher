package com.github.terminallauncher.core

enum class ArtRole { PROMPT, TEXT, DIM }

/** One terminal row of the lock-screen picture; [cursor] adds a block cursor in the column after the text. */
data class ArtLine(val text: String, val role: ArtRole, val cursor: Boolean = false)

/** [top] and [baseline] are pixel offsets from the top of the picture, [right] the end of the row (cursor included). */
data class ArtRow(val line: ArtLine, val top: Float, val baseline: Float, val right: Float)

/** The picture's size in pixels. */
data class ArtSize(val width: Int, val height: Int)

data class ArtLayout(val textSize: Float, val advance: Float, val left: Float, val rowHeight: Float, val rows: List<ArtRow>)

/**
 * The lock-screen picture: what is written and where, for a given screen size. Drawing is platform/LockWallpaper.
 * The block sits between 68% and 85% of the height: the system clock of the lock screen ends at 65% and the unlock
 * icon starts at 86% (measured on the API 35 emulator, docs/adr/012-sfondo.md).
 */
object LockScreenArt {
    /** Advance width of JetBrains Mono, as a fraction of the text size (600/1000 em). */
    const val ADVANCE_RATIO = 0.6f
    private const val COMMAND = "stato"
    private const val BLOCK_TOP = 0.68f
    private const val BLOCK_MAX_HEIGHT = 0.15f
    private const val MARGIN = 0.08f
    private const val MAX_SIZE = 0.05f
    private const val LINE_HEIGHT = 1.4f
    private const val CURSOR_COLUMNS = 1

    // Invented on purpose: the picture stays on a lock screen anyone can look at, so nothing in it is read from the phone
    private val STATUS = listOf(
        ArtLine("schermo  bloccato", ArtRole.TEXT),
        ArtLine("rete     ok", ArtRole.DIM),
        ArtLine("sync     ok", ArtRole.DIM),
    )

    /** The lock screen is drawn in portrait: a display reported sideways (landscape or a foldable) still gets the tall picture. */
    fun portrait(width: Int, height: Int): ArtSize = ArtSize(width = minOf(width, height), height = maxOf(width, height))

    fun lines(prompt: String): List<ArtLine> =
        listOf(ArtLine("$prompt $COMMAND", ArtRole.PROMPT)) +
            STATUS +
            ArtLine("$prompt ", ArtRole.PROMPT, cursor = true)

    fun layout(lines: List<ArtLine>, width: Int, height: Int): ArtLayout {
        val margin = width * MARGIN
        val columns = lines.maxOf { it.text.length + if (it.cursor) CURSOR_COLUMNS else 0 }
        val textSize = minOf(
            width * MAX_SIZE,
            (width - 2 * margin) / (columns * ADVANCE_RATIO),
            height * BLOCK_MAX_HEIGHT / (lines.size * LINE_HEIGHT),
        )
        val advance = textSize * ADVANCE_RATIO
        val rowHeight = textSize * LINE_HEIGHT
        val rows = lines.mapIndexed { index, line ->
            val top = height * BLOCK_TOP + index * rowHeight
            val end = margin + (line.text.length + if (line.cursor) CURSOR_COLUMNS else 0) * advance
            ArtRow(line, top = top, baseline = top + textSize, right = end)
        }
        return ArtLayout(textSize, advance, left = margin, rowHeight = rowHeight, rows = rows)
    }
}
