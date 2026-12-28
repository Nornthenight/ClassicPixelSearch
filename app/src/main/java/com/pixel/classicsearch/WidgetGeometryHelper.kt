package com.pixel.classicsearch

import kotlin.math.roundToInt

/**
 * Optical geometry and alignment helper ensuring strict adherence to the 24dp visual standard
 * and adaptive dock height fitting across Pixel Launcher densities.
 */
object WidgetGeometryHelper {

    /**
     * Non-negotiable visual optical standard: all action buttons and the Google G logo
     * must project an optical bounding box of exactly 24dp.
     */
    const val TARGET_ICON_OPTICAL_SIZE_DP = 24f

    const val MIN_OUTER_HEIGHT_DP = 48
    const val COMPACT_DOCK_HEIGHT_DP = 56
    const val DEFAULT_OUTER_HEIGHT_DP = 62

    /**
     * Converts the 24dp optical target to pixel dimension based on device display metrics.
     */
    fun calculateTargetSizePx(density: Float): Int {
        return (TARGET_ICON_OPTICAL_SIZE_DP * density).roundToInt()
    }

    /**
     * Computes the uniform padding (in dp) required for a given container dimension
     * to constrain child icon content to exactly visualSizeDp.
     */
    fun calculatePaddingDp(containerSizeDp: Float, visualSizeDp: Float = TARGET_ICON_OPTICAL_SIZE_DP): Float {
        return ((containerSizeDp - visualSizeDp) / 2f).coerceAtLeast(0f)
    }

    /**
     * Adapts the widget outer pill height to the container height reported by the launcher
     * (`OPTION_APPWIDGET_MIN_HEIGHT` and/or `OPTION_APPWIDGET_SIZES`) within `48..62dp` so it
     * never clips inside Pixel Launcher's 52–56dp dock while keeping 62dp when space allows.
     */
    fun resolveOuterHeightDp(minHeightDp: Int, sizeHeightsDp: List<Float> = emptyList()): Int {
        val minFromSizes = sizeHeightsDp.filter { it > 0f }.minOrNull()?.roundToInt()
        val effectiveHeight = when {
            minFromSizes != null && minHeightDp > 0 -> minOf(minFromSizes, minHeightDp)
            minFromSizes != null -> minFromSizes
            minHeightDp > 0 -> minHeightDp
            else -> return COMPACT_DOCK_HEIGHT_DP
        }
        return effectiveHeight.coerceIn(MIN_OUTER_HEIGHT_DP, DEFAULT_OUTER_HEIGHT_DP)
    }
}
