package com.github.terminallauncher.ui

import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import com.github.terminallauncher.MainActivity
import com.github.terminallauncher.core.Messages
import com.github.terminallauncher.platform.homeHolder
import com.github.terminallauncher.platform.setHomeHolder
import com.github.terminallauncher.platform.shell
import com.github.terminallauncher.platform.userIdsByName
import org.junit.AfterClass
import org.junit.BeforeClass
import org.junit.Rule
import org.junit.rules.RuleChain
import org.junit.Test

/**
 * Work profile and Private space driven from the terminal, on an AVD with Android 15+. The launcher must hold
 * the Home role and be in front: that is what lets it call requestQuietModeEnabled and see the Private space.
 */
class ProfilesTest {
    val compose = createAndroidComposeRule<MainActivity>()

    @get:Rule
    val rules: RuleChain = NameAsked.before(compose)

    private fun type(line: String) {
        val input = compose.onNodeWithTag(INPUT_TAG)
        input.performTextClearance()
        input.performTextInput(line)
    }

    private fun run(line: String) {
        type(line)
        compose.onNodeWithTag(INPUT_TAG).performImeAction()
    }

    private fun shown(text: String) = compose.onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty()

    /** Types [query] until its chips show [label] (or stop showing it), since the catalog follows a broadcast. */
    private fun awaitChip(query: String, label: String, present: Boolean) {
        compose.waitUntil(TIMEOUT_MS) {
            type(query)
            compose.waitForIdle()
            shown(label) == present
        }
    }

    @Test
    fun workProfile_pauseHidesItsApps_resumeBringsThemBack() {
        // A previous run may have left the profile paused; start-user does not lift quiet mode
        run("profilo lavoro riprendi")
        awaitChip("contacts", "Contacts ${Messages.WORK_MARK}", present = true)
        run("profilo lavoro pausa")
        compose.waitUntil(TIMEOUT_MS) { shown(Messages.WORK_PAUSED) }
        awaitChip("contacts", "Contacts ${Messages.WORK_MARK}", present = false)
        compose.waitUntil(TIMEOUT_MS) { shown("Contacts") }
        run("profilo lavoro riprendi")
        compose.waitUntil(TIMEOUT_MS) { shown(Messages.WORK_RESUMED) }
        awaitChip("contacts", "Contacts ${Messages.WORK_MARK}", present = true)
    }

    @Test
    fun privateSpace_closeHidesItsApps_openBringsThemBack() {
        run("privato apri")
        awaitChip("chrome", "Chrome ${Messages.PRIVATE_MARK}", present = true)
        run("privato chiudi")
        compose.waitUntil(TIMEOUT_MS) { shown(Messages.PRIVATE_CLOSED) }
        awaitChip("chrome", "Chrome ${Messages.PRIVATE_MARK}", present = false)
        run("privato apri")
        compose.waitUntil(TIMEOUT_MS) { shown(Messages.PRIVATE_OPENED) }
        awaitChip("chrome", "Chrome ${Messages.PRIVATE_MARK}", present = true)
    }

    companion object {
        private const val TIMEOUT_MS = 15_000L
        private const val PACKAGE = "com.github.terminallauncher"

        private var originalHome: String? = null
        private var createdUserIds = emptyList<Int>()

        @JvmStatic
        @BeforeClass
        fun holdHomeRoleWithProfiles() {
            originalHome = homeHolder()
            setHomeHolder(PACKAGE)
            val before = userIdsByName()
            val users = shell("pm list users")
            if (":lavoro:" !in users) shell("pm create-user --profileOf 0 --managed lavoro")
            if (":privato:" !in users) {
                shell("pm create-user --profileOf 0 --user-type android.os.usertype.profile.PRIVATE privato")
            }
            val after = userIdsByName()
            createdUserIds = after.filterKeys { it !in before }.values.toList()
            after.filterKeys { it == "lavoro" || it == "privato" }.values.forEach { shell("am start-user $it") }
        }

        @JvmStatic
        @AfterClass
        fun restoreInitialState() {
            createdUserIds.forEach { shell("pm remove-user $it") }
            setHomeHolder(originalHome)
        }
    }
}
