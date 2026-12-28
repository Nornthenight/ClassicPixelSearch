package com.pixel.classicsearch

/**
 * Policy governing the dual dock replacement settings in Pixel Launcher:
 * - `selected_search_engine` (legacy / pre-QPR2)
 * - `search_global_search_activity` (Android 17 QPR2+ / Android 18 fallback when ROLE_SEARCH_ENGINE is unavailable)
 *
 * Strictly and monotonically enforces Classic Pixel Search targets when dock replacement is enabled.
 * Never toggles to Google Search, guaranteeing zero dock flicker under any swipe velocity,
 * quick tap, or rapid drawer opening/closing.
 */
object LauncherEnginePolicy {

    data class DockSyncPlan(
        val targetEngine: String?,
        val targetGlobalSearchActivity: String?,
        val updateEngine: Boolean,
        val updateGlobalSearchActivity: Boolean
    ) {
        val needsAnyUpdate: Boolean
            get() = updateEngine || updateGlobalSearchActivity
    }

    fun resolveTargetEngine(isDockReplacementEnabled: Boolean): String? {
        return if (isDockReplacementEnabled) ServiceHelper.CLASSIC_SEARCH_PACKAGE else null
    }

    fun resolveTargetGlobalSearchActivity(isDockReplacementEnabled: Boolean): String? {
        return if (isDockReplacementEnabled) ServiceHelper.SEARCH_TAP_COMPONENT else null
    }

    fun shouldUpdateEngine(currentEngineInSettings: String?, targetEngine: String?): Boolean {
        if (targetEngine == null) return false
        return currentEngineInSettings != targetEngine
    }

    fun shouldUpdateGlobalSearchActivity(
        currentGlobalSearchInSettings: String?,
        targetGlobalSearchActivity: String?
    ): Boolean {
        if (targetGlobalSearchActivity == null) return false
        return currentGlobalSearchInSettings != targetGlobalSearchActivity
    }

    fun computeSyncPlan(
        isDockReplacementEnabled: Boolean,
        currentEngineInSettings: String?,
        currentGlobalSearchInSettings: String?
    ): DockSyncPlan {
        val targetEngine = resolveTargetEngine(isDockReplacementEnabled)
        val targetGlobal = resolveTargetGlobalSearchActivity(isDockReplacementEnabled)
        return DockSyncPlan(
            targetEngine = targetEngine,
            targetGlobalSearchActivity = targetGlobal,
            updateEngine = shouldUpdateEngine(currentEngineInSettings, targetEngine),
            updateGlobalSearchActivity = shouldUpdateGlobalSearchActivity(
                currentGlobalSearchInSettings,
                targetGlobal
            )
        )
    }

    fun isDockActiveInSettings(
        currentEngineInSettings: String?,
        currentGlobalSearchInSettings: String?
    ): Boolean {
        return currentEngineInSettings == ServiceHelper.CLASSIC_SEARCH_PACKAGE ||
            currentGlobalSearchInSettings == ServiceHelper.SEARCH_TAP_COMPONENT
    }
}
