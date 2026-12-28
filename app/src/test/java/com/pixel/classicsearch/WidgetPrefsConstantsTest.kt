package com.pixel.classicsearch

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetPrefsConstantsTest {

    @Test
    fun `preset action constants match expected identifier keys`() {
        assertEquals("default", WidgetPrefs.ACTION_DEFAULT)
        assertEquals("voice_search", WidgetPrefs.ACTION_VOICE_SEARCH)
        assertEquals("gemini", WidgetPrefs.ACTION_GEMINI)
        assertEquals("google_lens", WidgetPrefs.ACTION_GOOGLE_LENS)
        assertEquals("ai_mode", WidgetPrefs.ACTION_AI_MODE)
        assertEquals("chatgpt", WidgetPrefs.ACTION_CHATGPT)
        assertEquals("perplexity", WidgetPrefs.ACTION_PERPLEXITY)
        assertEquals("qr_scanner", WidgetPrefs.ACTION_QR_SCANNER)
        assertEquals("browser_brave", WidgetPrefs.ACTION_BROWSER_BRAVE)
        assertEquals("browser_firefox", WidgetPrefs.ACTION_BROWSER_FIREFOX)
        assertEquals("browser_cromite", WidgetPrefs.ACTION_BROWSER_CROMITE)
        assertEquals("app:", WidgetPrefs.PREFIX_APP)
    }

    @Test
    fun `custom app action prefix detection works correctly`() {
        val customAppAction = "${WidgetPrefs.PREFIX_APP}com.example.myapp"
        assertTrue(customAppAction.startsWith(WidgetPrefs.PREFIX_APP))
        assertEquals("com.example.myapp", customAppAction.removePrefix(WidgetPrefs.PREFIX_APP))
    }

    @Test
    fun `surface styles and icon styles index definitions are sound`() {
        assertEquals(0, WidgetPrefs.SURFACE_DEEP_RING)
        assertEquals(1, WidgetPrefs.SURFACE_PASTEL)
        assertEquals(2, WidgetPrefs.SURFACE_RICH_ACCENT)
        assertEquals(3, WidgetPrefs.SURFACE_AMOLED)

        assertEquals(0, WidgetPrefs.ICON_ADAPTIVE_EMERALD)
        assertEquals(1, WidgetPrefs.ICON_DYNAMIC_MONET)
        assertEquals(2, WidgetPrefs.ICON_CLASSIC_COLOR)
    }

    @Test
    fun `corner radius migrates legacy 28dp once and allows 28dp after migration`() {
        // First read on legacy install with saved 28dp migrates once to 31dp
        val (firstValue, shouldPersistFirst) = WidgetPrefs.resolveCornerRadiusDp(
            saved = 28,
            alreadyMigrated = false
        )
        assertEquals(31, firstValue)
        assertTrue(shouldPersistFirst)

        // First read with non-legacy value keeps value and marks migrated
        val (customFirst, shouldPersistCustom) = WidgetPrefs.resolveCornerRadiusDp(
            saved = 20,
            alreadyMigrated = false
        )
        assertEquals(20, customFirst)
        assertTrue(shouldPersistCustom)

        // Subsequent read after migration preserves user-selected 28dp!
        val (userSelected28, shouldPersistAgain) = WidgetPrefs.resolveCornerRadiusDp(
            saved = 28,
            alreadyMigrated = true
        )
        assertEquals(28, userSelected28)
        assertFalse(shouldPersistAgain)
    }

    @Test
    fun `corner radius clamps values within supported 12 to 31dp range`() {
        assertEquals(12, WidgetPrefs.resolveCornerRadiusDp(saved = 4, alreadyMigrated = true).first)
        assertEquals(31, WidgetPrefs.resolveCornerRadiusDp(saved = 50, alreadyMigrated = true).first)
        assertEquals(12, WidgetPrefs.resolveCornerRadiusDp(saved = 0, alreadyMigrated = false).first)
        assertEquals(31, WidgetPrefs.resolveCornerRadiusDp(saved = 99, alreadyMigrated = false).first)
    }
}
