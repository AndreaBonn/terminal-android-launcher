package com.github.terminallauncher.core

import org.junit.Assert.assertEquals
import org.junit.Test

class ProfileKindMappingTest {
    @Test
    fun knownTypes_mapToTheirKind() {
        assertEquals(ProfileKind.WORK, ProfileKinds.fromUserType("android.os.usertype.profile.MANAGED"))
        assertEquals(ProfileKind.PRIVATE, ProfileKinds.fromUserType("android.os.usertype.profile.PRIVATE"))
        assertEquals(ProfileKind.CLONE, ProfileKinds.fromUserType("android.os.usertype.profile.CLONE"))
    }

    @Test
    fun unknownOrMissingType_isWork() {
        assertEquals(ProfileKind.WORK, ProfileKinds.fromUserType(null))
        assertEquals(ProfileKind.WORK, ProfileKinds.fromUserType("android.os.usertype.profile.FUTURE"))
    }
}
