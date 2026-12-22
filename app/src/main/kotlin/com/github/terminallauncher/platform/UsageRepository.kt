package com.github.terminallauncher.platform

import com.github.terminallauncher.core.UsageCodec
import com.github.terminallauncher.core.UsageEntry
import com.github.terminallauncher.core.UsageStore
import java.util.concurrent.Executors

/**
 * The usage counts in usage.json, read once at start. A counted line is written on a background thread, so Enter
 * never waits for the disk; [save] (used by `cronologia pulisci`, which reports the outcome) queues behind those
 * writes on the same thread, so an old snapshot never lands after it.
 */
class UsageRepository(private val store: FileStore) : UsageStore {
    private val writer = Executors.newSingleThreadExecutor { task -> Thread(task, "usage-writer").apply { isDaemon = true } }

    override fun load(): List<UsageEntry> = store.load(UsageCodec.FILE_NAME, UsageCodec::decode, emptyList())

    override fun save(entries: List<UsageEntry>): Boolean = writer.submit<Boolean> { write(entries) }.get()

    override fun saveInBackground(entries: List<UsageEntry>) {
        writer.execute { write(entries) }
    }

    private fun write(entries: List<UsageEntry>): Boolean = store.save(UsageCodec.FILE_NAME, UsageCodec.encode(entries))
}
