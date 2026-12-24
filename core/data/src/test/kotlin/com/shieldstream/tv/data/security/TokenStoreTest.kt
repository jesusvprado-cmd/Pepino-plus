package com.shieldstream.tv.data.security

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class TokenStoreTest {

    @Test
    fun `a passing failure never wipes the keys`() {
        var opened = 0
        var resets = 0

        val store = TokenStore.openOrRebuild(
            open = { if (++opened < 3) error("busy") else "keys" },
            reset = { resets++ },
            pauseMs = 0,
        )

        assertEquals("keys", store)
        assertEquals(0, resets)
    }

    @Test
    fun `a damaged store is rebuilt once`() {
        var damaged = true
        var resets = 0

        val store = TokenStore.openOrRebuild(
            open = { if (damaged) error("damaged") else "empty" },
            reset = {
                resets++
                damaged = false
            },
            pauseMs = 0,
        )

        assertEquals("empty", store)
        assertEquals(1, resets)
    }

    @Test
    fun `without any store the app still opens and keeps the keys until it closes`() {
        assertNull(TokenStore.openOrRebuild<String>(open = { error("no") }, reset = { error("no") }, pauseMs = 0))

        // Robolectric no tiene el almacén de claves de Android: es justo ese caso.
        val store = TokenStore(ApplicationProvider.getApplicationContext<Context>())
        store.setSecret("name", "value")
        assertEquals("value", store.getSecret("name"))
        store.setSecret("name", null)
        assertNull(store.getSecret("name"))
    }
}
