package com.pixel.classicsearch

import android.app.role.RoleManager
import android.content.Context
import android.provider.Settings
import android.util.Log

object ServiceHelper {
    private const val TAG = "ServiceHelper"
    const val GOOGLE_SEARCH_PACKAGE = "com.google.android.googlequicksearchbox"
    const val PIXEL_LAUNCHER_PACKAGE = "com.google.android.apps.nexuslauncher"
    const val CLASSIC_SEARCH_PACKAGE = "com.pixel.classicsearch"
    const val KEY_SELECTED_SEARCH_ENGINE = "selected_search_engine"
    const val KEY_GLOBAL_SEARCH_ACTIVITY = "search_global_search_activity"
    const val ROLE_SEARCH_ENGINE = "android.app.role.SEARCH_ENGINE"
    const val SEARCH_TAP_COMPONENT = "com.pixel.classicsearch/com.pixel.classicsearch.SearchTapActivity"

    const val SERVICE_COMPONENT = "com.pixel.classicsearch/com.pixel.classicsearch.LauncherStateService"
    const val SERVICE_COMPONENT_SHORT = "com.pixel.classicsearch/.LauncherStateService"

    data class DockReplacementStatus(
        val selectedSearchEngineActive: Boolean,
        val globalSearchActivityActive: Boolean,
        val roleSearchEngineHeld: Boolean
    ) {
        val isAnyActive: Boolean
            get() = selectedSearchEngineActive || globalSearchActivityActive || roleSearchEngineHeld
    }

    /**
     * Checks whether our AccessibilityService is already present in either full or short form.
     */
    fun isAccessibilityComponentPresent(
        enabledServices: String?,
        fullComponent: String = SERVICE_COMPONENT,
        shortComponent: String = SERVICE_COMPONENT_SHORT
    ): Boolean {
        if (enabledServices.isNullOrBlank()) return false
        return enabledServices.split(':')
            .map { it.trim() }
            .any { it == fullComponent || it == shortComponent }
    }

    /**
     * Returns an updated colon-separated accessibility services string with [fullComponent]
     * appended, or `null` if either the full or short component form is already present.
     */
    fun mergeAccessibilityService(
        enabledServices: String?,
        fullComponent: String = SERVICE_COMPONENT,
        shortComponent: String = SERVICE_COMPONENT_SHORT
    ): String? {
        if (isAccessibilityComponentPresent(enabledServices, fullComponent, shortComponent)) {
            return null
        }
        val entries = enabledServices.orEmpty()
            .split(':')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .toMutableSet()
        entries.add(fullComponent)
        return entries.joinToString(":")
    }

    /**
     * Applies or clears the dual Android 17 QPR2+ dock replacement settings:
     * - `selected_search_engine` (`com.pixel.classicsearch` or `null`)
     * - `search_global_search_activity` (`com.pixel.classicsearch/com.pixel.classicsearch.SearchTapActivity` or `null`)
     */
    fun applyDockReplacement(context: Context, enable: Boolean): Boolean {
        if (!ShizukuHelper.hasWriteSecureSettings(context)) {
            return false
        }
        return try {
            val cr = context.contentResolver
            val targetEngine = if (enable) CLASSIC_SEARCH_PACKAGE else null
            val targetGlobalActivity = if (enable) SEARCH_TAP_COMPONENT else null
            val wroteEngine = Settings.Secure.putString(cr, KEY_SELECTED_SEARCH_ENGINE, targetEngine)
            val wroteGlobal = Settings.Secure.putString(cr, KEY_GLOBAL_SEARCH_ACTIVITY, targetGlobalActivity)
            Log.i(
                TAG,
                "Applied dock replacement (enable=$enable): engine=$wroteEngine, global=$wroteGlobal"
            )
            wroteEngine && wroteGlobal
        } catch (e: Exception) {
            Log.e(TAG, "Failed to apply dock replacement (enable=$enable)", e)
            false
        }
    }

    fun getDockReplacementStatus(context: Context): DockReplacementStatus {
        val cr = context.contentResolver
        val engine = try {
            Settings.Secure.getString(cr, KEY_SELECTED_SEARCH_ENGINE)
        } catch (_: Exception) {
            null
        }
        val globalActivity = try {
            Settings.Secure.getString(cr, KEY_GLOBAL_SEARCH_ACTIVITY)
        } catch (_: Exception) {
            null
        }
        return DockReplacementStatus(
            selectedSearchEngineActive = engine == CLASSIC_SEARCH_PACKAGE,
            globalSearchActivityActive = globalActivity == SEARCH_TAP_COMPONENT,
            roleSearchEngineHeld = isDefaultSearchEngineRoleHeld(context)
        )
    }

    /**
     * Returns true if either `selected_search_engine` or `search_global_search_activity`
     * currently points to Classic Pixel Search.
     */
    fun isDockReplacementActiveInSettings(context: Context): Boolean {
        val status = getDockReplacementStatus(context)
        return status.selectedSearchEngineActive || status.globalSearchActivityActive
    }

    /**
     * Safely checks whether the app holds `RoleManager.ROLE_SEARCH_ENGINE`
     * (whitelisted for Choice Screen partners on Android 17 QPR2+).
     */
    fun isDefaultSearchEngineRoleHeld(context: Context): Boolean {
        return try {
            val roleManager = context.getSystemService(RoleManager::class.java)
            roleManager?.isRoleHeld(ROLE_SEARCH_ENGINE) == true
        } catch (_: Throwable) {
            false
        }
    }

    fun buildAdbEnableCommand(): String {
        return listOf(
            "adb shell pm grant $CLASSIC_SEARCH_PACKAGE android.permission.WRITE_SECURE_SETTINGS",
            "adb shell settings put secure $KEY_SELECTED_SEARCH_ENGINE $CLASSIC_SEARCH_PACKAGE",
            "adb shell settings put secure $KEY_GLOBAL_SEARCH_ACTIVITY $SEARCH_TAP_COMPONENT",
            "adb shell am force-stop $PIXEL_LAUNCHER_PACKAGE"
        ).joinToString(" && ")
    }

    fun buildAdbRestoreCommand(): String {
        return listOf(
            "adb shell settings delete secure $KEY_SELECTED_SEARCH_ENGINE",
            "adb shell settings delete secure $KEY_GLOBAL_SEARCH_ACTIVITY",
            "adb shell am force-stop $PIXEL_LAUNCHER_PACKAGE"
        ).joinToString(" && ")
    }

    fun ensureAccessibilityServiceEnabled(context: Context): Boolean {
        if (!WidgetPrefs.isReplaceDockEnabled(context)) return false
        if (!ShizukuHelper.hasWriteSecureSettings(context)) return false
        return try {
            val cr = context.contentResolver
            val enabledServices = Settings.Secure.getString(cr, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
            val merged = mergeAccessibilityService(enabledServices, SERVICE_COMPONENT, SERVICE_COMPONENT_SHORT)

            var changed = false
            if (merged != null) {
                Settings.Secure.putString(
                    cr,
                    Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
                    merged
                )
                changed = true
            }

            val a11yEnabled = Settings.Secure.getInt(cr, Settings.Secure.ACCESSIBILITY_ENABLED, 0)
            if (a11yEnabled != 1) {
                Settings.Secure.putInt(cr, Settings.Secure.ACCESSIBILITY_ENABLED, 1)
                changed = true
            }

            if (changed) {
                Log.i(TAG, "Auto-enabled LauncherStateService successfully")
            }
            true
        } catch (e: Exception) {
            Log.e(TAG, "Failed to auto-enable LauncherStateService", e)
            false
        }
    }
}
