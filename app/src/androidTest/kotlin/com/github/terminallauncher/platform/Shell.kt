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

/** Package of the activity that answers the Home button now (the launcher under test or the system one). */
private fun homePackage(): String? = shell("cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.HOME")
    .trim().lineSequence().lastOrNull()?.substringBefore('/')?.takeIf { it.isNotBlank() }

private fun topResumed(): String =
    shell("dumpsys activity activities").lineSequence().firstOrNull { it.contains("topResumedActivity") }.orEmpty()

/**
 * Sends the Home key and returns only once Home is the top resumed activity. The key is asynchronous: a bare
 * `input keyevent KEYCODE_HOME` returns before the system starts Home, and that late start lands on whatever
 * the next test has just launched. Measured on the AVD: it hid the ComponentActivity of a compose rule 22 ms
 * after its start, and `Instrumentation.startActivitySync` (no timeout) waited for it for good (B3).
 * When Home is already on top nothing is sent, so no Home start stays in flight.
 */
fun pressHomeAndWait(timeoutMs: Long = HOME_TIMEOUT_MS) {
    val home = checkNotNull(homePackage()) { "no activity answers the Home intent" }
    if (topResumed().contains(home)) return
    shell("input keyevent KEYCODE_HOME")
    check(waitFor(timeoutMs) { topResumed().contains(home) }) { "Home ($home) not on top after $timeoutMs ms: ${topResumed()}" }
}

private const val HOME_TIMEOUT_MS = 10_000L
private const val POLL_MS = 50L
