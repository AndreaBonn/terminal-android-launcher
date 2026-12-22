package com.github.terminallauncher.platform

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.ContactsContract
import androidx.core.content.ContextCompat
import com.github.terminallauncher.core.Contact
import com.github.terminallauncher.core.ContactCache
import com.github.terminallauncher.core.ContactDirectory
import com.github.terminallauncher.core.Contacts
import com.github.terminallauncher.core.ContactsState
import com.github.terminallauncher.core.RawContactRow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.Executor
import java.util.concurrent.Executors

/**
 * Reads the contacts (invariant I8: read-only, and the only reader besides SystemIntents). One query on
 * `Data` with explicit columns, run off the main thread by [refresh]; [contacts] only reads the cache, which a
 * provider change refreshes again.
 */
class ContactSource(
    private val context: Context,
    background: Executor = Executors.newSingleThreadExecutor { Thread(it, "contacts").apply { isDaemon = true } },
) : ContactDirectory {
    private val main = Handler(Looper.getMainLooper())
    private val loadCount = MutableStateFlow(0)
    private val cache = ContactCache(::permitted, ::read, background, onMain = { main.post(it) }, onLoaded = { loadCount.value += 1 })
    private val reload = Runnable { cache.refresh() }
    private val observer = object : ContentObserver(main) {
        // A sync writes many rows and notifies for each: one reload after the burst, not one per notification
        override fun onChange(selfChange: Boolean) {
            main.removeCallbacks(reload)
            main.postDelayed(reload, RELOAD_DELAY_MS)
        }
    }

    /** Counts the loads that finished: the screen recomputes chips and ghost text when it changes. */
    val loads: StateFlow<Int> = loadCount.asStateFlow()
    private var observing = false

    override fun state(): ContactsState = cache.state()

    override fun contacts(): List<Contact> = cache.contacts()

    override fun isLoaded(): Boolean = cache.isLoaded()

    override fun loadNow() {
        if (permitted()) observe()
        cache.loadNow()
    }

    /** Loads or reloads the cache in the background; [done] runs on the main thread when it is up to date. */
    fun refresh(done: Runnable? = null) {
        if (permitted()) observe()
        cache.refresh(done)
    }

    private fun permitted() =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED

    @Synchronized
    private fun observe() {
        if (observing) return
        context.contentResolver.registerContentObserver(ContactsContract.Contacts.CONTENT_URI, true, observer)
        observing = true
    }

    private fun read(): List<RawContactRow> {
        val mimetypes = Contacts.MIMETYPES
        val selection = "${ContactsContract.Data.MIMETYPE} IN (${mimetypes.joinToString(",") { "?" }})"
        val rows = mutableListOf<RawContactRow>()
        context.contentResolver.query(ContactsContract.Data.CONTENT_URI, COLUMNS, selection, mimetypes.toTypedArray(), null)?.use { cursor ->
            while (cursor.moveToNext()) {
                rows += RawContactRow(
                    contactId = cursor.getLong(0),
                    name = cursor.getString(1).orEmpty(),
                    rowId = cursor.getLong(2),
                    mimetype = cursor.getString(3).orEmpty(),
                    data1 = cursor.getString(4),
                )
            }
        }
        return rows.filter { it.name.isNotBlank() }
    }

    private companion object {
        const val RELOAD_DELAY_MS = 500L
        val COLUMNS = arrayOf(
            ContactsContract.Data.CONTACT_ID,
            ContactsContract.Data.DISPLAY_NAME,
            ContactsContract.Data._ID,
            ContactsContract.Data.MIMETYPE,
            ContactsContract.Data.DATA1,
        )
    }
}
