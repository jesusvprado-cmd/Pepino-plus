package com.shieldstream.tv.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProfileManagementTest {
    @Test
    fun unlockedProfilesDoNotRequireManagementPin() {
        assertNull(ProfileManagement.pinProfile(listOf(profile("adult"), profile("kids", kids = true))))
    }

    @Test
    fun adultPinIsPreferredForManagement() {
        val kids = profile("kids", kids = true, locked = true)
        val adult = profile("adult", locked = true)
        assertEquals(adult, ProfileManagement.pinProfile(listOf(kids, adult)))
    }

    @Test
    fun anyPinProtectsManagementWhenNoAdultPinExists() {
        val kids = profile("kids", kids = true, locked = true)
        assertEquals(kids, ProfileManagement.pinProfile(listOf(profile("adult"), kids)))
    }

    @Test
    fun managingOtherProfilesFromSettingsAsksForTheManagementPinOnlyWhenItWasNotEntered() {
        val manager = profile("manager", locked = true)
        val other = profile("other", locked = true)
        val open = profile("open")
        val all = listOf(manager, other, open)
        assertEquals(manager, ProfileManagement.profilesPin(other, all))
        assertNull(ProfileManagement.profilesPin(manager, all))
        // Sin PIN propio, para entrar en Ajustes ya se pidió el de administración.
        assertNull(ProfileManagement.profilesPin(open, all))
        assertNull(ProfileManagement.profilesPin(open, listOf(open)))
    }

    @Test
    fun profilePinsMatchOnlyTheirOwnProfileAndPin() {
        val first = profile("first", locked = true)
        val second = profile("second", locked = true)
        assertTrue(ProfilePin.matches(first, "1234"))
        assertFalse(ProfilePin.matches(first, "0000"))
        assertNotEquals(ProfilePin.hash(first.id, "1234"), ProfilePin.hash(second.id, "1234"))
    }

    @Test
    fun settingsAreOpenWhenNoProfileHasPin() {
        val adult = profile("adult")
        val kids = profile("kids", kids = true)
        assertFalse(ProfileManagement.settingsNeedPin(adult, listOf(adult, kids)))
        assertFalse(ProfileManagement.settingsNeedPin(kids, listOf(adult, kids)))
    }

    @Test
    fun settingsNeedPinFromKidsOrUnlockedProfilesWhenAnyPinExists() {
        val adult = profile("adult", locked = true)
        val guest = profile("guest")
        val kids = profile("kids", kids = true)
        val all = listOf(adult, guest, kids)
        assertTrue(ProfileManagement.settingsNeedPin(kids, all))
        assertTrue(ProfileManagement.settingsNeedPin(guest, all))
        // En el perfil de adulto con PIN ya se pidió al entrar.
        assertFalse(ProfileManagement.settingsNeedPin(adult, all))
    }

    @Test
    fun kidsWithPinStillNeedTheManagementPinForSettings() {
        val adult = profile("adult", locked = true)
        val kids = profile("kids", kids = true, locked = true)
        assertTrue(ProfileManagement.settingsNeedPin(kids, listOf(adult, kids)))
    }

    @Test
    fun settingsAreHiddenInKidsProfilesUnlessAllProfilesAreKids() {
        val adult = profile("adult")
        val kids = profile("kids", kids = true)
        assertTrue(ProfileManagement.settingsVisible(adult, listOf(adult, kids)))
        assertFalse(ProfileManagement.settingsVisible(kids, listOf(adult, kids)))
        assertTrue(ProfileManagement.settingsVisible(kids, listOf(kids)))
    }

    private fun profile(id: String, kids: Boolean = false, locked: Boolean = false) = Profile(
        id = id,
        name = id,
        avatar = 0,
        kids = kids,
        pinHash = if (locked) ProfilePin.hash(id, "1234") else null,
    )
}
