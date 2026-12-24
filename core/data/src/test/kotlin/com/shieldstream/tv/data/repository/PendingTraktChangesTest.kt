package com.shieldstream.tv.data.repository

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.shieldstream.tv.data.repository.PendingTraktChange.Kind
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class PendingTraktChangesTest {

    private val prefs = ApplicationProvider.getApplicationContext<Context>().getSharedPreferences("pending_test", Context.MODE_PRIVATE)
    private val queue get() = PendingTraktChanges(prefs, Json)

    @Before
    fun clear() {
        prefs.edit().clear().commit()
    }

    @Test
    fun `the last change of a title replaces the previous one and survives a restart`() {
        queue.add("a", listOf(PendingTraktChange(Kind.LIST_ADD, "MOVIE_1", at = 1), PendingTraktChange(Kind.HISTORY_ADD, "movie:1", at = 1)))
        queue.add("a", listOf(PendingTraktChange(Kind.LIST_REMOVE, "MOVIE_1", at = 2)))

        assertEquals(listOf(Kind.HISTORY_ADD, Kind.LIST_REMOVE), queue.all("a").map { it.kind })
        assertEquals(emptyList<PendingTraktChange>(), queue.all("b"))
    }

    @Test
    fun `a newer change is kept when the older one finishes sending`() {
        val old = PendingTraktChange(Kind.PROGRESS, "movie:1", at = 1, percent = 10f)
        val newer = old.copy(at = 2, percent = 40f)
        queue.add("a", listOf(old))
        queue.add("a", listOf(newer))

        queue.remove("a", listOf(old))
        assertEquals(listOf(newer), queue.all("a"))

        queue.dropPlayback("a", listOf("movie:1"))
        assertEquals(emptyList<PendingTraktChange>(), queue.all("a"))
    }
}
