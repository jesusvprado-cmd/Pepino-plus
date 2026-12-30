package com.shieldstream.tv.data.repository

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.shieldstream.tv.domain.ProfileRepository
import com.shieldstream.tv.model.Profile
import com.shieldstream.tv.model.ProfilePin
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class ProfilePinCheckerImplTest {

    private val context = ApplicationProvider.getApplicationContext<Application>()
    private val profiles = mockk<ProfileRepository>()

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `after five failures even the right pin waits, also when the app is reopened`() = runBlocking {
        val profile = Profile(id = "a", name = "A", avatar = 0, pinHash = ProfilePin.hash("1234"))
        val checker = ProfilePinCheckerImpl(context, profiles)
        repeat(5) { assertFalse(checker.check(profile, "0000")) }

        assertFalse(checker.check(profile, "1234"))
        val reopened = ProfilePinCheckerImpl(context, profiles)
        assertFalse(reopened.check(profile, "1234"))
        assertEquals(5, reopened.attempts("a").failures)
        assertEquals(0, reopened.attempts("b").failures)
    }

    @Test
    fun `the right pin clears the failures`() = runBlocking {
        val profile = Profile(id = "c", name = "C", avatar = 0, pinHash = ProfilePin.hash("1234"))
        val checker = ProfilePinCheckerImpl(context, profiles)
        assertFalse(checker.check(profile, "0000"))
        assertTrue(checker.check(profile, "1234"))
        assertEquals(0, checker.attempts("c").failures)
    }

    @Test
    fun `an old pin is saved again in the new format`() = runBlocking {
        // SHA-256 de "bambi-pin:d:1234", como lo guardaban las versiones anteriores.
        val old = java.security.MessageDigest.getInstance("SHA-256").digest("bambi-pin:d:1234".toByteArray())
            .joinToString("") { "%02x".format(it) }
        val profile = Profile(id = "d", name = "D", avatar = 0, pinHash = old)
        val saved = slot<Profile>()
        every { profiles.profiles } returns MutableStateFlow(listOf(profile.copy(name = "Nuevo")))
        every { profiles.save(capture(saved)) } answers { saved.captured }

        assertTrue(ProfilePinCheckerImpl(context, profiles).check(profile, "1234"))

        verify(exactly = 1) { profiles.save(any()) }
        assertEquals("Nuevo", saved.captured.name)
        assertFalse(ProfilePin.isOldFormat(saved.captured))
        assertTrue(ProfilePin.matches(saved.captured, "1234"))
    }
}
