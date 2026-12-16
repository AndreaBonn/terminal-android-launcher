package com.github.terminallauncher.platform

import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.logging.Level
import java.util.logging.Logger

/**
 * Small text files in the app's private directory. Writes go to a temporary file and are moved into place
 * atomically, so a crash mid-write never leaves half a file. A file that does not decode is renamed to
 * `<name>.corrupt` (kept for inspection) and the default is used.
 */
class FileStore(private val directory: File) {

    /** False when the file could not be written (storage full, no permission): the caller keeps going. */
    fun save(name: String, text: String): Boolean = try {
        val temporary = File(directory, "$name$TEMP_SUFFIX")
        temporary.writeText(text)
        Files.move(temporary.toPath(), File(directory, name).toPath(), StandardCopyOption.ATOMIC_MOVE)
        true
    } catch (error: IOException) {
        LOG.log(Level.WARNING, "cannot write $name", error)
        false
    }

    fun <T> load(name: String, decode: (String) -> T, default: T): T {
        val file = File(directory, name)
        if (!file.exists()) return default
        return try {
            decode(file.readText())
        } catch (_: IllegalArgumentException) {
            file.renameTo(File(directory, "$name$CORRUPT_SUFFIX"))
            default
        } catch (error: IOException) {
            // An unreadable file must not take the Home screen down at every start
            LOG.log(Level.WARNING, "cannot read $name", error)
            file.renameTo(File(directory, "$name$CORRUPT_SUFFIX"))
            default
        }
    }

    private companion object {
        const val TEMP_SUFFIX = ".tmp"
        const val CORRUPT_SUFFIX = ".corrupt"
        // java.util.logging reaches logcat on Android and also runs in JVM unit tests
        val LOG: Logger = Logger.getLogger("FileStore")
    }
}
