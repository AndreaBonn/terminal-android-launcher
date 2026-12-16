package com.github.terminallauncher.platform

import android.os.UserHandle
import androidx.test.platform.app.InstrumentationRegistry
import com.github.terminallauncher.core.ProfileKind
import org.junit.AfterClass
import org.junit.Assert.assertEquals
import org.junit.BeforeClass
import org.junit.Test

/** Android 15+ AVD with a managed, a private and a clone profile (created here if missing). */
class ProfileKindTest {
    private val profiles = ProfileManager(InstrumentationRegistry.getInstrumentation().targetContext)

    private fun handleOf(name: String): UserHandle {
        val id = Regex("UserInfo\\{(\\d+):$name:").find(shell("pm list users"))!!.groupValues[1].toInt()
        return UserHandle.getUserHandleForUid(id * PER_USER_RANGE)
    }

    @Test
    fun cloneProfile_isNotWork() {
        assertEquals(ProfileKind.CLONE, profiles.kindOf(handleOf("clone")))
    }

    @Test
    fun managedAndPrivateProfiles_keepTheirKind() {
        assertEquals(ProfileKind.WORK, profiles.kindOf(handleOf("lavoro")))
        assertEquals(ProfileKind.PRIVATE, profiles.kindOf(handleOf("privato")))
    }

    companion object {
        private const val PER_USER_RANGE = 100_000

        private var originalHome: String? = null
        private var createdUserIds = emptyList<Int>()

        @JvmStatic
        @AfterClass
        fun restoreInitialState() {
            createdUserIds.forEach { shell("pm remove-user $it") }
            setHomeHolder(originalHome)
        }

        @JvmStatic
        @BeforeClass
        fun createProfiles() {
            originalHome = homeHolder()
            setHomeHolder("com.github.terminallauncher")
            val before = userIdsByName()
            val users = shell("pm list users")
            val types = mapOf(
                "lavoro" to "--managed",
                "privato" to "--user-type android.os.usertype.profile.PRIVATE",
                "clone" to "--user-type android.os.usertype.profile.CLONE",
            )
            types.filterKeys { ":$it:" !in users }.forEach { (name, flag) ->
                shell("pm create-user --profileOf 0 $flag $name")
            }
            val after = userIdsByName()
            createdUserIds = after.filterKeys { it !in before }.values.toList()
            after.filterKeys { it in types }.values.forEach { shell("am start-user $it") }
        }
    }
}
