package com.github.terminallauncher.platform

import com.github.terminallauncher.core.WidgetBoard
import com.github.terminallauncher.core.WidgetCodec
import com.github.terminallauncher.core.WidgetStore

/** The widget board, loaded once from widgets.json and saved on every change. */
class WidgetRepository(private val store: FileStore) : WidgetStore {
    override var board: WidgetBoard = store.load(WidgetCodec.FILE_NAME, WidgetCodec::decode, WidgetBoard())
        private set

    override fun save(board: WidgetBoard): Boolean {
        this.board = board
        return store.save(WidgetCodec.FILE_NAME, WidgetCodec.encode(board))
    }
}
