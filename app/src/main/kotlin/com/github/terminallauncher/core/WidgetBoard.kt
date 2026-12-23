package com.github.terminallauncher.core

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/**
 * One hosted widget: its AppWidget id, the provider component (flattened), its size in grid cells and its
 * 0-based page. [heightDp] is the 1.0.0 height, kept in step with [span] only so that an older build can read
 * the file (I12); it seeds the default span of a new slot and nothing else reads it: the grid uses [span].
 */
data class WidgetSlot(
    val appWidgetId: Int,
    val provider: String,
    val heightDp: Int,
    val span: CellSpan = CellSpan(GridSpec().columns, WidgetCells.fromDp(heightDp.toFloat()).coerceAtMost(GridSpec().rows)),
    val page: Int = 0,
)

sealed interface WidgetRemoval {
    data class Removed(val board: WidgetBoard, val slot: WidgetSlot) : WidgetRemoval
    data object OutOfRange : WidgetRemoval
}

/** Outcome of [WidgetBoard.move]; [Moved.page] is 1-based and counts the pages as they are after the move. */
sealed interface WidgetMove {
    data class Moved(val board: WidgetBoard, val slot: WidgetSlot, val page: Int) : WidgetMove
    data class AlreadyThere(val slot: WidgetSlot, val page: Int) : WidgetMove
    /** [last] is the highest page that exists or can be created: the page count plus one. */
    data class NoPage(val slot: WidgetSlot, val page: Int, val last: Int) : WidgetMove
    data class Full(val slot: WidgetSlot, val page: Int) : WidgetMove
    data class OutOfRange(val number: Int, val count: Int) : WidgetMove
}

/** Outcome of [WidgetBoard.resize]; [Resized.page] is 1-based and [Resized.moved] says the widget left its page. */
sealed interface WidgetResize {
    data class Resized(val board: WidgetBoard, val slot: WidgetSlot, val page: Int, val moved: Boolean) : WidgetResize
    data class OutOfRange(val number: Int, val count: Int) : WidgetResize
}

/** The widgets of the panel, in global display order (page, then position in the page). Immutable. */
data class WidgetBoard(val slots: List<WidgetSlot> = emptyList()) {
    /** Slots grouped by page; pages are consecutive from 0, an empty page does not exist. */
    fun pages(): List<List<WidgetSlot>> = slots.groupBy { it.page }.toSortedMap().values.toList()

    /** Puts [slot] at the end of the first page with room for its span, or on a new page. */
    fun add(slot: WidgetSlot): WidgetBoard {
        val grouped = compacted().pages()
        val page = GridSpec().firstPageWithRoom(grouped.map { page -> page.map { it.span } }, slot.span)
        return WidgetBoard(grouped.flatten() + slot.copy(page = page)).compacted()
    }

    /** [number] is 1-based and global, as printed by `widget`. */
    fun remove(number: Int): WidgetRemoval {
        val ordered = compacted().slots
        val slot = ordered.getOrNull(number - 1) ?: return WidgetRemoval.OutOfRange
        return WidgetRemoval.Removed(WidgetBoard(ordered - slot).compacted(), slot)
    }

    /**
     * Moves widget [number] (global, 1-based) to [page] (1-based): the first free position there, the page after
     * the last creates one. A page left empty disappears and the next ones shift down.
     */
    fun move(number: Int, page: Int): WidgetMove {
        val ordered = compacted().slots
        val slot = ordered.getOrNull(number - 1) ?: return WidgetMove.OutOfRange(number, ordered.size)
        val pages = ordered.mapTo(mutableSetOf()) { it.page }.size
        if (page !in 1..pages + 1) return WidgetMove.NoPage(slot, page, pages + 1)
        if (page - 1 == slot.page || soleOnLastPage(ordered, slot, page, pages)) return WidgetMove.AlreadyThere(slot, slot.page + 1)
        val target = ordered.filter { it.page == page - 1 }.map { it.span }
        if (!GridSpec().fits(target, slot.span)) return WidgetMove.Full(slot, page)
        val others = ordered.filterIndexed { index, _ -> index != number - 1 }
        val moved = WidgetBoard(others + slot.copy(page = page - 1)).compacted()
        return WidgetMove.Moved(moved, slot, moved.slots.last { it.appWidgetId == slot.appWidgetId }.page + 1)
    }

    /** Moving the only widget of the last page to the page after it would just recreate that page. */
    private fun soleOnLastPage(ordered: List<WidgetSlot>, slot: WidgetSlot, page: Int, pages: Int): Boolean =
        page == pages + 1 && slot.page == pages - 1 && ordered.count { it.page == slot.page } == 1

    /**
     * Gives widget [number] (global, 1-based) the size [span]: it keeps its place when its page still has room,
     * otherwise it goes to the first other page with room, or to a new one. [span] is checked by the caller.
     */
    fun resize(number: Int, span: CellSpan): WidgetResize {
        val ordered = compacted().slots
        val slot = ordered.getOrNull(number - 1) ?: return WidgetResize.OutOfRange(number, ordered.size)
        val resized = if (span == slot.span) slot else slot.copy(span = span, heightDp = WidgetCells.heightDpOf(span.h))
        val inPlace = ordered.map { if (it === slot) resized else it }
        val pageSpans = inPlace.filter { it.page == slot.page }.map { it.span }
        if (GridSpec().layout(pageSpans) != null) return WidgetResize.Resized(WidgetBoard(inPlace), resized, slot.page + 1, moved = false)
        val others = ordered.filter { it !== slot }
        val pages = ordered.map { it.page }.distinct().sorted()
        val target = pages.firstOrNull { page -> page != slot.page && GridSpec().fits(others.filter { it.page == page }.map { it.span }, span) }
            ?: pages.size
        val board = WidgetBoard(others + resized.copy(page = target)).compacted()
        return WidgetResize.Resized(board, resized, target + 1, moved = true)
    }

    /**
     * Same widgets with pages renumbered 0..n-1 in order and the slots sorted by page (stable). Every page of the
     * result passes [GridSpec.layout]: first-fit is not monotone (dropping a widget can make the rest stop
     * fitting), so on a page that no longer packs the widgets that fit stay in order and the others go to the
     * first page with room, as in [add].
     */
    fun compacted(): WidgetBoard {
        val numbers = slots.map { it.page }.distinct().sorted().withIndex().associate { it.value to it.index }
        val renumbered = slots.sortedBy { it.page }.map { it.copy(page = numbers.getValue(it.page)) }
        val grid = GridSpec()
        val pages = renumbered.groupBy { it.page }.values
        if (pages.all { page -> grid.layout(page.map { it.span }) != null }) return WidgetBoard(renumbered)
        val kept = mutableListOf<List<WidgetSlot>>()
        val overflow = mutableListOf<WidgetSlot>()
        pages.forEach { page -> splitPackable(grid, page).let { kept += it.first; overflow += it.second } }
        val repacked = overflow.fold(kept.filter { it.isNotEmpty() }) { acc, slot -> placeFirstFit(grid, acc, slot) }
        return WidgetBoard(repacked.flatMapIndexed { index, page -> page.map { it.copy(page = index) } })
    }

    private fun splitPackable(grid: GridSpec, page: List<WidgetSlot>): Pair<List<WidgetSlot>, List<WidgetSlot>> {
        val accepted = mutableListOf<WidgetSlot>()
        val rejected = mutableListOf<WidgetSlot>()
        for (slot in page) {
            if (grid.fits(accepted.map { it.span }, slot.span)) accepted += slot else rejected += slot
        }
        return accepted to rejected
    }

    private fun placeFirstFit(grid: GridSpec, pages: List<List<WidgetSlot>>, slot: WidgetSlot): List<List<WidgetSlot>> {
        val index = grid.firstPageWithRoom(pages.map { page -> page.map { it.span } }, slot.span)
        return if (index == pages.size) pages + listOf(listOf(slot)) else pages.mapIndexed { i, page -> if (i == index) page + slot else page }
    }
}

/** JSON codec of the board; invalid JSON throws IllegalArgumentException (FileStore sets the file aside). */
object WidgetCodec {
    const val FILE_NAME = "widgets.json"
    const val CURRENT_FORMAT = 2
    private const val VERSION = CURRENT_FORMAT
    private const val SLOTS = "widgets"
    private const val ID = "id"
    private const val PROVIDER = "provider"
    private const val HEIGHT = "heightDp"
    private const val VERSION_KEY = "version"
    private const val WIDTH_CELLS = "w"
    private const val HEIGHT_CELLS = "h"
    private const val PAGE = "page"

    fun encode(board: WidgetBoard): String {
        val list = JSONArray()
        board.slots.forEach { list.put(encodeSlot(it)) }
        return JSONObject().put(VERSION_KEY, VERSION).put(SLOTS, list).toString()
    }

    private fun encodeSlot(slot: WidgetSlot): JSONObject = JSONObject()
        .put(ID, slot.appWidgetId).put(PROVIDER, slot.provider)
        .put(WIDTH_CELLS, slot.span.w).put(HEIGHT_CELLS, slot.span.h).put(PAGE, slot.page)
        .put(HEIGHT, slot.heightDp)

    /** The format a saved file is in: 1 for a 1.0.0 file, which has no version key. */
    fun formatOf(text: String): Int = try {
        JSONObject(text).optInt(VERSION_KEY, 1)
    } catch (error: JSONException) {
        throw IllegalArgumentException("widgets are not valid JSON", error)
    }

    fun decode(text: String): WidgetBoard = try {
        val root = JSONObject(text)
        val list = root.getJSONArray(SLOTS)
        val items = (0 until list.length()).map { list.getJSONObject(it) }
        if (root.optInt(VERSION_KEY, 1) >= VERSION) WidgetBoard(items.map(::decodeV2)).compacted() else decodeV1(items)
    } catch (error: JSONException) {
        throw IllegalArgumentException("widgets are not valid JSON", error)
    }

    private fun decodeV2(json: JSONObject): WidgetSlot {
        val span = CellSpan(json.getInt(WIDTH_CELLS).coerceIn(1, GridSpec().columns), json.getInt(HEIGHT_CELLS).coerceIn(1, GridSpec().rows))
        val legacyHeight = WidgetCells.heightDpOf(span.h)
        return WidgetSlot(json.getInt(ID), json.getString(PROVIDER), json.optInt(HEIGHT, legacyHeight), span, json.getInt(PAGE))
    }

    /** 1.0.0 file: full width, `fromDp(heightDp)` rows, pages assigned by packing in file order. */
    private fun decodeV1(items: List<JSONObject>): WidgetBoard =
        items.fold(WidgetBoard()) { board, json ->
            val height = json.getInt(HEIGHT)
            board.add(WidgetSlot(json.getInt(ID), json.getString(PROVIDER), height))
        }
}
