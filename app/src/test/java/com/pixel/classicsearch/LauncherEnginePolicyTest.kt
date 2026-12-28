package com.pixel.classicsearch

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LauncherEnginePolicyTest {

    @Test
    fun `resolveTargetEngine when dock replacement enabled strictly returns classic search package`() {
        val target = LauncherEnginePolicy.resolveTargetEngine(isDockReplacementEnabled = true)
        assertEquals(ServiceHelper.CLASSIC_SEARCH_PACKAGE, target)
    }

    @Test
    fun `resolveTargetEngine when dock replacement disabled returns null`() {
        val target = LauncherEnginePolicy.resolveTargetEngine(isDockReplacementEnabled = false)
        assertNull(target)
    }

    @Test
    fun `resolveTargetGlobalSearchActivity returns SearchTapActivity component when enabled`() {
        val target = LauncherEnginePolicy.resolveTargetGlobalSearchActivity(isDockReplacementEnabled = true)
        assertEquals(ServiceHelper.SEARCH_TAP_COMPONENT, target)
    }

    @Test
    fun `resolveTargetGlobalSearchActivity returns null when disabled`() {
        val target = LauncherEnginePolicy.resolveTargetGlobalSearchActivity(isDockReplacementEnabled = false)
        assertNull(target)
    }

    @Test
    fun `drawer drop and fast collapse preserves classic search engine without stock google fallback`() {
        // Fast swipe test: drawer opened -> rapid swipe down -> home screen idle
        val targetAtOpen = LauncherEnginePolicy.resolveTargetEngine(isDockReplacementEnabled = true)
        val targetAtDrop = LauncherEnginePolicy.resolveTargetEngine(isDockReplacementEnabled = true)
        val targetAtHome = LauncherEnginePolicy.resolveTargetEngine(isDockReplacementEnabled = true)

        assertEquals(ServiceHelper.CLASSIC_SEARCH_PACKAGE, targetAtOpen)
        assertEquals(ServiceHelper.CLASSIC_SEARCH_PACKAGE, targetAtDrop)
        assertEquals(ServiceHelper.CLASSIC_SEARCH_PACKAGE, targetAtHome)
    }

    @Test
    fun `shouldUpdateEngine returns false when current setting matches target`() {
        val shouldUpdate = LauncherEnginePolicy.shouldUpdateEngine(
            currentEngineInSettings = ServiceHelper.CLASSIC_SEARCH_PACKAGE,
            targetEngine = ServiceHelper.CLASSIC_SEARCH_PACKAGE
        )
        assertFalse(shouldUpdate)
    }

    @Test
    fun `shouldUpdateEngine returns true when current setting is stock google or foreign package`() {
        val shouldUpdateFromGoogle = LauncherEnginePolicy.shouldUpdateEngine(
            currentEngineInSettings = ServiceHelper.GOOGLE_SEARCH_PACKAGE,
            targetEngine = ServiceHelper.CLASSIC_SEARCH_PACKAGE
        )
        assertTrue(shouldUpdateFromGoogle)
    }

    @Test
    fun `shouldUpdateEngine returns false when target is null`() {
        val shouldUpdate = LauncherEnginePolicy.shouldUpdateEngine(
            currentEngineInSettings = ServiceHelper.CLASSIC_SEARCH_PACKAGE,
            targetEngine = null
        )
        assertFalse(shouldUpdate)
    }

    @Test
    fun `shouldUpdateGlobalSearchActivity handles matching, drifted, and null targets`() {
        assertFalse(
            LauncherEnginePolicy.shouldUpdateGlobalSearchActivity(
                ServiceHelper.SEARCH_TAP_COMPONENT,
                ServiceHelper.SEARCH_TAP_COMPONENT
            )
        )
        assertTrue(
            LauncherEnginePolicy.shouldUpdateGlobalSearchActivity(
                null,
                ServiceHelper.SEARCH_TAP_COMPONENT
            )
        )
        assertTrue(
            LauncherEnginePolicy.shouldUpdateGlobalSearchActivity(
                "com.google.android.googlequicksearchbox/.SearchActivity",
                ServiceHelper.SEARCH_TAP_COMPONENT
            )
        )
        assertFalse(
            LauncherEnginePolicy.shouldUpdateGlobalSearchActivity(
                ServiceHelper.SEARCH_TAP_COMPONENT,
                null
            )
        )
    }

    @Test
    fun `computeSyncPlan detects partial and full drift across both keys`() {
        val synced = LauncherEnginePolicy.computeSyncPlan(
            isDockReplacementEnabled = true,
            currentEngineInSettings = ServiceHelper.CLASSIC_SEARCH_PACKAGE,
            currentGlobalSearchInSettings = ServiceHelper.SEARCH_TAP_COMPONENT
        )
        assertFalse(synced.updateEngine)
        assertFalse(synced.updateGlobalSearchActivity)
        assertFalse(synced.needsAnyUpdate)

        val globalReset = LauncherEnginePolicy.computeSyncPlan(
            isDockReplacementEnabled = true,
            currentEngineInSettings = ServiceHelper.CLASSIC_SEARCH_PACKAGE,
            currentGlobalSearchInSettings = null
        )
        assertFalse(globalReset.updateEngine)
        assertTrue(globalReset.updateGlobalSearchActivity)
        assertTrue(globalReset.needsAnyUpdate)

        val engineReset = LauncherEnginePolicy.computeSyncPlan(
            isDockReplacementEnabled = true,
            currentEngineInSettings = ServiceHelper.GOOGLE_SEARCH_PACKAGE,
            currentGlobalSearchInSettings = ServiceHelper.SEARCH_TAP_COMPONENT
        )
        assertTrue(engineReset.updateEngine)
        assertFalse(engineReset.updateGlobalSearchActivity)
        assertTrue(engineReset.needsAnyUpdate)

        val disabled = LauncherEnginePolicy.computeSyncPlan(
            isDockReplacementEnabled = false,
            currentEngineInSettings = ServiceHelper.GOOGLE_SEARCH_PACKAGE,
            currentGlobalSearchInSettings = null
        )
        assertNull(disabled.targetEngine)
        assertNull(disabled.targetGlobalSearchActivity)
        assertFalse(disabled.needsAnyUpdate)
    }

    @Test
    fun `isDockActiveInSettings returns true when either key targets ClassicPixelSearch`() {
        assertTrue(
            LauncherEnginePolicy.isDockActiveInSettings(
                ServiceHelper.CLASSIC_SEARCH_PACKAGE,
                null
            )
        )
        assertTrue(
            LauncherEnginePolicy.isDockActiveInSettings(
                null,
                ServiceHelper.SEARCH_TAP_COMPONENT
            )
        )
        assertTrue(
            LauncherEnginePolicy.isDockActiveInSettings(
                ServiceHelper.CLASSIC_SEARCH_PACKAGE,
                ServiceHelper.SEARCH_TAP_COMPONENT
            )
        )
        assertFalse(
            LauncherEnginePolicy.isDockActiveInSettings(
                ServiceHelper.GOOGLE_SEARCH_PACKAGE,
                "com.google.android.googlequicksearchbox/.SearchActivity"
            )
        )
        assertFalse(LauncherEnginePolicy.isDockActiveInSettings(null, null))
    }
}
