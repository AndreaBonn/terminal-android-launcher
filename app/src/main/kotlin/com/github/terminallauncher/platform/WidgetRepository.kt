package com.github.terminallauncher.platform

import com.github.terminallauncher.core.WidgetBoard
import com.github.terminallauncher.core.WidgetCodec
import com.github.terminallauncher.core.WidgetStore

/** The widget board, loaded once from widgets.json and saved on every change. */
class WidgetRepository(private val store: FileStore) : WidgetStore {
    // Declared before board: the load below sets it to the format of the file it reads
    override var format: Int = WidgetCodec.CURRENT_FORMAT
        private set

    override var board: WidgetBoard = store.load(WidgetCodec.FILE_NAME, ::decode, WidgetBoard())
        private set

    override fun save(board: WidgetBoard): Boolean {
        this.board = board
        val saved = store.save(WidgetCodec.FILE_NAME, WidgetCodec.encode(board))
        if (saved) format = WidgetCodec.CURRENT_FORMAT
        return saved
    }

    private fun decode(text: String): WidgetBoard {
        val decoded = WidgetCodec.decode(text)
        format = WidgetCodec.formatOf(text)
        return decoded
    }
}
