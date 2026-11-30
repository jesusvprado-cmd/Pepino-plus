package com.shieldstream.tv.home

import com.shieldstream.tv.ui.component.TopTab
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MainScreenBackTest {

    @Test
    fun `exit confirmation requires the root top bar to be focused`() {
        assertTrue(shouldRequestExit(categoryOpen = false, topBarFocused = true))
        assertFalse(shouldRequestExit(categoryOpen = false, topBarFocused = false))
        assertFalse(shouldRequestExit(categoryOpen = true, topBarFocused = true))
        assertFalse(shouldRequestExit(categoryOpen = true, topBarFocused = false))
    }

    @Test
    fun `back from another tab returns home before asking to exit`() {
        assertTrue(backReturnsHome(TopTab.SEARCH, exitDialogShown = false))
        assertTrue(backReturnsHome(TopTab.MY_LIST, exitDialogShown = false))
        assertFalse(backReturnsHome(TopTab.HOME, exitDialogShown = false))
        assertFalse(backReturnsHome(TopTab.SEARCH, exitDialogShown = true))
    }
}
