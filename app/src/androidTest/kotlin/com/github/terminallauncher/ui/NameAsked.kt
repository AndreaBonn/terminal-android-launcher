package com.github.terminallauncher.ui

import androidx.test.platform.app.InstrumentationRegistry
import com.github.terminallauncher.platform.FileStore
import com.github.terminallauncher.platform.SettingsRepository
import org.junit.rules.ExternalResource
import org.junit.rules.RuleChain
import org.junit.rules.TestRule

/**
 * Tests that type commands into the real Activity need the first-start question already answered, or their first
 * line would be taken as the name. Writes `userAsked = true` into the app's settings.json before the Activity starts.
 */
object NameAsked {
    private val markAsked = object : ExternalResource() {
        override fun before() {
            val repository = SettingsRepository(FileStore(InstrumentationRegistry.getInstrumentation().targetContext.filesDir))
            repository.update(repository.current.copy(userAsked = true))
        }
    }

    /** [rule] (a compose rule that launches the Activity) wrapped so the file is prepared first. */
    fun before(rule: TestRule): RuleChain = RuleChain.outerRule(markAsked).around(rule)
}
