package com.shieldstream.tv.home

import android.content.ComponentName
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.pressKey
import androidx.test.core.app.ApplicationProvider
import com.shieldstream.tv.model.CatalogItem
import com.shieldstream.tv.model.CatalogRow
import com.shieldstream.tv.model.ContinueInfo
import com.shieldstream.tv.model.MediaType
import com.shieldstream.tv.model.RowStyle
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.rules.TestRule
import org.junit.runner.RunWith
import org.junit.runners.model.Statement
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** «Quitar» en «Seguir viendo»: el cursor pasa a la carátula de al lado, en el mismo sitio de la pantalla. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w960dp-h540dp-land-mdpi")
class RemoveFromRowTest {
    private val composeRule = createComposeRule()
    private val registerActivity = TestRule { base, _ ->
        object : Statement() {
            override fun evaluate() {
                val context = ApplicationProvider.getApplicationContext<android.content.Context>()
                shadowOf(context.packageManager).addActivityIfNotPresent(ComponentName(context, ComponentActivity::class.java))
                base.evaluate()
            }
        }
    }

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(registerActivity).around(composeRule)

    private var items by mutableStateOf(emptyList<CatalogItem>())
    private var pendingRemoval: CatalogItem? = null

    private fun show(count: Int) {
        items = (0 until count).map {
            CatalogItem(id = "$it", imdbId = null, type = MediaType.MOVIE, title = "T$it", overview = "", posterUrl = null, backdropUrl = null, year = null, rating = null)
        }
        composeRule.setContent {
            RowsBrowser(
                rows = listOf(
                    CatalogRow("continue", "Seguir viendo", items, RowStyle.CONTINUE, progress = items.associate { it.key to ContinueInfo(0.5f, "1 h") }),
                ),
                onItemClick = {},
                onRemoveContinue = { pendingRemoval = it },
                onRemoveMyList = {},
                onExitTop = null,
                onBack = {},
                centeredFocus = true,
            )
        }
        composeRule.waitForIdle()
    }

    private fun focused(): SemanticsNode = composeRule.onNode(isFocused()).fetchSemanticsNode()

    private fun SemanticsNode.words(): String {
        val own = config.getOrNull(SemanticsProperties.ContentDescription).orEmpty() + config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text }
        return (own + children.map { it.words() }).joinToString(" ")
    }

    private fun title() = Regex("T\\d+").find(focused().words())?.value

    private fun center() = focused().boundsInRoot.center.x

    private fun right(times: Int) = repeat(times) {
        composeRule.onNode(isFocused()).performKeyInput { pressKey(Key.DirectionRight) }
        composeRule.waitForIdle()
    }

    private fun remove(option: Int = 1) {
        composeRule.onNode(isFocused()).performSemanticsAction(SemanticsActions.OnLongClick)
        composeRule.waitForIdle()
        // La primera pulsación de OK suelta la que abrió el menú: aquí se usa la acción directamente.
        repeat(option) {
            composeRule.onNode(isFocused()).performKeyInput { pressKey(Key.DirectionDown) }
            composeRule.waitForIdle()
        }
        composeRule.onNode(isFocused()).performSemanticsAction(SemanticsActions.OnClick)
        composeRule.waitForIdle()
        // La fila tarda un poco en llegar sin el título; mientras, el cursor sigue en su carátula.
        pendingRemoval?.let { gone ->
            assertEquals(gone.title, title())
            items = items - gone
            pendingRemoval = null
        }
        composeRule.waitForIdle()
    }

    @Test
    fun `neighbour takes the place, far along a looping row`() {
        show(12)
        right(17)
        assertEquals("T5", title())
        val place = center()

        remove()
        assertEquals("T6", title())
        assertEquals(place, center(), 1f)

        remove()
        assertEquals("T7", title())
        assertEquals(place, center(), 1f)
    }

    @Test
    fun `row that stops looping keeps the cursor on the neighbour`() {
        show(8)
        right(11)
        assertEquals("T3", title())
        val place = center()

        remove()
        assertEquals("T4", title())
        assertEquals(place, center(), 1f)
    }

    @Test
    fun `last of a short row goes to the left`() {
        show(4)
        right(3)
        assertEquals("T3", title())

        remove()
        assertEquals("T2", title())
    }

    @Test
    fun `closing the menu gives the cursor back`() {
        show(12)
        right(9)
        val place = center()

        remove(option = 2)
        assertEquals("T9", title())
        assertEquals(place, center(), 1f)
    }
}
