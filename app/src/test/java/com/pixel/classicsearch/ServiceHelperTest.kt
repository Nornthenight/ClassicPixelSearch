package com.pixel.classicsearch

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ServiceHelperTest {

    @Test
    fun `constants match Android 17 QPR2 dual dock replacement keys`() {
        assertEquals("selected_search_engine", ServiceHelper.KEY_SELECTED_SEARCH_ENGINE)
        assertEquals("search_global_search_activity", ServiceHelper.KEY_GLOBAL_SEARCH_ACTIVITY)
        assertEquals("android.app.role.SEARCH_ENGINE", ServiceHelper.ROLE_SEARCH_ENGINE)
        assertEquals(
            "com.pixel.classicsearch/com.pixel.classicsearch.SearchTapActivity",
            ServiceHelper.SEARCH_TAP_COMPONENT
        )
        assertEquals("com.google.android.apps.nexuslauncher", ServiceHelper.PIXEL_LAUNCHER_PACKAGE)
    }

    @Test
    fun `known Shizuku packages include official and Android 17 forks`() {
        assertTrue(ShizukuHelper.KNOWN_SHIZUKU_PACKAGES.contains("moe.shizuku.privileged.api"))
        assertTrue(ShizukuHelper.KNOWN_SHIZUKU_PACKAGES.contains("af.shizuku.plus.api"))
        assertTrue(ShizukuHelper.KNOWN_SHIZUKU_PACKAGES.contains("moe.shizuku.privileged.api.next"))
        assertTrue(ShizukuHelper.KNOWN_SHIZUKU_PACKAGES.contains("com.rushiranpise.shizuku"))
    }

    @Test
    fun `buildAdbEnableCommand contains grant, both keys, and launcher force-stop`() {
        val cmd = ServiceHelper.buildAdbEnableCommand()
        assertTrue(cmd.contains("adb shell pm grant ${ServiceHelper.CLASSIC_SEARCH_PACKAGE} android.permission.WRITE_SECURE_SETTINGS"))
        assertTrue(cmd.contains("settings put secure ${ServiceHelper.KEY_SELECTED_SEARCH_ENGINE} ${ServiceHelper.CLASSIC_SEARCH_PACKAGE}"))
        assertTrue(cmd.contains("settings put secure ${ServiceHelper.KEY_GLOBAL_SEARCH_ACTIVITY} ${ServiceHelper.SEARCH_TAP_COMPONENT}"))
        assertTrue(cmd.contains("am force-stop ${ServiceHelper.PIXEL_LAUNCHER_PACKAGE}"))
    }

    @Test
    fun `buildAdbRestoreCommand deletes both keys and restarts launcher`() {
        val cmd = ServiceHelper.buildAdbRestoreCommand()
        assertTrue(cmd.contains("settings delete secure ${ServiceHelper.KEY_SELECTED_SEARCH_ENGINE}"))
        assertTrue(cmd.contains("settings delete secure ${ServiceHelper.KEY_GLOBAL_SEARCH_ACTIVITY}"))
        assertTrue(cmd.contains("am force-stop ${ServiceHelper.PIXEL_LAUNCHER_PACKAGE}"))
    }

    @Test
    fun `isAccessibilityComponentPresent matches both full and short component names`() {
        val other = "com.example.tool/.MyService"
        assertFalse(ServiceHelper.isAccessibilityComponentPresent(null))
        assertFalse(ServiceHelper.isAccessibilityComponentPresent(""))
        assertFalse(ServiceHelper.isAccessibilityComponentPresent(other))

        assertTrue(ServiceHelper.isAccessibilityComponentPresent(ServiceHelper.SERVICE_COMPONENT))
        assertTrue(ServiceHelper.isAccessibilityComponentPresent(ServiceHelper.SERVICE_COMPONENT_SHORT))
        assertTrue(ServiceHelper.isAccessibilityComponentPresent("$other:${ServiceHelper.SERVICE_COMPONENT_SHORT}"))
        assertTrue(ServiceHelper.isAccessibilityComponentPresent(" ${ServiceHelper.SERVICE_COMPONENT} :$other"))
    }

    @Test
    fun `mergeAccessibilityService prevents duplicates for both full and short forms`() {
        assertNull(ServiceHelper.mergeAccessibilityService(ServiceHelper.SERVICE_COMPONENT))
        assertNull(ServiceHelper.mergeAccessibilityService(ServiceHelper.SERVICE_COMPONENT_SHORT))
        assertNull(
            ServiceHelper.mergeAccessibilityService(
                "com.example.a/.Svc:${ServiceHelper.SERVICE_COMPONENT_SHORT}:com.example.b/.Svc"
            )
        )

        assertEquals(
            ServiceHelper.SERVICE_COMPONENT,
            ServiceHelper.mergeAccessibilityService(null)
        )
        assertEquals(
            ServiceHelper.SERVICE_COMPONENT,
            ServiceHelper.mergeAccessibilityService("  ")
        )
        assertEquals(
            "com.example.a/.Svc:${ServiceHelper.SERVICE_COMPONENT}",
            ServiceHelper.mergeAccessibilityService("com.example.a/.Svc")
        )
    }

    @Test
    fun `DockReplacementStatus reports isAnyActive across all three mechanisms`() {
        assertFalse(ServiceHelper.DockReplacementStatus(false, false, false).isAnyActive)
        assertTrue(ServiceHelper.DockReplacementStatus(true, false, false).isAnyActive)
        assertTrue(ServiceHelper.DockReplacementStatus(false, true, false).isAnyActive)
        assertTrue(ServiceHelper.DockReplacementStatus(false, false, true).isAnyActive)
    }
}
