package com.pixel.classicsearch

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import java.util.concurrent.Executors

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action
        Log.i(TAG, "Received action: $action")
        if (action != Intent.ACTION_BOOT_COMPLETED && action != Intent.ACTION_MY_PACKAGE_REPLACED) {
            return
        }

        val appContext = context.applicationContext
        if (!WidgetPrefs.isReplaceDockEnabled(appContext)) {
            Log.i(TAG, "Dock replacement disabled by user; skipping boot sync")
            return
        }

        val pendingResult = goAsync()
        val executor = Executors.newSingleThreadExecutor()
        executor.execute {
            try {
                if (ShizukuHelper.hasWriteSecureSettings(appContext)) {
                    ServiceHelper.applyDockReplacement(appContext, enable = true)
                    ServiceHelper.ensureAccessibilityServiceEnabled(appContext)
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to sync dock replacement on boot/replace", e)
            } finally {
                pendingResult.finish()
                executor.shutdown()
            }
        }
    }

    companion object {
        private const val TAG = "BootReceiver"
    }
}
