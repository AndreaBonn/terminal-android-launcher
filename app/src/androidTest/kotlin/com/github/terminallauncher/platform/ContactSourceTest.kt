package com.github.terminallauncher.platform

import android.Manifest
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.PackageManager
import android.provider.ContactsContract
import androidx.test.platform.app.InstrumentationRegistry
import com.github.terminallauncher.core.ContactsState
import com.github.terminallauncher.core.MessagingApp
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * Reads the real contacts provider of the emulator. The contact is written with the shell's WRITE_CONTACTS
 * (adopted for the insert only), so neither the launcher nor this APK ever declares the write permission (I8).
 */
class ContactSourceTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private var rawContactId = -1L

    @Before
    fun insertContact() {
        shell("pm grant ${context.packageName} ${Manifest.permission.READ_CONTACTS}")
        withWriteAccess {
            rawContactId = ContentUris.parseId(context.contentResolver.insert(ContactsContract.RawContacts.CONTENT_URI, ContentValues())!!)
            data("vnd.android.cursor.item/name", ContactsContract.Data.DATA1 to "Kasia Test")
            data(PHONE, ContactsContract.Data.DATA1 to "+39 333 000 1111")
            data(PHONE, ContactsContract.Data.DATA1 to "06 2222222")
            data(MIMETYPE_TELEGRAM, ContactsContract.Data.DATA1 to "tg-1")
            data(ContactsContract.CommonDataKinds.Email.CONTENT_ITEM_TYPE, ContactsContract.Data.DATA1 to "kasia@example.com")
        }
    }

    @After
    fun removeContact() {
        shell("pm grant ${context.packageName} ${Manifest.permission.READ_CONTACTS}")
        withWriteAccess {
            val hard = ContactsContract.RawContacts.CONTENT_URI.buildUpon()
                .appendQueryParameter(ContactsContract.CALLER_IS_SYNCADAPTER, "true").build()
            context.contentResolver.delete(ContentUris.withAppendedId(hard, rawContactId), null, null)
        }
    }

    private fun withWriteAccess(block: () -> Unit) {
        val automation = instrumentation.uiAutomation
        automation.adoptShellPermissionIdentity(Manifest.permission.WRITE_CONTACTS, Manifest.permission.READ_CONTACTS)
        try {
            block()
        } finally {
            automation.dropShellPermissionIdentity()
        }
    }

    private fun data(mimetype: String, vararg columns: Pair<String, String>) {
        val values = ContentValues().apply {
            put(ContactsContract.Data.RAW_CONTACT_ID, rawContactId)
            put(ContactsContract.Data.MIMETYPE, mimetype)
            columns.forEach { (name, value) -> put(name, value) }
        }
        context.contentResolver.insert(ContactsContract.Data.CONTENT_URI, values)
    }

    /** A source whose cache is loaded: the query runs on the source's own thread, and [contacts] only reads memory. */
    private fun loaded(base: Context = context): ContactSource {
        val source = ContactSource(base)
        val latch = CountDownLatch(1)
        source.refresh { latch.countDown() }
        assertTrue("the cache must load", latch.await(TIMEOUT_MS, TimeUnit.MILLISECONDS))
        return source
    }

    @Test
    fun contacts_beforeTheFirstRefresh_isEmptyWithoutQuerying() {
        assertTrue(ContactSource(context).contacts().isEmpty())
    }

    @Test
    fun contacts_granted_returnsTheInsertedContactWithNumbersEmailAndTheChatRow() {
        val source = loaded()
        assertEquals(ContactsState.GRANTED, source.state())
        val kasia = source.contacts().single { it.name == "Kasia Test" }
        assertEquals(setOf("+39 333 000 1111", "06 2222222"), kasia.phones.toSet())
        assertEquals(listOf("kasia@example.com"), kasia.emails)
        assertEquals(setOf(MessagingApp.TELEGRAM), kasia.messaging.keys)
        assertEquals(MIMETYPE_TELEGRAM, kasia.messaging.values.single().mimetype)
    }

    @Test
    fun contacts_afterAnUpdate_theCacheIsRefreshed() {
        val source = loaded()
        assertEquals(2, source.contacts().single { it.name == "Kasia Test" }.phones.size)
        withWriteAccess { data(PHONE, ContactsContract.Data.DATA1 to "333 999 8888") }
        assertTrue("the observer must drop the cache", waitFor(TIMEOUT_MS) {
            source.contacts().single { it.name == "Kasia Test" }.phones.size == 3
        })
    }

    /**
     * `pm revoke` of READ_CONTACTS kills the process this test runs in (measured: the run stopped after 1 of 3
     * tests), so the revoked permission is simulated by a context that answers DENIED, while the provider could
     * still be read: the source must not query at all.
     */
    @Test
    fun contacts_revoked_isDeniedAndEmpty() {
        val revoked = object : ContextWrapper(context) {
            override fun checkPermission(permission: String, pid: Int, uid: Int) = PackageManager.PERMISSION_DENIED
        }
        val source = loaded(revoked)
        assertEquals(ContactsState.DENIED, source.state())
        assertTrue(source.contacts().isEmpty())
        assertTrue("the same data is readable with the permission", loaded().contacts().any { it.name == "Kasia Test" })
    }

    private companion object {
        const val PHONE = "vnd.android.cursor.item/phone_v2"
        const val MIMETYPE_TELEGRAM = "vnd.android.cursor.item/vnd.org.telegram.messenger.android.profile"
        const val TIMEOUT_MS = 5_000L
    }
}
