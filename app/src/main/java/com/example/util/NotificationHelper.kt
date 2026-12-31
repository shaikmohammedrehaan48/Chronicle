package com.example.util

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat

private const val NOTIF_PREFS = "chronicle_boot_cache"
private const val KEY_ASKED_NOTIF_PERM = "asked_notification_permission"

/**
 * Defensive notification permission and system-settings navigation helpers.
 * Tracks whether POST_NOTIFICATIONS was already requested so we can accurately distinguish
 * "can ask via OS dialog again" from "permanently restricted by Android".
 */
object NotificationHelper {

    fun findActivity(context: Context): Activity? {
        var current: Context? = context
        while (current is ContextWrapper) {
            if (current is Activity) return current
            current = current.baseContext
        }
        return null
    }

    fun hasNotificationPermission(context: Context): Boolean = runCatching {
        val osEnabled = NotificationManagerCompat.from(context).areNotificationsEnabled()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val runtimeGranted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            runtimeGranted && osEnabled
        } else {
            osEnabled
        }
    }.getOrDefault(false)

    fun hasAskedRuntimePermission(context: Context): Boolean = runCatching {
        context.applicationContext
            .getSharedPreferences(NOTIF_PREFS, Context.MODE_PRIVATE)
            .getBoolean(KEY_ASKED_NOTIF_PERM, false)
    }.getOrDefault(false)

    fun markAskedRuntimePermission(context: Context) {
        runCatching {
            context.applicationContext
                .getSharedPreferences(NOTIF_PREFS, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(KEY_ASKED_NOTIF_PERM, true)
                .apply()
        }
    }

    /**
     * Returns true if the system permission popup can still be shown on Android 13+.
     * Returns false when the OS popup limit has been reached ("Don't ask again" / denied twice).
     */
    fun canShowRuntimePermissionDialog(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return false
        val activity = findActivity(context) ?: return false
        if (!hasAskedRuntimePermission(context)) return true
        return runCatching {
            ActivityCompat.shouldShowRequestPermissionRationale(
                activity,
                Manifest.permission.POST_NOTIFICATIONS
            )
        }.getOrDefault(false)
    }

    fun openAppNotificationSettings(context: Context): Boolean {
        val primary = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        } else {
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.fromParts("package", context.packageName, null)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
        if (runCatching { context.startActivity(primary) }.isSuccess) return true

        val fallback = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", context.packageName, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching { context.startActivity(fallback) }.isSuccess
    }
}
