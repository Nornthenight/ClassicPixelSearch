package com.pixel.classicsearch

import android.app.Activity
import android.app.SearchManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.MediaStore
import android.speech.RecognizerIntent

class SearchTapActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        suppressOpenTransition()
        handleIntent(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        triggerHapticFeedback()

        val target = intent?.getStringExtra(EXTRA_TAP_TARGET)
        when (target) {
            TARGET_LOGO -> launchGoogleMain()
            TARGET_SEARCH -> launchGoogleSearch(intent)
            TARGET_MIC -> dispatchAction(WidgetPrefs.getMicAction(this), WidgetPrefs.ACTION_VOICE_SEARCH)
            TARGET_MIDDLE -> dispatchAction(WidgetPrefs.getMiddleAction(this), WidgetPrefs.ACTION_GEMINI)
            TARGET_AI -> dispatchAction(WidgetPrefs.getAiAction(this), WidgetPrefs.ACTION_AI_MODE)
            else -> {
                // Stock search dock entry point from Pixel Launcher (selected_search_engine / search_global_search_activity)
                launchGoogleSearch(intent)
            }
        }

        finish()
        suppressCloseTransition()
    }

    private fun triggerHapticFeedback() {
        if (!WidgetPrefs.isHapticEnabled(this)) return

        val style = WidgetPrefs.getHapticStyle(this)
        try {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vibratorManager = getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                vibratorManager?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }

            if (vibrator?.hasVibrator() != true) return

            val effectId = if (style == WidgetPrefs.HAPTIC_CONTEXT_CLICK) {
                VibrationEffect.EFFECT_CLICK
            } else {
                VibrationEffect.EFFECT_TICK
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val effect = VibrationEffect.createPredefined(effectId)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    val attrs = VibrationAttributes.Builder()
                        .setUsage(VibrationAttributes.USAGE_TOUCH)
                        .build()
                    vibrator.vibrate(effect, attrs)
                } else {
                    vibrator.vibrate(effect)
                }
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(18L)
            }
        } catch (_: Exception) {}
    }

    private fun launchGoogleMain() {
        val primary = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
            component = ComponentName(
                GOOGLE_PACKAGE,
                "com.google.android.googlequicksearchbox.SearchActivity"
            )
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        val launchIntent = packageManager.getLaunchIntentForPackage(GOOGLE_PACKAGE)?.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        tryStartCandidates(primary, launchIntent, createSafeWebSearchIntent())
    }

    private fun launchGoogleSearch(intent: Intent?) {
        val query = intent?.getStringExtra(SearchManager.QUERY)
            ?: intent?.getStringExtra("query")
            ?: intent?.getStringExtra("q")
            ?: intent?.getStringExtra("search_query")
            ?: intent?.getStringExtra(Intent.EXTRA_TEXT)
            ?: intent?.data?.getQueryParameter("q")
            ?: intent?.data?.getQueryParameter("query")
            ?: intent?.data?.getQueryParameter(SearchManager.QUERY)

        val trimmedQuery = query?.trim()

        if (!trimmedQuery.isNullOrBlank()) {
            val googleWebSearch = Intent(Intent.ACTION_WEB_SEARCH).apply {
                setPackage(GOOGLE_PACKAGE)
                putExtra(SearchManager.QUERY, trimmedQuery)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            }
            tryStartCandidates(googleWebSearch, createSafeWebSearchIntent(trimmedQuery))
            return
        }

        val primary = Intent("com.google.android.googlequicksearchbox.GOOGLE_SEARCH").apply {
            component = ComponentName(
                GOOGLE_PACKAGE,
                "com.google.android.googlequicksearchbox.ImplicitGoogleSearchEntrypointInternal"
            )
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        val googlePkgSearch = Intent("com.google.android.googlequicksearchbox.GOOGLE_SEARCH").apply {
            setPackage(GOOGLE_PACKAGE)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        tryStartCandidates(primary, googlePkgSearch, createSafeWebSearchIntent())
    }

    private fun dispatchAction(action: String, defaultAction: String) {
        val resolvedAction = if (action == WidgetPrefs.ACTION_DEFAULT) defaultAction else action

        when {
            resolvedAction == WidgetPrefs.ACTION_VOICE_SEARCH -> {
                val primary = Intent("com.google.android.googlequicksearchbox.action.CLASSIC_GSA_VOICE_SEARCH").apply {
                    addCategory("com.google.android.googlequicksearchbox.category.SEARCH_WIDGET")
                    component = ComponentName(
                        GOOGLE_PACKAGE,
                        "com.google.android.googlequicksearchbox.ImplicitGsaVoiceSearchEntrypointInternal"
                    )
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                }
                val googleVoice = Intent(RecognizerIntent.ACTION_WEB_SEARCH).apply {
                    setPackage(GOOGLE_PACKAGE)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                }
                val fallback = Intent(RecognizerIntent.ACTION_WEB_SEARCH).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                }
                tryStartCandidates(primary, googleVoice, fallback)
            }
            resolvedAction == WidgetPrefs.ACTION_GEMINI -> {
                val primary = Intent(Intent.ACTION_MAIN).apply {
                    addCategory(Intent.CATEGORY_LAUNCHER)
                    component = ComponentName(
                        GEMINI_PACKAGE,
                        "com.google.android.apps.bard.shellapp.BardEntryPointActivity"
                    )
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                }
                val launchIntent = packageManager.getLaunchIntentForPackage(GEMINI_PACKAGE)?.apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                }
                val webFallback = Intent(Intent.ACTION_VIEW, Uri.parse("https://gemini.google.com")).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                tryStartCandidates(primary, launchIntent, webFallback)
            }
            resolvedAction == WidgetPrefs.ACTION_GOOGLE_LENS -> {
                val lensUriIntent = Intent(Intent.ACTION_VIEW, Uri.parse("google://lens")).apply {
                    setPackage(LENS_PACKAGE)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                val lensLaunchIntent = packageManager.getLaunchIntentForPackage(LENS_PACKAGE)?.apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                val fallbackWeb = Intent(Intent.ACTION_VIEW, Uri.parse("https://lens.google.com")).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                tryStartCandidates(lensUriIntent, lensLaunchIntent, fallbackWeb)
            }
            resolvedAction == WidgetPrefs.ACTION_AI_MODE -> {
                val primary = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/gasearch?udm=50")).apply {
                    component = ComponentName(
                        GOOGLE_PACKAGE,
                        "com.google.android.apps.search.googleapp.search.deeplinks.SearchDeepLink"
                    )
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                }
                val fallback = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?udm=50")).apply {
                    addCategory(Intent.CATEGORY_BROWSABLE)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                tryStartCandidates(primary, fallback)
            }
            resolvedAction == WidgetPrefs.ACTION_CHATGPT -> {
                val appIntent = packageManager.getLaunchIntentForPackage(CHATGPT_PACKAGE)?.apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                val fallbackWeb = Intent(Intent.ACTION_VIEW, Uri.parse("https://chatgpt.com")).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                tryStartCandidates(appIntent, fallbackWeb)
            }
            resolvedAction == WidgetPrefs.ACTION_PERPLEXITY -> {
                val appIntent = packageManager.getLaunchIntentForPackage(PERPLEXITY_PACKAGE)?.apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                val fallbackWeb = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.perplexity.ai")).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                tryStartCandidates(appIntent, fallbackWeb)
            }
            resolvedAction == WidgetPrefs.ACTION_QR_SCANNER -> {
                val gmsProxy = Intent().apply {
                    component = ComponentName(
                        "com.google.android.gms",
                        "com.google.android.gms.mlkit.barcode.ui.PlatformBarcodeScanningActivityProxy"
                    )
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                val zxing = Intent("com.google.zxing.client.android.SCAN").apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                val lensApp = packageManager.getLaunchIntentForPackage(LENS_PACKAGE)?.apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                val cameraIntent = Intent(MediaStore.ACTION_IMAGE_CAPTURE).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                tryStartCandidates(gmsProxy, zxing, lensApp, cameraIntent)
            }
            resolvedAction == WidgetPrefs.ACTION_BROWSER_BRAVE -> {
                val appIntent = packageManager.getLaunchIntentForPackage(BRAVE_PACKAGE)?.apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                val fallback = Intent(Intent.ACTION_VIEW, Uri.parse("https://search.brave.com")).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                tryStartCandidates(appIntent, fallback)
            }
            resolvedAction == WidgetPrefs.ACTION_BROWSER_FIREFOX -> {
                val appIntent = packageManager.getLaunchIntentForPackage(FIREFOX_PACKAGE)?.apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                val fallback = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com")).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                tryStartCandidates(appIntent, fallback)
            }
            resolvedAction == WidgetPrefs.ACTION_BROWSER_CROMITE -> {
                val appIntent = packageManager.getLaunchIntentForPackage(CROMITE_PACKAGE)?.apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                val fallback = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com")).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                tryStartCandidates(appIntent, fallback)
            }
            resolvedAction.startsWith(WidgetPrefs.PREFIX_APP) -> {
                val pkg = resolvedAction.removePrefix(WidgetPrefs.PREFIX_APP)
                val launchIntent = packageManager.getLaunchIntentForPackage(pkg)?.apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                if (launchIntent != null) {
                    tryStartCandidates(launchIntent)
                } else {
                    launchGoogleSearch(null)
                }
            }
            else -> launchGoogleSearch(null)
        }
    }

    /**
     * Resolves an `ACTION_WEB_SEARCH` intent strictly excluding our own package to prevent
     * self-recursion, falling back to an `ACTION_VIEW` HTTPS Google Search URL if no external
     * handler exists.
     */
    private fun createSafeWebSearchIntent(query: String? = null): Intent {
        val baseSearch = Intent(Intent.ACTION_WEB_SEARCH).apply {
            if (!query.isNullOrBlank()) {
                putExtra(SearchManager.QUERY, query)
            }
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        val externalHandler = try {
            packageManager.queryIntentActivities(baseSearch, 0).firstOrNull { info ->
                val ai = info.activityInfo
                ai != null && ai.exported && ai.packageName != packageName
            }
        } catch (_: Exception) {
            null
        }
        if (externalHandler != null) {
            return Intent(baseSearch).apply {
                component = ComponentName(
                    externalHandler.activityInfo.packageName,
                    externalHandler.activityInfo.name
                )
            }
        }
        val url = if (!query.isNullOrBlank()) {
            Uri.parse("https://www.google.com/search").buildUpon()
                .appendQueryParameter("q", query)
                .build()
        } else {
            Uri.parse("https://www.google.com/search")
        }
        return Intent(Intent.ACTION_VIEW, url).apply {
            addCategory(Intent.CATEGORY_BROWSABLE)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    /**
     * Tries each candidate intent in order, verifying the resolved component is exported and not
     * inside our own package, and catching launch exceptions (e.g. `SecurityException`) so
     * subsequent fallbacks run instead of jumping straight to web search.
     */
    private fun tryStartCandidates(vararg candidates: Intent?) {
        for (candidate in candidates) {
            if (candidate == null) continue
            val resolveInfo = try {
                packageManager.resolveActivity(candidate, 0)
            } catch (_: Exception) {
                null
            } ?: continue
            val ai = resolveInfo.activityInfo ?: continue
            if (!ai.exported || ai.packageName == packageName) continue
            try {
                startActivity(candidate)
                return
            } catch (_: Exception) {
                // Continue to next candidate
            }
        }
        try {
            val fallback = createSafeWebSearchIntent()
            val resolveInfo = packageManager.resolveActivity(fallback, 0)
            val ai = resolveInfo?.activityInfo
            if (ai != null && ai.exported && ai.packageName != packageName) {
                startActivity(fallback)
            }
        } catch (_: Exception) {}
    }

    private fun suppressOpenTransition() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            overrideActivityTransition(OVERRIDE_TRANSITION_OPEN, 0, 0)
        } else {
            @Suppress("DEPRECATION")
            overridePendingTransition(0, 0)
        }
    }

    private fun suppressCloseTransition() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            overrideActivityTransition(OVERRIDE_TRANSITION_CLOSE, 0, 0)
        } else {
            @Suppress("DEPRECATION")
            overridePendingTransition(0, 0)
        }
    }

    companion object {
        const val EXTRA_TAP_TARGET = "extra_tap_target"
        const val TARGET_LOGO = "logo"
        const val TARGET_SEARCH = "search"
        const val TARGET_MIC = "mic"
        const val TARGET_MIDDLE = "middle"
        const val TARGET_AI = "ai"

        const val REQUEST_CODE_LOGO = 200
        const val REQUEST_CODE_SEARCH = 201
        const val REQUEST_CODE_MIC = 202
        const val REQUEST_CODE_MIDDLE = 203
        const val REQUEST_CODE_AI = 204

        private const val GOOGLE_PACKAGE = "com.google.android.googlequicksearchbox"
        private const val GEMINI_PACKAGE = "com.google.android.apps.bard"
        private const val LENS_PACKAGE = "com.google.ar.lens"
        private const val CHATGPT_PACKAGE = "com.openai.chatgpt"
        private const val PERPLEXITY_PACKAGE = "ai.perplexity.app.android"
        private const val BRAVE_PACKAGE = "com.brave.browser"
        private const val FIREFOX_PACKAGE = "org.mozilla.firefox"
        private const val CROMITE_PACKAGE = "org.cromite.cromite"
    }
}
