package com.zeroui.template.feature.main

import com.zeroui.template.data.AppSettings
import org.junit.Assert.*
import org.junit.Test

class MainTabsTest {
    @Test fun homeAndKeysArePinnedAheadOfPersistedOrder() {
        val result = AppSettings(navOrder = "Settings,Components,Keys,Home").navLayout()
        assertEquals(listOf(MainTab.Home, MainTab.Keys, MainTab.Settings, MainTab.Components), result.order)
    }

    @Test fun importedUnknownDuplicateAndHiddenTabsCannotRemovePinnedPages() {
        val result = AppSettings(navOrder = "Unknown,Settings,Settings", navHidden = "Home,Keys").navLayout()
        assertEquals(listOf(MainTab.Home, MainTab.Keys), result.order.take(2))
        assertEquals(MainTab.entries.toSet(), result.order.toSet())
        assertEquals(4, result.order.size)
        assertTrue(result.hidden.isEmpty())
    }
}
