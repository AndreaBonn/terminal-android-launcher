package com.github.terminallauncher.platform

import com.github.terminallauncher.core.AliasBook
import com.github.terminallauncher.core.AliasCodec
import com.github.terminallauncher.core.AliasStore

/** The alias book, loaded once from aliases.json and saved on every change. */
class AliasRepository(private val store: FileStore) : AliasStore {
    override var book: AliasBook = store.load(AliasCodec.FILE_NAME, AliasCodec::decode, AliasBook())
        private set

    override fun save(book: AliasBook): Boolean {
        this.book = book
        return store.save(AliasCodec.FILE_NAME, AliasCodec.encode(book))
    }
}
