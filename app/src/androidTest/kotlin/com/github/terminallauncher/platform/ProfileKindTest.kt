package com.github.terminallauncher.platform

import android.os.UserHandle
import androidx.test.platform.app.InstrumentationRegistry
import com.github.terminallauncher.core.ProfileKind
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

        @JvmStatic
        @BeforeClass
        fun createProfiles() {
            shell("cmd role add-role-holder android.app.role.HOME com.github.terminallauncher 0")
            val users = shell("pm list users")
            val types = mapOf(
                "lavoro" to "--managed",
                "privato" to "--user-type android.os.usertype.profile.PRIVATE",
                "clone" to "--user-type android.os.usertype.profile.CLONE",
            )
            types.filterKeys { ":$it:" !in users }.forEach { (name, flag) ->
                shell("pm create-user --profileOf 0 $flag $name")
            }
            Regex("UserInfo\\{(\\d+):(lavoro|privato|clone):").findAll(shell("pm list users"))
                .forEach { shell("am start-user ${it.groupValues[1]}") }
        }
    }
}
