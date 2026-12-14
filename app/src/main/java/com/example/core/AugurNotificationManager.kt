package com.example.core

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R

object AugurNotificationManager {

    const val CHANNEL_AUTOPAY = "augur_autopay_prevention"
    const val CHANNEL_SUBSCRIPTIONS = "augur_subscription_renewals"
    const val CHANNEL_WARRANTIES = "augur_warranty_expiry"
    const val CHANNEL_REMINDERS = "augur_agreements_reminders"

    const val EXTRA_TARGET_TRACKER_TAB = "extra_target_tracker_tab"
    const val ACTION_FIRE_ALERT = "com.aistudio.augur.ACTION_FIRE_ALERT"
    const val ACTION_SNOOZE_ALERT = "com.aistudio.augur.ACTION_SNOOZE_ALERT"

    const val EXTRA_ALERT_ID = "extra_alert_id"
    const val EXTRA_ALERT_CATEGORY = "extra_alert_category"
    const val EXTRA_ALERT_TITLE = "extra_alert_title"
    const val EXTRA_ALERT_BODY = "extra_alert_body"
    const val EXTRA_ALERT_TARGET_TAB = "extra_alert_target_tab"
    const val EXTRA_ALERT_HIGH_PRIORITY = "extra_alert_high_priority"

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return

        val channels = listOf(
            NotificationChannel(
                CHANNEL_AUTOPAY,
                "AutoPay Debit Prevention",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Early alerts before scheduled AutoPay debits so you can pause or revoke unwanted mandates in time."
                enableVibration(true)
            },
            NotificationChannel(
                CHANNEL_SUBSCRIPTIONS,
                "Subscription Renewals",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Advance reminders before recurring subscriptions renew."
            },
            NotificationChannel(
                CHANNEL_WARRANTIES,
                "Warranty Expiries",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Early notices before product warranties expire so you can file claims in time."
            },
            NotificationChannel(
                CHANNEL_REMINDERS,
                "Agreements & Custom Reminders",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Agreement notice periods, lease end dates, and custom scheduled reminders."
            }
        )
        channels.forEach { manager.createNotificationChannel(it) }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        val runtimeGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
        return runtimeGranted && NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    fun postAlertNotification(
        context: Context,
        alertId: String,
        category: String,
        title: String,
        body: String,
        targetTab: Int,
        highPriority: Boolean
    ): Boolean {
        if (!hasNotificationPermission(context)) return false
        ensureChannels(context)

        val channelId = when (category) {
            "AUTOPAY" -> CHANNEL_AUTOPAY
            "SUBSCRIPTION" -> CHANNEL_SUBSCRIPTIONS
            "WARRANTY" -> CHANNEL_WARRANTIES
            else -> CHANNEL_REMINDERS
        }

        val notifId = alertId.hashCode()

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_TARGET_TRACKER_TAB, targetTab)
        }
        val openPendingIntent = PendingIntent.getActivity(
            context,
            notifId,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val snoozeIntent = Intent(context, AugurNotificationReceiver::class.java).apply {
            action = ACTION_SNOOZE_ALERT
            putExtra(EXTRA_ALERT_ID, alertId)
            putExtra(EXTRA_ALERT_CATEGORY, category)
            putExtra(EXTRA_ALERT_TITLE, title)
            putExtra(EXTRA_ALERT_BODY, body)
            putExtra(EXTRA_ALERT_TARGET_TAB, targetTab)
            putExtra(EXTRA_ALERT_HIGH_PRIORITY, highPriority)
        }
        val snoozePendingIntent = PendingIntent.getBroadcast(
            context,
            (alertId + "_snooze").hashCode(),
            snoozeIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val actionLabel = when (category) {
            "AUTOPAY" -> "Review AutoPay"
            "WARRANTY" -> "Check Warranty"
            "SUBSCRIPTION" -> "View Renewal"
            else -> "Open Reminder"
        }

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(if (highPriority) NotificationCompat.PRIORITY_HIGH else NotificationCompat.PRIORITY_DEFAULT)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(openPendingIntent)
            .addAction(0, actionLabel, openPendingIntent)
            .addAction(0, "Snooze 1d", snoozePendingIntent)
            .build()

        return try {
            NotificationManagerCompat.from(context).notify(notifId, notification)
            true
        } catch (_: SecurityException) {
            false
        }
    }

    fun sendPreviewAutoPayNotification(context: Context): Boolean {
        return postAlertNotification(
            context = context,
            alertId = "augur_preview_alert_${System.currentTimeMillis()}",
            category = "AUTOPAY",
            title = "AutoPay Prevention Alert",
            body = "Example alert: Augur warns you early before AutoPay mandates, subscription renewals, or warranties expire so you can pause or claim in time.",
            targetTab = 1,
            highPriority = true
        )
    }
}
