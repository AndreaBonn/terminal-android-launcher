package com.github.terminallauncher.platform

import com.github.terminallauncher.core.HistoryCodec
import com.github.terminallauncher.core.HistoryStore

/** The command history in history.json, read once at start and rewritten after every submitted line. */
class HistoryRepository(private val store: FileStore) : HistoryStore {
    override fun load(): List<String> = store.load(HistoryCodec.FILE_NAME, HistoryCodec::decode, emptyList())

    override fun save(entries: List<String>): Boolean = store.save(HistoryCodec.FILE_NAME, HistoryCodec.encode(entries))
}
