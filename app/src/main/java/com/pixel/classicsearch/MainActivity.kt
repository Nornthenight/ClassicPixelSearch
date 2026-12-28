package com.pixel.classicsearch

import android.app.Activity
import android.app.role.RoleManager
import android.appwidget.AppWidgetManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.HapticFeedbackConstants
import android.view.View
import android.widget.ImageView
import android.widget.RadioGroup
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.google.android.material.button.MaterialButton
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.materialswitch.MaterialSwitch
import com.google.android.material.slider.Slider
import rikka.shizuku.Shizuku
import java.util.concurrent.Executors
import java.util.concurrent.RejectedExecutionException
import kotlin.math.roundToInt

class MainActivity : AppCompatActivity() {

    private var appWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID
    private var hasAutoRequestedShizuku = false
    private var isBindingUi = false
    @Volatile private var isGrantingViaShizuku = false
    @Volatile private var isApplyingDockSettings = false
    private val ioExecutor = Executors.newSingleThreadExecutor()

    private lateinit var txtDefaultSearchStatus: TextView
    private lateinit var btnDefaultSearchEngine: MaterialButton
    private lateinit var txtShizukuStatus: TextView
    private lateinit var txtWriteSecureStatus: TextView
    private lateinit var txtA11yStatus: TextView
    private lateinit var btnRequestShizuku: MaterialButton
    private lateinit var btnCopyAdb: MaterialButton
    private lateinit var btnCopyAdbRestore: MaterialButton
    private lateinit var txtDockStatus: TextView
    private lateinit var switchReplaceDock: MaterialSwitch

    private val roleRequestLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        updateStatusUi()
    }

    private val shizukuPermissionListener = Shizuku.OnRequestPermissionResultListener { requestCode, grantResult ->
        if (requestCode == ShizukuHelper.SHIZUKU_REQUEST_CODE) {
            if (grantResult == PackageManager.PERMISSION_GRANTED) {
                Toast.makeText(this, R.string.toast_shizuku_granted, Toast.LENGTH_SHORT).show()
                grantAndEnableAsync(showSuccessToast = true)
            } else {
                Toast.makeText(this, R.string.toast_shizuku_denied, Toast.LENGTH_SHORT).show()
                updateStatusUi()
            }
        }
    }

    private val shizukuBinderReceivedListener = Shizuku.OnBinderReceivedListener {
        runOnUiThread {
            if (!isFinishing && !isDestroyed) {
                updateStatusUi()
            }
        }
    }

    private val shizukuBinderDeadListener = Shizuku.OnBinderDeadListener {
        runOnUiThread {
            if (!isFinishing && !isDestroyed) {
                updateStatusUi()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_main)

        applyWindowInsets()

        appWidgetId = intent?.extras?.getInt(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID

        txtDefaultSearchStatus = findViewById(R.id.txt_default_search_status)
        btnDefaultSearchEngine = findViewById(R.id.btn_default_search_engine)
        txtShizukuStatus = findViewById(R.id.txt_shizuku_status)
        txtWriteSecureStatus = findViewById(R.id.txt_write_secure_status)
        txtA11yStatus = findViewById(R.id.txt_a11y_status)
        btnRequestShizuku = findViewById(R.id.btn_request_shizuku)
        btnCopyAdb = findViewById(R.id.btn_copy_adb)
        btnCopyAdbRestore = findViewById(R.id.btn_copy_adb_restore)
        switchReplaceDock = findViewById(R.id.switch_replace_dock)
        txtDockStatus = findViewById(R.id.txt_dock_status)

        val rowA11yStatus = findViewById<View>(R.id.row_a11y_status)
        val rgFrameStyle = findViewById<RadioGroup>(R.id.rg_frame_style)
        val rgIconStyle = findViewById<RadioGroup>(R.id.rg_icon_style)
        val sliderOpacity = findViewById<Slider>(R.id.slider_opacity)
        val txtOpacityValue = findViewById<TextView>(R.id.txt_opacity_value)
        val sliderOuterAlpha = findViewById<Slider>(R.id.slider_outer_alpha)
        val txtOuterAlphaValue = findViewById<TextView>(R.id.txt_outer_alpha_value)
        val sliderRingGap = findViewById<Slider>(R.id.slider_ring_gap)
        val txtRingGapValue = findViewById<TextView>(R.id.txt_ring_gap_value)
        val sliderCornerRadius = findViewById<Slider>(R.id.slider_corner_radius)
        val txtCornerRadiusValue = findViewById<TextView>(R.id.txt_corner_radius_value)
        val switchHaptic = findViewById<MaterialSwitch>(R.id.switch_haptic)
        val rgHapticStyle = findViewById<RadioGroup>(R.id.rg_haptic_style)
        val rowMicAction = findViewById<View>(R.id.row_mic_action)
        val txtMicActionDesc = findViewById<TextView>(R.id.txt_mic_action_desc)
        val rowMiddleAction = findViewById<View>(R.id.row_middle_action)
        val txtMiddleActionDesc = findViewById<TextView>(R.id.txt_middle_action_desc)
        val rowAiAction = findViewById<View>(R.id.row_ai_action)
        val txtAiActionDesc = findViewById<TextView>(R.id.txt_ai_action_desc)
        val btnPinWidget = findViewById<MaterialButton>(R.id.btn_pin_widget)
        val btnSave = findViewById<MaterialButton>(R.id.btn_save_config)

        // Live preview views
        val bgOuterLayer = findViewById<View>(R.id.bg_outer_layer)
        val bgInnerPillLayer = findViewById<View>(R.id.bg_inner_pill_layer)
        val bgAiCircleLayer = findViewById<ImageView>(R.id.bg_ai_circle_layer)
        val previewOuter = findViewById<View>(R.id.search_outer_container)
        val previewPillContainer = findViewById<View>(R.id.search_pill_container)
        val previewTouchArea = findViewById<View>(R.id.search_touch_area)
        val previewRingSpacer = findViewById<View>(R.id.ring_gap_spacer)
        val previewAiWrapper = findViewById<View>(R.id.ai_button_wrapper)
        val previewLogo = findViewById<ImageView>(R.id.img_google_logo)
        val previewMic = findViewById<ImageView>(R.id.btn_voice_search)
        val previewGemini = findViewById<ImageView>(R.id.btn_lens_search)
        val previewAi = findViewById<ImageView>(R.id.btn_ai_mode)

        var selectedMicAction = WidgetPrefs.getMicAction(this)
        var selectedMiddleAction = WidgetPrefs.getMiddleAction(this)
        var selectedAiAction = WidgetPrefs.getAiAction(this)

        // Register Shizuku listeners
        try {
            Shizuku.addRequestPermissionResultListener(shizukuPermissionListener)
            Shizuku.addBinderReceivedListenerSticky(shizukuBinderReceivedListener)
            Shizuku.addBinderDeadListener(shizukuBinderDeadListener)
        } catch (_: Throwable) {
            // Shizuku provider not yet initialized
        }

        btnDefaultSearchEngine.setOnClickListener {
            requestDefaultSearchEngine()
        }

        btnRequestShizuku.setOnClickListener {
            handleShizukuAction()
        }

        btnCopyAdb.setOnClickListener {
            copyCommandToClipboard(
                ServiceHelper.buildAdbEnableCommand(),
                R.string.toast_adb_copied
            )
        }

        btnCopyAdbRestore.setOnClickListener {
            copyCommandToClipboard(
                ServiceHelper.buildAdbRestoreCommand(),
                R.string.toast_adb_restore_copied
            )
        }

        rowA11yStatus.setOnClickListener {
            try {
                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            } catch (_: Exception) {
                // Settings activity unavailable on this device
            }
        }

        // Load saved preferences without firing change listeners
        isBindingUi = true
        when (WidgetPrefs.getSurfaceStyle(this)) {
            WidgetPrefs.SURFACE_DEEP_RING -> rgFrameStyle.check(R.id.rb_frame_deep)
            WidgetPrefs.SURFACE_PASTEL -> rgFrameStyle.check(R.id.rb_frame_pastel)
            WidgetPrefs.SURFACE_RICH_ACCENT -> rgFrameStyle.check(R.id.rb_frame_rich)
            WidgetPrefs.SURFACE_AMOLED -> rgFrameStyle.check(R.id.rb_frame_amoled)
        }

        when (WidgetPrefs.getIconStyle(this)) {
            WidgetPrefs.ICON_ADAPTIVE_EMERALD -> rgIconStyle.check(R.id.rb_icon_ref)
            WidgetPrefs.ICON_DYNAMIC_MONET -> rgIconStyle.check(R.id.rb_icon_mono)
            WidgetPrefs.ICON_CLASSIC_COLOR -> rgIconStyle.check(R.id.rb_icon_color)
        }

        val initialOpacity = WidgetPrefs.getOpacityPercent(this).coerceIn(30, 100)
        sliderOpacity.value = initialOpacity.toFloat()
        txtOpacityValue.text = getString(R.string.format_percent, initialOpacity)

        val initialOuterAlpha = WidgetPrefs.getOuterAlphaPercent(this).coerceIn(0, 100)
        sliderOuterAlpha.value = initialOuterAlpha.toFloat()
        txtOuterAlphaValue.text = getString(R.string.format_percent, initialOuterAlpha)

        val initialRingGap = WidgetPrefs.getRingGapDp(this).coerceIn(2, 12)
        sliderRingGap.value = initialRingGap.toFloat()
        txtRingGapValue.text = getString(R.string.format_dp, initialRingGap)

        val initialCornerRadius = WidgetPrefs.getCornerRadiusDp(this)
            .coerceIn(WidgetPrefs.MIN_CORNER_RADIUS_DP, WidgetPrefs.MAX_CORNER_RADIUS_DP)
        sliderCornerRadius.value = initialCornerRadius.toFloat()
        txtCornerRadiusValue.text = getString(R.string.format_dp, initialCornerRadius)

        switchHaptic.isChecked = WidgetPrefs.isHapticEnabled(this)
        when (WidgetPrefs.getHapticStyle(this)) {
            WidgetPrefs.HAPTIC_CONTEXT_CLICK -> rgHapticStyle.check(R.id.rb_haptic_click)
            else -> rgHapticStyle.check(R.id.rb_haptic_tick)
        }

        switchReplaceDock.isChecked = WidgetPrefs.isReplaceDockEnabled(this)
        isBindingUi = false

        fun getSelectedSurfaceStyle(): Int = when (rgFrameStyle.checkedRadioButtonId) {
            R.id.rb_frame_pastel -> WidgetPrefs.SURFACE_PASTEL
            R.id.rb_frame_rich -> WidgetPrefs.SURFACE_RICH_ACCENT
            R.id.rb_frame_amoled -> WidgetPrefs.SURFACE_AMOLED
            else -> WidgetPrefs.SURFACE_DEEP_RING
        }

        fun getSelectedIconStyle(): Int = when (rgIconStyle.checkedRadioButtonId) {
            R.id.rb_icon_mono -> WidgetPrefs.ICON_DYNAMIC_MONET
            R.id.rb_icon_color -> WidgetPrefs.ICON_CLASSIC_COLOR
            else -> WidgetPrefs.ICON_ADAPTIVE_EMERALD
        }

        fun getSelectedHapticStyle(): Int = when (rgHapticStyle.checkedRadioButtonId) {
            R.id.rb_haptic_click -> WidgetPrefs.HAPTIC_CONTEXT_CLICK
            else -> WidgetPrefs.HAPTIC_CLOCK_TICK
        }

        fun performPreviewHaptic(view: View) {
            if (!switchHaptic.isChecked) return
            val constant = if (getSelectedHapticStyle() == WidgetPrefs.HAPTIC_CONTEXT_CLICK) {
                HapticFeedbackConstants.CONTEXT_CLICK
            } else {
                HapticFeedbackConstants.CLOCK_TICK
            }
            view.performHapticFeedback(constant, HapticFeedbackConstants.FLAG_IGNORE_VIEW_SETTING)
        }

        fun refreshActionLabels() {
            txtMicActionDesc.text = formatActionLabel(selectedMicAction)
            txtMiddleActionDesc.text = formatActionLabel(selectedMiddleAction)
            txtAiActionDesc.text = formatActionLabel(selectedAiAction)
        }

        fun refreshStylePreview() {
            val density = resources.displayMetrics.density
            val surfaceStyle = getSelectedSurfaceStyle()
            val gapDp = sliderRingGap.value.roundToInt()
            val gapPx = (gapDp * density).roundToInt()
            val radiusDp = sliderCornerRadius.value.roundToInt()
            val outerRadiusPx = radiusDp * density
            val innerHeightDp = (WidgetGeometryHelper.DEFAULT_OUTER_HEIGHT_DP - 2 * gapDp).coerceAtLeast(24)
            val innerHeightPx = (innerHeightDp * density).roundToInt()
            val innerRadiusPx = (radiusDp - gapDp).coerceIn(4, innerHeightDp / 2) * density

            bgOuterLayer.background = WidgetDrawableRenderer.createOuterDrawable(this, outerRadiusPx, surfaceStyle)
            bgInnerPillLayer.background = WidgetDrawableRenderer.createInnerDrawable(this, innerRadiusPx, surfaceStyle)
            bgAiCircleLayer.setImageDrawable(
                WidgetDrawableRenderer.createInnerDrawable(this, innerRadiusPx, surfaceStyle)
            )

            previewOuter.setPadding(gapPx, gapPx, gapPx, gapPx)
            previewRingSpacer.layoutParams = previewRingSpacer.layoutParams.apply { width = gapPx }
            previewAiWrapper.layoutParams = previewAiWrapper.layoutParams.apply { width = innerHeightPx }

            val iconStyle = getSelectedIconStyle()
            val logoRes = when (iconStyle) {
                WidgetPrefs.ICON_ADAPTIVE_EMERALD -> R.drawable.ic_google_logo_ref
                WidgetPrefs.ICON_DYNAMIC_MONET -> R.drawable.ic_google_logo_mono
                WidgetPrefs.ICON_CLASSIC_COLOR -> R.drawable.ic_google_logo_color
                else -> R.drawable.ic_google_logo_ref
            }
            previewLogo.setImageResource(logoRes)

            val micIcon = WidgetDrawableRenderer.resolveActionIcon(
                this, selectedMicAction, iconStyle, WidgetPrefs.ACTION_VOICE_SEARCH
            )
            WidgetDrawableRenderer.applyActionIconToView(previewMic, micIcon)

            val middleIcon = WidgetDrawableRenderer.resolveActionIcon(
                this, selectedMiddleAction, iconStyle, WidgetPrefs.ACTION_GEMINI
            )
            WidgetDrawableRenderer.applyActionIconToView(previewGemini, middleIcon)

            val aiIcon = WidgetDrawableRenderer.resolveActionIcon(
                this, selectedAiAction, iconStyle, WidgetPrefs.ACTION_AI_MODE
            )
            WidgetDrawableRenderer.applyActionIconToView(previewAi, aiIcon)
        }

        fun refreshOpacityPreview(
            opacity: Int = sliderOpacity.value.roundToInt(),
            outerAlpha: Int = sliderOuterAlpha.value.roundToInt()
        ) {
            txtOpacityValue.text = getString(R.string.format_percent, opacity)
            txtOuterAlphaValue.text = getString(R.string.format_percent, outerAlpha)
            val mainAlpha = opacity / 100f
            previewOuter.alpha = mainAlpha
            bgOuterLayer.alpha = mainAlpha * (outerAlpha / 100f)
        }

        fun autoSaveAndRefreshWidget() {
            WidgetPrefs.saveAll(
                context = this,
                surfaceStyle = getSelectedSurfaceStyle(),
                iconStyle = getSelectedIconStyle(),
                opacityPercent = sliderOpacity.value.roundToInt(),
                outerAlphaPercent = sliderOuterAlpha.value.roundToInt(),
                ringGapDp = sliderRingGap.value.roundToInt(),
                cornerRadiusDp = sliderCornerRadius.value.roundToInt(),
                hapticEnabled = switchHaptic.isChecked,
                hapticStyle = getSelectedHapticStyle(),
                micAction = selectedMicAction,
                middleAction = selectedMiddleAction,
                aiAction = selectedAiAction,
                replaceDockEnabled = switchReplaceDock.isChecked
            )
            ClassicSearchWidgetProvider.updateAllWidgets(this)
        }

        refreshActionLabels()
        refreshStylePreview()
        refreshOpacityPreview(initialOpacity, initialOuterAlpha)

        switchHaptic.setOnCheckedChangeListener { v, _ ->
            if (isBindingUi) return@setOnCheckedChangeListener
            performPreviewHaptic(v)
            autoSaveAndRefreshWidget()
        }
        switchReplaceDock.setOnCheckedChangeListener { v, isChecked ->
            if (isBindingUi) return@setOnCheckedChangeListener
            performPreviewHaptic(v)
            autoSaveAndRefreshWidget()
            if (ShizukuHelper.hasWriteSecureSettings(applicationContext)) {
                applyDockSettingsAsync(enable = isChecked, showToast = true)
            } else {
                updateStatusUi()
            }
        }
        rgFrameStyle.setOnCheckedChangeListener { v, _ ->
            if (isBindingUi) return@setOnCheckedChangeListener
            performPreviewHaptic(v)
            refreshStylePreview()
            autoSaveAndRefreshWidget()
        }
        rgIconStyle.setOnCheckedChangeListener { v, _ ->
            if (isBindingUi) return@setOnCheckedChangeListener
            performPreviewHaptic(v)
            refreshStylePreview()
            autoSaveAndRefreshWidget()
        }
        rgHapticStyle.setOnCheckedChangeListener { v, _ ->
            if (isBindingUi) return@setOnCheckedChangeListener
            performPreviewHaptic(v)
            autoSaveAndRefreshWidget()
        }

        val saveOnReleaseListener = object : Slider.OnSliderTouchListener {
            override fun onStartTrackingTouch(slider: Slider) {}
            override fun onStopTrackingTouch(slider: Slider) {
                autoSaveAndRefreshWidget()
            }
        }

        sliderOpacity.addOnChangeListener { _, value, fromUser ->
            if (!fromUser && isBindingUi) return@addOnChangeListener
            refreshOpacityPreview(value.roundToInt(), sliderOuterAlpha.value.roundToInt())
        }
        sliderOpacity.addOnSliderTouchListener(saveOnReleaseListener)

        sliderOuterAlpha.addOnChangeListener { _, value, fromUser ->
            if (!fromUser && isBindingUi) return@addOnChangeListener
            refreshOpacityPreview(sliderOpacity.value.roundToInt(), value.roundToInt())
        }
        sliderOuterAlpha.addOnSliderTouchListener(saveOnReleaseListener)

        sliderRingGap.addOnChangeListener { _, value, fromUser ->
            if (!fromUser && isBindingUi) return@addOnChangeListener
            txtRingGapValue.text = getString(R.string.format_dp, value.roundToInt())
            refreshStylePreview()
        }
        sliderRingGap.addOnSliderTouchListener(saveOnReleaseListener)

        sliderCornerRadius.addOnChangeListener { _, value, fromUser ->
            if (!fromUser && isBindingUi) return@addOnChangeListener
            txtCornerRadiusValue.text = getString(R.string.format_dp, value.roundToInt())
            refreshStylePreview()
        }
        sliderCornerRadius.addOnSliderTouchListener(saveOnReleaseListener)

        rowMicAction.setOnClickListener { v ->
            performPreviewHaptic(v)
            showActionPickerDialog(selectedMicAction) { chosen ->
                selectedMicAction = chosen
                refreshActionLabels()
                refreshStylePreview()
                autoSaveAndRefreshWidget()
            }
        }
        rowMiddleAction.setOnClickListener { v ->
            performPreviewHaptic(v)
            showActionPickerDialog(selectedMiddleAction) { chosen ->
                selectedMiddleAction = chosen
                refreshActionLabels()
                refreshStylePreview()
                autoSaveAndRefreshWidget()
            }
        }
        rowAiAction.setOnClickListener { v ->
            performPreviewHaptic(v)
            showActionPickerDialog(selectedAiAction) { chosen ->
                selectedAiAction = chosen
                refreshActionLabels()
                refreshStylePreview()
                autoSaveAndRefreshWidget()
            }
        }

        // Tactile feedback on live preview taps
        previewLogo.setOnClickListener { v -> performPreviewHaptic(v) }
        previewPillContainer.setOnClickListener { v -> performPreviewHaptic(v) }
        previewTouchArea.setOnClickListener { v -> performPreviewHaptic(v) }
        previewMic.setOnClickListener { v -> performPreviewHaptic(v) }
        previewGemini.setOnClickListener { v -> performPreviewHaptic(v) }
        previewAi.setOnClickListener { v -> performPreviewHaptic(v) }

        btnPinWidget.setOnClickListener {
            val appWidgetManager = AppWidgetManager.getInstance(this)
            val provider = ComponentName(this, ClassicSearchWidgetProvider::class.java)
            if (appWidgetManager.isRequestPinAppWidgetSupported) {
                appWidgetManager.requestPinAppWidget(provider, null, null)
            } else {
                Toast.makeText(this, R.string.toast_pin_widget_hint, Toast.LENGTH_LONG).show()
            }
        }

        btnSave.setOnClickListener { v ->
            performPreviewHaptic(v)
            val replaceDock = switchReplaceDock.isChecked
            autoSaveAndRefreshWidget()

            if (ShizukuHelper.hasWriteSecureSettings(applicationContext)) {
                applyDockSettingsAsync(enable = replaceDock, showToast = true)
            } else {
                Toast.makeText(this, R.string.toast_widget_updated, Toast.LENGTH_SHORT).show()
            }

            if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                val resultValue = Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                setResult(Activity.RESULT_OK, resultValue)
                finish()
            }
        }

        updateStatusUi()
    }

    private fun executeOnIo(block: () -> Unit): Boolean {
        if (ioExecutor.isShutdown) return false
        return try {
            ioExecutor.execute(block)
            true
        } catch (_: RejectedExecutionException) {
            false
        }
    }

    private fun copyCommandToClipboard(command: String, toastResId: Int) {
        val clipboard = getSystemService(ClipboardManager::class.java) ?: return
        val clip = ClipData.newPlainText(getString(R.string.adb_clipboard_label), command)
        clipboard.setPrimaryClip(clip)
        Toast.makeText(this, toastResId, Toast.LENGTH_SHORT).show()
    }

    private fun applyDockSettingsAsync(enable: Boolean, showToast: Boolean) {
        if (isApplyingDockSettings) return
        isApplyingDockSettings = true
        val appCtx = applicationContext
        val scheduled = executeOnIo {
            var applied = false
            var restarted = false
            var missingPermission = false
            try {
                applied = ServiceHelper.applyDockReplacement(appCtx, enable)
                if (applied && enable) {
                    ServiceHelper.ensureAccessibilityServiceEnabled(appCtx)
                }
                if (applied && ShizukuHelper.isRunning() && ShizukuHelper.isPermissionGranted()) {
                    restarted = ShizukuHelper.restartPixelLauncher()
                }
            } catch (_: SecurityException) {
                missingPermission = true
            } finally {
                isApplyingDockSettings = false
            }
            runOnUiThread {
                if (isFinishing || isDestroyed) return@runOnUiThread
                updateStatusUi()
                if (!showToast) return@runOnUiThread
                when {
                    missingPermission -> Toast.makeText(
                        this,
                        R.string.toast_missing_write_secure,
                        Toast.LENGTH_LONG
                    ).show()
                    !applied -> Toast.makeText(
                        this,
                        R.string.toast_dock_update_failed,
                        Toast.LENGTH_LONG
                    ).show()
                    enable && restarted -> Toast.makeText(
                        this,
                        R.string.toast_dock_updated_restarted,
                        Toast.LENGTH_SHORT
                    ).show()
                    enable -> Toast.makeText(
                        this,
                        R.string.toast_dock_updated,
                        Toast.LENGTH_SHORT
                    ).show()
                    restarted -> Toast.makeText(
                        this,
                        R.string.toast_dock_restored_restarted,
                        Toast.LENGTH_SHORT
                    ).show()
                    else -> Toast.makeText(
                        this,
                        R.string.toast_dock_restored,
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }
        if (!scheduled) {
            isApplyingDockSettings = false
        }
    }

    private fun applyWindowInsets() {
        val mainRoot = findViewById<View>(R.id.main_root)
        val headerContainer = findViewById<View>(R.id.header_container)
        val scrollContent = findViewById<View>(R.id.scroll_content)
        val bottomActionBar = findViewById<View>(R.id.bottom_action_bar)

        val headerInitialLeft = headerContainer.paddingLeft
        val headerInitialTop = headerContainer.paddingTop
        val headerInitialRight = headerContainer.paddingRight
        val headerInitialBottom = headerContainer.paddingBottom

        val scrollInitialLeft = scrollContent.paddingLeft
        val scrollInitialTop = scrollContent.paddingTop
        val scrollInitialRight = scrollContent.paddingRight
        val scrollInitialBottom = scrollContent.paddingBottom

        val bottomInitialLeft = bottomActionBar.paddingLeft
        val bottomInitialTop = bottomActionBar.paddingTop
        val bottomInitialRight = bottomActionBar.paddingRight
        val bottomInitialBottom = bottomActionBar.paddingBottom

        ViewCompat.setOnApplyWindowInsetsListener(mainRoot) { _, windowInsets ->
            val insets = windowInsets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
            )
            headerContainer.setPadding(
                headerInitialLeft + insets.left,
                headerInitialTop + insets.top,
                headerInitialRight + insets.right,
                headerInitialBottom
            )
            scrollContent.setPadding(
                scrollInitialLeft + insets.left,
                scrollInitialTop,
                scrollInitialRight + insets.right,
                scrollInitialBottom
            )
            bottomActionBar.setPadding(
                bottomInitialLeft + insets.left,
                bottomInitialTop,
                bottomInitialRight + insets.right,
                bottomInitialBottom + insets.bottom
            )
            WindowInsetsCompat.CONSUMED
        }
    }

    override fun onResume() {
        super.onResume()
        updateStatusUi()
    }

    override fun onDestroy() {
        try {
            Shizuku.removeRequestPermissionResultListener(shizukuPermissionListener)
            Shizuku.removeBinderReceivedListener(shizukuBinderReceivedListener)
            Shizuku.removeBinderDeadListener(shizukuBinderDeadListener)
        } catch (_: Throwable) {
            // Ignore
        }
        ioExecutor.shutdown()
        super.onDestroy()
    }

    private fun resolveSearchEngineRole(): String {
        return if (Build.VERSION.SDK_INT >= 37) {
            RoleManager.ROLE_SEARCH_ENGINE
        } else {
            ServiceHelper.ROLE_SEARCH_ENGINE
        }
    }

    private fun requestDefaultSearchEngine() {
        try {
            val roleManager = getSystemService(RoleManager::class.java)
            val role = resolveSearchEngineRole()
            if (roleManager != null && roleManager.isRoleAvailable(role)) {
                roleRequestLauncher.launch(roleManager.createRequestRoleIntent(role))
                return
            }
        } catch (_: Throwable) {
            // Fall through to launcher / system search settings
        }

        val candidates = listOf(
            Intent().setComponent(
                ComponentName(
                    ServiceHelper.PIXEL_LAUNCHER_PACKAGE,
                    "${ServiceHelper.PIXEL_LAUNCHER_PACKAGE}.search.SearchEngineSettings"
                )
            ),
            Intent().setComponent(
                ComponentName(
                    ServiceHelper.PIXEL_LAUNCHER_PACKAGE,
                    "${ServiceHelper.PIXEL_LAUNCHER_PACKAGE}.settings.SearchEngineSettings"
                )
            ),
            Intent().setComponent(
                ComponentName(
                    ServiceHelper.PIXEL_LAUNCHER_PACKAGE,
                    "${ServiceHelper.PIXEL_LAUNCHER_PACKAGE}.SearchEngineSettings"
                )
            ),
            Intent().setComponent(
                ComponentName(
                    ServiceHelper.PIXEL_LAUNCHER_PACKAGE,
                    "${ServiceHelper.PIXEL_LAUNCHER_PACKAGE}.SettingsActivity"
                )
            ),
            Intent(ACTION_SEARCH_SETTINGS),
            Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS),
            Intent(Settings.ACTION_HOME_SETTINGS)
        )

        for (candidate in candidates) {
            if (packageManager.resolveActivity(candidate, 0) != null) {
                try {
                    startActivity(candidate)
                    return
                } catch (_: Exception) {
                    // Try next fallback
                }
            }
        }

        Toast.makeText(this, R.string.toast_default_search_unavailable, Toast.LENGTH_LONG).show()
    }

    private fun grantAndEnableAsync(showSuccessToast: Boolean) {
        if (isGrantingViaShizuku) return
        isGrantingViaShizuku = true
        val appCtx = applicationContext
        val enableDock = switchReplaceDock.isChecked
        val scheduled = executeOnIo {
            var granted = false
            try {
                granted = ShizukuHelper.grantWriteSecureSettings(appCtx)
                if (granted && enableDock) {
                    ServiceHelper.applyDockReplacement(appCtx, true)
                    ServiceHelper.ensureAccessibilityServiceEnabled(appCtx)
                    ShizukuHelper.enableAccessibilityService(appCtx)
                    ShizukuHelper.restartPixelLauncher()
                }
            } finally {
                isGrantingViaShizuku = false
            }
            runOnUiThread {
                if (isFinishing || isDestroyed) return@runOnUiThread
                if (showSuccessToast) {
                    Toast.makeText(
                        this,
                        if (granted) R.string.toast_permissions_granted else R.string.toast_permissions_failed,
                        if (granted) Toast.LENGTH_SHORT else Toast.LENGTH_LONG
                    ).show()
                }
                updateStatusUi()
            }
        }
        if (!scheduled) {
            isGrantingViaShizuku = false
        }
    }

    private fun enableAccessibilityServiceAsync() {
        val appCtx = applicationContext
        executeOnIo {
            val enabled = ServiceHelper.ensureAccessibilityServiceEnabled(appCtx) ||
                ShizukuHelper.enableAccessibilityService(appCtx)
            runOnUiThread {
                if (isFinishing || isDestroyed) return@runOnUiThread
                Toast.makeText(
                    this,
                    if (enabled) R.string.toast_a11y_enabled else R.string.toast_a11y_enable_failed,
                    if (enabled) Toast.LENGTH_SHORT else Toast.LENGTH_LONG
                ).show()
                updateStatusUi()
            }
        }
    }

    private fun updateStatusUi() {
        val colorActive = ContextCompat.getColor(this, R.color.status_active)
        val colorWarning = ContextCompat.getColor(this, R.color.status_warning)
        val colorError = ContextCompat.getColor(this, R.color.status_error)
        val colorInactive = ContextCompat.getColor(this, R.color.status_inactive)

        val dockStatus = ServiceHelper.getDockReplacementStatus(this)
        val isInstalled = ShizukuHelper.isInstalled(this)
        val isRunning = ShizukuHelper.isRunning()
        val isShizukuGranted = ShizukuHelper.isPermissionGranted()
        val hasWriteSecure = ShizukuHelper.hasWriteSecureSettings(this)
        val isA11yActive = ShizukuHelper.isAccessibilityServiceEnabled(this)

        // 0. Primary Default Search Engine Status
        when {
            dockStatus.roleSearchEngineHeld -> {
                txtDefaultSearchStatus.setText(R.string.status_default_search_role)
                txtDefaultSearchStatus.setTextColor(colorActive)
            }
            dockStatus.selectedSearchEngineActive || dockStatus.globalSearchActivityActive -> {
                txtDefaultSearchStatus.setText(R.string.status_default_search_settings)
                txtDefaultSearchStatus.setTextColor(colorActive)
            }
            else -> {
                txtDefaultSearchStatus.setText(R.string.status_default_search_inactive)
                txtDefaultSearchStatus.setTextColor(colorWarning)
            }
        }

        // Auto-grant WRITE_SECURE_SETTINGS asynchronously if Shizuku is running and permission is granted
        if (!hasWriteSecure && isRunning && isShizukuGranted) {
            grantAndEnableAsync(showSuccessToast = false)
        }

        // Auto-request Shizuku permission once on launch if Shizuku is running
        if (isRunning && !isShizukuGranted && !hasAutoRequestedShizuku) {
            hasAutoRequestedShizuku = true
            ShizukuHelper.requestPermission(ShizukuHelper.SHIZUKU_REQUEST_CODE)
        }

        // 1. Shizuku Status
        when {
            !isInstalled -> {
                txtShizukuStatus.setText(R.string.status_shizuku_not_installed)
                txtShizukuStatus.setTextColor(colorInactive)
            }
            !isRunning -> {
                txtShizukuStatus.setText(R.string.status_shizuku_not_running)
                txtShizukuStatus.setTextColor(colorError)
            }
            isShizukuGranted -> {
                txtShizukuStatus.setText(R.string.status_shizuku_active)
                txtShizukuStatus.setTextColor(colorActive)
            }
            else -> {
                txtShizukuStatus.setText(R.string.status_shizuku_need_permission)
                txtShizukuStatus.setTextColor(colorWarning)
            }
        }

        // 2. WRITE_SECURE_SETTINGS Status (read-only: never mutate A11y on main thread here)
        if (hasWriteSecure) {
            txtWriteSecureStatus.setText(R.string.status_write_secure_granted)
            txtWriteSecureStatus.setTextColor(colorActive)
        } else {
            txtWriteSecureStatus.setText(R.string.status_write_secure_not_granted)
            txtWriteSecureStatus.setTextColor(colorWarning)
        }

        // 3. Launcher Sync Accessibility Service
        if (isA11yActive) {
            txtA11yStatus.setText(R.string.status_a11y_active)
            txtA11yStatus.setTextColor(colorActive)
        } else {
            txtA11yStatus.setText(R.string.status_a11y_inactive)
            txtA11yStatus.setTextColor(colorInactive)
        }

        // 4. Real Dock Replacement Status
        when {
            dockStatus.roleSearchEngineHeld -> {
                txtDockStatus.setText(R.string.status_dock_active_role)
                txtDockStatus.setTextColor(colorActive)
            }
            dockStatus.selectedSearchEngineActive && dockStatus.globalSearchActivityActive -> {
                txtDockStatus.setText(R.string.status_dock_active_dual)
                txtDockStatus.setTextColor(colorActive)
            }
            dockStatus.selectedSearchEngineActive || dockStatus.globalSearchActivityActive -> {
                txtDockStatus.setText(R.string.status_dock_active_partial)
                txtDockStatus.setTextColor(colorWarning)
            }
            !switchReplaceDock.isChecked -> {
                txtDockStatus.setText(R.string.status_dock_disabled)
                txtDockStatus.setTextColor(colorInactive)
            }
            !hasWriteSecure -> {
                txtDockStatus.setText(R.string.status_dock_missing_permission)
                txtDockStatus.setTextColor(colorWarning)
            }
            else -> {
                txtDockStatus.setText(R.string.status_dock_disabled)
                txtDockStatus.setTextColor(colorInactive)
            }
        }

        // 5. Shizuku Button Text and Action State
        when {
            hasWriteSecure && isA11yActive -> {
                btnRequestShizuku.setText(R.string.btn_shizuku_all_active)
                btnRequestShizuku.isEnabled = false
            }
            hasWriteSecure && !isA11yActive && switchReplaceDock.isChecked -> {
                btnRequestShizuku.setText(R.string.btn_shizuku_enable_a11y)
                btnRequestShizuku.isEnabled = true
            }
            isRunning && isShizukuGranted && !hasWriteSecure -> {
                btnRequestShizuku.setText(R.string.btn_shizuku_grant)
                btnRequestShizuku.isEnabled = true
            }
            isRunning && !isShizukuGranted -> {
                btnRequestShizuku.setText(R.string.btn_shizuku_request)
                btnRequestShizuku.isEnabled = true
            }
            !isRunning && isInstalled -> {
                btnRequestShizuku.setText(R.string.btn_shizuku_open)
                btnRequestShizuku.isEnabled = true
            }
            !isInstalled -> {
                btnRequestShizuku.setText(R.string.btn_shizuku_install)
                btnRequestShizuku.isEnabled = true
            }
            else -> {
                btnRequestShizuku.setText(R.string.btn_shizuku_configure)
                btnRequestShizuku.isEnabled = true
            }
        }
    }

    private fun handleShizukuAction() {
        val isInstalled = ShizukuHelper.isInstalled(this)
        val isRunning = ShizukuHelper.isRunning()
        val isShizukuGranted = ShizukuHelper.isPermissionGranted()
        val hasWriteSecure = ShizukuHelper.hasWriteSecureSettings(this)
        val isA11yActive = ShizukuHelper.isAccessibilityServiceEnabled(this)

        when {
            hasWriteSecure && !isA11yActive && switchReplaceDock.isChecked -> {
                enableAccessibilityServiceAsync()
            }
            !isInstalled -> {
                try {
                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://shizuku.rikka.app/download/"))
                    startActivity(intent)
                } catch (_: Exception) {
                    Toast.makeText(this, R.string.toast_install_shizuku_hint, Toast.LENGTH_LONG).show()
                }
            }
            !isRunning -> {
                val shizukuPkg = ShizukuHelper.findInstalledPackage(this) ?: ShizukuHelper.SHIZUKU_PACKAGE
                val intent = packageManager.getLaunchIntentForPackage(shizukuPkg)
                if (intent != null) {
                    try {
                        startActivity(intent)
                    } catch (_: Exception) {
                        Toast.makeText(this, R.string.toast_start_shizuku_hint, Toast.LENGTH_LONG).show()
                    }
                } else {
                    Toast.makeText(this, R.string.toast_start_shizuku_hint, Toast.LENGTH_LONG).show()
                }
            }
            !isShizukuGranted -> {
                ShizukuHelper.requestPermission(ShizukuHelper.SHIZUKU_REQUEST_CODE)
            }
            !hasWriteSecure -> {
                grantAndEnableAsync(showSuccessToast = true)
            }
            else -> {
                grantAndEnableAsync(showSuccessToast = true)
            }
        }
    }

    private fun formatActionLabel(action: String): String {
        return when {
            action == WidgetPrefs.ACTION_VOICE_SEARCH -> getString(R.string.action_voice_search)
            action == WidgetPrefs.ACTION_GEMINI -> getString(R.string.action_gemini)
            action == WidgetPrefs.ACTION_GOOGLE_LENS -> getString(R.string.action_google_lens)
            action == WidgetPrefs.ACTION_AI_MODE -> getString(R.string.action_ai_mode)
            action == WidgetPrefs.ACTION_CHATGPT -> getString(R.string.action_chatgpt)
            action == WidgetPrefs.ACTION_PERPLEXITY -> getString(R.string.action_perplexity)
            action == WidgetPrefs.ACTION_QR_SCANNER -> getString(R.string.action_qr_scanner)
            action == WidgetPrefs.ACTION_BROWSER_BRAVE -> getString(R.string.action_browser_brave)
            action == WidgetPrefs.ACTION_BROWSER_FIREFOX -> getString(R.string.action_browser_firefox)
            action == WidgetPrefs.ACTION_BROWSER_CROMITE -> getString(R.string.action_browser_cromite)
            action.startsWith(WidgetPrefs.PREFIX_APP) -> {
                val pkg = action.removePrefix(WidgetPrefs.PREFIX_APP)
                try {
                    val ai = packageManager.getApplicationInfo(pkg, 0)
                    packageManager.getApplicationLabel(ai).toString()
                } catch (_: Exception) {
                    pkg
                }
            }
            else -> getString(R.string.action_voice_search)
        }
    }

    private fun showActionPickerDialog(currentAction: String, onSelected: (String) -> Unit) {
        val presetCodes = arrayOf(
            WidgetPrefs.ACTION_VOICE_SEARCH,
            WidgetPrefs.ACTION_GEMINI,
            WidgetPrefs.ACTION_GOOGLE_LENS,
            WidgetPrefs.ACTION_AI_MODE,
            WidgetPrefs.ACTION_CHATGPT,
            WidgetPrefs.ACTION_PERPLEXITY,
            WidgetPrefs.ACTION_QR_SCANNER,
            WidgetPrefs.ACTION_BROWSER_BRAVE,
            WidgetPrefs.ACTION_BROWSER_FIREFOX,
            WidgetPrefs.ACTION_BROWSER_CROMITE
        )
        val labels = arrayOf(
            getString(R.string.action_voice_search),
            getString(R.string.action_gemini),
            getString(R.string.action_google_lens),
            getString(R.string.action_ai_mode),
            getString(R.string.action_chatgpt),
            getString(R.string.action_perplexity),
            getString(R.string.action_qr_scanner),
            getString(R.string.action_browser_brave),
            getString(R.string.action_browser_firefox),
            getString(R.string.action_browser_cromite),
            getString(R.string.btn_choose_custom_app)
        )
        val checkedIndex = presetCodes.indexOf(currentAction).let {
            if (it >= 0) it else if (currentAction.startsWith(WidgetPrefs.PREFIX_APP)) labels.lastIndex else -1
        }

        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.dialog_select_action)
            .setSingleChoiceItems(labels, checkedIndex) { dialog, which ->
                dialog.dismiss()
                if (which == labels.lastIndex) {
                    showInstalledAppsDialog(onSelected)
                } else {
                    onSelected(presetCodes[which])
                }
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun showInstalledAppsDialog(onSelected: (String) -> Unit) {
        val appCtx = applicationContext
        executeOnIo {
            val pm = appCtx.packageManager
            val mainIntent = Intent(Intent.ACTION_MAIN, null).apply {
                addCategory(Intent.CATEGORY_LAUNCHER)
            }
            val resolved = try {
                pm.queryIntentActivities(mainIntent, 0)
            } catch (_: Exception) {
                emptyList()
            }
            val apps = resolved
                .mapNotNull { info ->
                    val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
                    val label = info.loadLabel(pm).toString().takeIf { it.isNotBlank() } ?: pkg
                    label to pkg
                }
                .distinctBy { it.second }
                .sortedBy { it.first.lowercase() }

            runOnUiThread {
                if (isFinishing || isDestroyed) return@runOnUiThread
                if (apps.isEmpty()) {
                    Toast.makeText(this, R.string.toast_no_apps_found, Toast.LENGTH_SHORT).show()
                    return@runOnUiThread
                }
                val itemLabels = apps.map { getString(R.string.format_app_item, it.first, it.second) }.toTypedArray()
                MaterialAlertDialogBuilder(this)
                    .setTitle(R.string.dialog_choose_app)
                    .setItems(itemLabels) { dialog, which ->
                        dialog.dismiss()
                        onSelected("${WidgetPrefs.PREFIX_APP}${apps[which].second}")
                    }
                    .setNegativeButton(android.R.string.cancel, null)
                    .show()
            }
        }
    }

    companion object {
        private const val ACTION_SEARCH_SETTINGS = "android.search.action.SEARCH_SETTINGS"
    }
}
