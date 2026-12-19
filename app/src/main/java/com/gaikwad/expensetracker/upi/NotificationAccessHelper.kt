package com.gaikwad.expensetracker.upi

import android.app.Activity
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat

object NotificationAccessHelper {

    fun listenerComponentName(context: Context): ComponentName {
        return ComponentName(context.packageName, UpiNotificationListenerService::class.java.name)
    }

    /**
     * Checks both NotificationManagerCompat and Settings.Secure enabled_notification_listeners
     * so permission grants and revocations are detected reliably across Android versions.
     */
    fun hasNotificationListenerAccess(context: Context): Boolean {
        val pkg = context.packageName
        val compatGranted = try {
            NotificationManagerCompat.getEnabledListenerPackages(context).contains(pkg)
        } catch (_: Exception) {
            false
        }
        if (compatGranted) return true

        val flat = try {
            Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners")
        } catch (_: Exception) {
            null
        } ?: return false

        val expectedComponent = listenerComponentName(context).flattenToString()
        val shortComponent = listenerComponentName(context).flattenToShortString()
        return flat.split(':').any { entry ->
            val trimmed = entry.trim()
            trimmed == expectedComponent ||
                trimmed == shortComponent ||
                trimmed.startsWith("$pkg/")
        }
    }

    /**
     * Opens Android's Notification Access settings screen so the user can grant or revoke access.
     */
    fun openNotificationListenerSettings(context: Context): Boolean {
        val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply {
            if (context !is Activity) {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
        return try {
            if (intent.resolveActivity(context.packageManager) != null) {
                context.startActivity(intent)
                true
            } else {
                false
            }
        } catch (_: Exception) {
            false
        }
    }
}
