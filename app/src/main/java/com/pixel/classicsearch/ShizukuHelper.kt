package com.pixel.classicsearch

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.provider.Settings
import android.util.Log
import androidx.core.content.ContextCompat
import rikka.shizuku.Shizuku
import java.util.concurrent.TimeUnit

object ShizukuHelper {
    private const val TAG = "ShizukuHelper"
    const val SHIZUKU_PACKAGE = "moe.shizuku.privileged.api"
    const val SHIZUKU_REQUEST_CODE = 2001

    /**
     * Known Shizuku package names including Android 17-compatible forks
     * (Shizuku+, Shizuku-Next, and drop-in variants).
     */
    val KNOWN_SHIZUKU_PACKAGES = listOf(
        "moe.shizuku.privileged.api",
        "af.shizuku.plus.api",
        "moe.shizuku.privileged.api.next",
        "com.rushiranpise.shizuku"
    )

    fun findInstalledPackage(context: Context): String? {
        val pm = context.packageManager
        for (pkg in KNOWN_SHIZUKU_PACKAGES) {
            try {
                pm.getPackageInfo(pkg, 0)
                return pkg
            } catch (_: PackageManager.NameNotFoundException) {
                // Check next known fork
            }
        }
        return null
    }

    fun isInstalled(context: Context): Boolean {
        return isRunning() || findInstalledPackage(context) != null
    }

    fun isRunning(): Boolean {
        return try {
            Shizuku.pingBinder()
        } catch (_: Throwable) {
            false
        }
    }

    fun isPermissionGranted(): Boolean {
        if (!isRunning()) return false
        return try {
            if (Shizuku.isPreV11()) {
                false
            } else {
                Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
            }
        } catch (e: Throwable) {
            Log.e(TAG, "Failed to check Shizuku permission", e)
            false
        }
    }

    fun requestPermission(requestCode: Int = SHIZUKU_REQUEST_CODE) {
        if (isRunning() && !isPermissionGranted()) {
            try {
                Shizuku.requestPermission(requestCode)
            } catch (e: Throwable) {
                Log.e(TAG, "Failed to request Shizuku permission", e)
            }
        }
    }

    fun hasWriteSecureSettings(context: Context): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.WRITE_SECURE_SETTINGS
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun isAccessibilityServiceEnabled(context: Context): Boolean {
        val serviceComponent = ComponentName(context, LauncherStateService::class.java).flattenToString()
        val shortComponent = "${context.packageName}/.LauncherStateService"
        val enabledServices = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        )
        val a11yEnabled = Settings.Secure.getInt(
            context.contentResolver,
            Settings.Secure.ACCESSIBILITY_ENABLED,
            0
        )
        return a11yEnabled == 1 && ServiceHelper.isAccessibilityComponentPresent(
            enabledServices,
            serviceComponent,
            shortComponent
        )
    }

    /**
     * Executes a command directly via `Shizuku.newProcess(args, null, null)` without `sh -c`
     * interpolation, draining stdout and stderr concurrently on daemon threads to avoid deadlocks.
     */
    private fun execShizukuCommand(args: Array<String>): Int {
        require(args.isNotEmpty()) { "Command args must not be empty" }
        val method = Shizuku::class.java.getDeclaredMethod(
            "newProcess",
            Array<String>::class.java,
            Array<String>::class.java,
            String::class.java
        )
        method.isAccessible = true
        val process = method.invoke(null, args, null, null) as Process
        return try {
            try {
                process.outputStream.close()
            } catch (_: Exception) {}

            val stdoutThread = Thread {
                try {
                    process.inputStream.use { it.readBytes() }
                } catch (_: Exception) {}
            }.apply {
                name = "shizuku-stdout-drain"
                isDaemon = true
                start()
            }

            val stderrThread = Thread {
                try {
                    process.errorStream.use { it.readBytes() }
                } catch (_: Exception) {}
            }.apply {
                name = "shizuku-stderr-drain"
                isDaemon = true
                start()
            }

            val finished = process.waitFor(5, TimeUnit.SECONDS)
            val exitCode = if (finished) {
                process.exitValue()
            } else {
                process.destroyForcibly()
                -1
            }
            try {
                stdoutThread.join(250L)
                stderrThread.join(250L)
            } catch (_: InterruptedException) {
                Thread.currentThread().interrupt()
            }
            exitCode
        } finally {
            process.destroy()
        }
    }

    fun grantWriteSecureSettings(context: Context): Boolean {
        if (hasWriteSecureSettings(context)) return true
        if (!isRunning() || !isPermissionGranted()) {
            Log.w(TAG, "Cannot grant permission: Shizuku running=${isRunning()}, granted=${isPermissionGranted()}")
            return false
        }
        return try {
            val args = arrayOf("pm", "grant", context.packageName, Manifest.permission.WRITE_SECURE_SETTINGS)
            val exitCode = execShizukuCommand(args)
            Log.i(TAG, "Executed '${args.joinToString(" ")}', exit code: $exitCode")
            exitCode == 0
        } catch (e: Throwable) {
            Log.e(TAG, "Failed to grant WRITE_SECURE_SETTINGS via Shizuku", e)
            false
        }
    }

    fun enableAccessibilityService(context: Context): Boolean {
        if (!WidgetPrefs.isReplaceDockEnabled(context)) {
            return false
        }
        if (hasWriteSecureSettings(context)) {
            ServiceHelper.ensureAccessibilityServiceEnabled(context)
            return isAccessibilityServiceEnabled(context)
        }
        if (!isRunning() || !isPermissionGranted()) {
            return false
        }
        return try {
            val serviceComponent = ComponentName(context, LauncherStateService::class.java).flattenToString()
            val shortComponent = "${context.packageName}/.LauncherStateService"
            val cr = context.contentResolver
            val existing = Settings.Secure.getString(cr, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
            val merged = ServiceHelper.mergeAccessibilityService(existing, serviceComponent, shortComponent)

            val serviceExit = if (merged != null) {
                execShizukuCommand(
                    arrayOf("settings", "put", "secure", Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES, merged)
                )
            } else {
                0
            }
            val enableExit = execShizukuCommand(
                arrayOf("settings", "put", "secure", Settings.Secure.ACCESSIBILITY_ENABLED, "1")
            )
            Log.i(TAG, "Executed enable a11y service via Shizuku, exits=($serviceExit, $enableExit)")
            serviceExit == 0 && enableExit == 0
        } catch (e: Throwable) {
            Log.e(TAG, "Failed to enable AccessibilityService via Shizuku", e)
            false
        }
    }

    /**
     * Force-stops Pixel Launcher so it immediately re-reads `selected_search_engine`
     * and `search_global_search_activity` on Android 17 QPR2+ / Android 18.
     */
    fun restartPixelLauncher(): Boolean {
        if (!isRunning() || !isPermissionGranted()) {
            Log.w(TAG, "Cannot restart Pixel Launcher: Shizuku running=${isRunning()}, granted=${isPermissionGranted()}")
            return false
        }
        return try {
            val exitCode = execShizukuCommand(
                arrayOf("am", "force-stop", ServiceHelper.PIXEL_LAUNCHER_PACKAGE)
            )
            Log.i(TAG, "Executed restartPixelLauncher, exit code: $exitCode")
            exitCode == 0
        } catch (e: Throwable) {
            Log.e(TAG, "Failed to restart Pixel Launcher via Shizuku", e)
            false
        }
    }
}
