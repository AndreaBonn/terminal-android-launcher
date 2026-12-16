package com.github.terminallauncher.core

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/** One hosted widget: its AppWidget id, the provider component (flattened) and the height it gets. */
data class WidgetSlot(val appWidgetId: Int, val provider: String, val heightDp: Int)

sealed interface WidgetRemoval {
    data class Removed(val board: WidgetBoard, val slot: WidgetSlot) : WidgetRemoval
    data object OutOfRange : WidgetRemoval
}

/** The widgets of the panel, in display order. Immutable. */
data class WidgetBoard(val slots: List<WidgetSlot> = emptyList()) {
    fun add(slot: WidgetSlot) = copy(slots = slots + slot)

    /** [number] is 1-based, as printed by `widget`. */
    fun remove(number: Int): WidgetRemoval {
        val slot = slots.getOrNull(number - 1) ?: return WidgetRemoval.OutOfRange
        return WidgetRemoval.Removed(copy(slots = slots - slot), slot)
    }

    /** Drops the slots whose id is no longer bound (provider uninstalled). */
    fun keepOnly(boundIds: Set<Int>) = copy(slots = slots.filter { it.appWidgetId in boundIds })
}

/** JSON codec of the board; invalid JSON throws IllegalArgumentException (FileStore sets the file aside). */
object WidgetCodec {
    const val FILE_NAME = "widgets.json"
    private const val SLOTS = "widgets"
    private const val ID = "id"
    private const val PROVIDER = "provider"
    private const val HEIGHT = "heightDp"

    fun encode(board: WidgetBoard): String {
        val list = JSONArray()
        board.slots.forEach { list.put(JSONObject().put(ID, it.appWidgetId).put(PROVIDER, it.provider).put(HEIGHT, it.heightDp)) }
        return JSONObject().put(SLOTS, list).toString()
    }

    fun decode(text: String): WidgetBoard = try {
        val list = JSONObject(text).getJSONArray(SLOTS)
        WidgetBoard(
            (0 until list.length()).map { index ->
                val json = list.getJSONObject(index)
                WidgetSlot(json.getInt(ID), json.getString(PROVIDER), json.getInt(HEIGHT))
            },
        )
    } catch (error: JSONException) {
        throw IllegalArgumentException("widgets are not valid JSON", error)
    }
}
