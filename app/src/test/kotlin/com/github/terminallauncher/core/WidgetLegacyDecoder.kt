package com.github.terminallauncher.core

import org.json.JSONException
import org.json.JSONObject

/** One widget as the 1.0.0 file format describes it. */
data class LegacyWidget(val id: Int, val provider: String, val heightDp: Int)

/** Copy of the 1.0.0 `WidgetCodec.decode`: a file the new code writes must stay readable by it (I12). */
object WidgetLegacyDecoder {
    fun decode(text: String): List<LegacyWidget> = try {
        val list = JSONObject(text).getJSONArray("widgets")
        (0 until list.length()).map { index ->
            val json = list.getJSONObject(index)
            LegacyWidget(json.getInt("id"), json.getString("provider"), json.getInt("heightDp"))
        }
    } catch (error: JSONException) {
        throw IllegalArgumentException("widgets are not valid JSON", error)
    }
}
