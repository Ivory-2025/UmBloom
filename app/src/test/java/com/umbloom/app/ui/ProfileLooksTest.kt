package com.umbloom.app.ui

import com.umbloom.app.ui.profile.ProfileHeaderStyle
import com.umbloom.app.ui.profile.ProfilePicture
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ProfileLooksTest {
    private val codes = ProfilePicture.entries.map { it.code } to ProfileHeaderStyle.entries.map { it.code }

    @Test
    fun codesAreUniqueAndFitTheDatabaseRule() {
        for (list in listOf(codes.first, codes.second)) {
            assertEquals(list.size, list.toSet().size)
            assertTrue(list.all { Regex("^[a-z_]{1,20}$").matches(it) })
        }
    }

    @Test
    fun savedCodeIsFoundAgainAndUnknownOnesUseTheDefault() {
        ProfilePicture.entries.forEach { assertEquals(it, ProfilePicture.of(it.code)) }
        ProfileHeaderStyle.entries.forEach { assertEquals(it, ProfileHeaderStyle.of(it.code)) }
        assertEquals(ProfilePicture.LETTER, ProfilePicture.of("from_a_newer_app"))
        assertEquals(ProfileHeaderStyle.FOREST, ProfileHeaderStyle.of(null))
    }
}
