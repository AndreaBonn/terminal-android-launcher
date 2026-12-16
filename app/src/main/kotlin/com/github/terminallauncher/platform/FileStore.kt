package com.github.terminallauncher.platform

import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/**
 * Small text files in the app's private directory. Writes go to a temporary file and are moved into place
 * atomically, so a crash mid-write never leaves half a file. A file that does not decode is renamed to
 * `<name>.corrupt` (kept for inspection) and the default is used.
 */
class FileStore(private val directory: File) {

    fun save(name: String, text: String) {
        val temporary = File(directory, "$name$TEMP_SUFFIX")
        temporary.writeText(text)
        Files.move(temporary.toPath(), File(directory, name).toPath(), StandardCopyOption.ATOMIC_MOVE)
    }

    fun <T> load(name: String, decode: (String) -> T, default: T): T {
        val file = File(directory, name)
        if (!file.exists()) return default
        return try {
            decode(file.readText())
        } catch (_: IllegalArgumentException) {
            file.renameTo(File(directory, "$name$CORRUPT_SUFFIX"))
            default
        }
    }

    private companion object {
        const val TEMP_SUFFIX = ".tmp"
        const val CORRUPT_SUFFIX = ".corrupt"
    }
}
