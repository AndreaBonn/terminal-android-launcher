package com.github.terminallauncher.platform

import android.os.ParcelFileDescriptor
import androidx.test.platform.app.InstrumentationRegistry

/** Runs a shell command as the `shell` user and returns its stdout. */
fun shell(command: String): String {
    val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
    val descriptor = automation.executeShellCommand(command)
    return ParcelFileDescriptor.AutoCloseInputStream(descriptor).bufferedReader().use { it.readText() }
}

/** Polls [condition] every 50 ms until it holds or [timeoutMs] passes; returns whether it held. */
fun waitFor(timeoutMs: Long, condition: () -> Boolean): Boolean {
    val deadline = System.currentTimeMillis() + timeoutMs
    while (System.currentTimeMillis() < deadline) {
        if (condition()) return true
        Thread.sleep(POLL_MS)
    }
    return condition()
}

private const val HOME_ROLE = "android.app.role.HOME"

/** Package holding the Home role for user 0, or null when nobody does. */
fun homeHolder(): String? = shell("cmd role get-role-holders $HOME_ROLE").trim().lineSequence().firstOrNull()
    ?.takeIf { it.isNotBlank() }

/** Gives the Home role to [packageName]; with null, takes it away from the current holder. */
fun setHomeHolder(packageName: String?) {
    if (packageName != null) {
        shell("cmd role add-role-holder $HOME_ROLE $packageName 0")
    } else {
        homeHolder()?.let { shell("cmd role remove-role-holder $HOME_ROLE $it 0") }
    }
}

/** Ids of the users listed by `pm list users`, keyed by their name. */
fun userIdsByName(): Map<String, Int> =
    Regex("UserInfo\\{(\\d+):([^:]*):").findAll(shell("pm list users")).associate { it.groupValues[2] to it.groupValues[1].toInt() }

private const val POLL_MS = 50L
