package com.example.core

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.data.ReminderRecord
import com.example.data.SubscriptionRecord
import com.example.data.WarrantyRecord
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar
import java.util.concurrent.TimeUnit

private const val SCHED_TAG = "AugurAlertScheduler"
private const val PREFS_NAME = "augur_scheduled_alerts_store"
private const val KEY_ALERTS_JSON = "scheduled_alerts_json"
private const val KEY_FIRED_KEYS = "fired_alert_keys_v1"

data class ScheduledAlert(
    val id: String,
    val category: String,
    val title: String,
    val body: String,
    val triggerAtMillis: Long,
    val targetTab: Int,
    val highPriority: Boolean
)

/**
 * Schedules battery-friendly, Play-policy-compliant early notifications (via AlarmManager
 * inexact setAndAllowWhileIdle, requiring zero restricted exact-alarm permissions) for:
 * 1. AutoPay early debit detection & prevention (high priority)
 * 2. Subscription renewals
 * 3. Warranty expiries
 * 4. Agreements & custom reminders
 */
object AugurAlertScheduler {

    fun syncAllAlerts(
        context: Context,
        subscriptions: List<SubscriptionRecord>,
        warranties: List<WarrantyRecord>,
        reminders: List<ReminderRecord>,
        reminderOffsets: List<Long>,
        prefs: NotificationPreferences
    ) {
        val appContext = context.applicationContext
        AugurNotificationManager.ensureChannels(appContext)

        if (!prefs.alertsEnabled) {
            cancelAllScheduledAlerts(appContext)
            return
        }

        val effectiveOffsets = reminderOffsets.ifEmpty { listOf(30L, 7L, 3L, 1L) }.distinct().sortedDescending()
        val nowMillis = System.currentTimeMillis()
        val todayIso = DateUtils.todayIso()
        val planned = linkedMapOf<String, ScheduledAlert>()

        // 1. AutoPay Early Detection & Prevention + Subscription Renewal Alerts
        subscriptions
            .filter { it.status == "ACTIVE" || it.status == "CANCELLATION_PENDING" }
            .forEach { sub ->
                val daysLeft = DateUtils.daysUntil(sub.nextRenewalDate) ?: return@forEach
                if (daysLeft < 0) return@forEach
                val amountStr = DateUtils.formatCurrency(sub.price, sub.currency)
                val dateStr = DateUtils.formatDisplay(sub.nextRenewalDate)
                val hasAutopayRisk = sub.autopayStatus == "ENABLED" || sub.autopayStatus == "UNKNOWN"

                // High-priority early AutoPay prevention warnings BEFORE debit hits
                if (prefs.autopayAlertsEnabled && hasAutopayRisk) {
                    val autopayOffsets = buildSet {
                        add(prefs.autopayLeadDays.toLong())
                        if (prefs.autopayLeadDays > 1) add(1L)
                        add(0L)
                    }
                    autopayOffsets.forEach { lead ->
                        val triggerMillis = computeTriggerMillis(sub.nextRenewalDate, lead.toInt(), prefs.alertHour)
                            ?: return@forEach
                        val alertId = "autopay_${sub.id}_${sub.nextRenewalDate}_$lead"
                        val timingPhrase = when (lead) {
                            0L -> "renews today"
                            1L -> "renews tomorrow"
                            else -> "renews in $lead days"
                        }
                        val providerNote = if (sub.autopayProvider.isNotBlank()) " via ${sub.autopayProvider}" else ""
                        val title = if (sub.autopayStatus == "ENABLED") {
                            "Prevent AutoPay Debit: ${sub.name}"
                        } else {
                            "Check AutoPay Before Renewal: ${sub.name}"
                        }
                        val body = if (sub.autopayStatus == "ENABLED") {
                            "${sub.name} ($amountStr) $timingPhrase ($dateStr) with AutoPay enabled$providerNote. Pause or revoke the mandate now if you don't want to be charged."
                        } else {
                            "${sub.name} ($amountStr) $timingPhrase ($dateStr) and AutoPay status is unverified. Check your UPI/card mandates early to avoid surprise charges."
                        }
                        planned[alertId] = ScheduledAlert(
                            id = alertId,
                            category = "AUTOPAY",
                            title = title,
                            body = body,
                            triggerAtMillis = triggerMillis,
                            targetTab = 1,
                            highPriority = true
                        )
                    }
                }

                // General subscription renewal reminders (30d, 7d, 3d, 1d)
                if (prefs.subscriptionAlertsEnabled) {
                    effectiveOffsets.forEach { offset ->
                        val triggerMillis = computeTriggerMillis(sub.nextRenewalDate, offset.toInt(), prefs.alertHour)
                            ?: return@forEach
                        val alertId = "sub_${sub.id}_${sub.nextRenewalDate}_$offset"
                        val timingPhrase = if (offset <= 1L) "tomorrow" else "in $offset days"
                        planned[alertId] = ScheduledAlert(
                            id = alertId,
                            category = "SUBSCRIPTION",
                            title = "Subscription Renewal: ${sub.name}",
                            body = "${sub.name} ($amountStr) renews $timingPhrase on $dateStr. Review whether you still need this plan.",
                            triggerAtMillis = triggerMillis,
                            targetTab = 1,
                            highPriority = false
                        )
                    }
                }
            }

        // 2. Warranty Expiry Early Alerts
        if (prefs.warrantyAlertsEnabled) {
            warranties.forEach { w ->
                val daysLeft = DateUtils.daysUntil(w.expiryDate) ?: return@forEach
                if (daysLeft < 0) return@forEach
                val dateStr = DateUtils.formatDisplay(w.expiryDate)
                effectiveOffsets.forEach { offset ->
                    val triggerMillis = computeTriggerMillis(w.expiryDate, offset.toInt(), prefs.alertHour)
                        ?: return@forEach
                    val alertId = "warranty_${w.id}_${w.expiryDate}_$offset"
                    val timingPhrase = if (offset <= 1L) "tomorrow" else "in $offset days"
                    val sellerNote = if (w.seller.isNotBlank()) " (${w.seller})" else ""
                    planned[alertId] = ScheduledAlert(
                        id = alertId,
                        category = "WARRANTY",
                        title = "Warranty Expiring Soon: ${w.productName}",
                        body = "Your warranty for ${w.productName}$sellerNote expires $timingPhrase on $dateStr. Inspect the product and file any claim before coverage ends.",
                        triggerAtMillis = triggerMillis,
                        targetTab = 0,
                        highPriority = offset <= 3L
                    )
                }
            }
        }

        // 3. Agreements & Custom Reminders
        if (prefs.agreementAlertsEnabled) {
            reminders
                .filter { it.status == "SCHEDULED" || it.status == "SNOOZED" }
                .filter { it.targetType == "AGREEMENT" || it.targetType == "DOCUMENT" || it.targetType == "CUSTOM" }
                .forEach { rem ->
                    val daysLeft = DateUtils.daysUntil(rem.dueDate) ?: return@forEach
                    if (daysLeft < 0) return@forEach
                    val triggerMillis = computeTriggerMillis(rem.dueDate, rem.offsetDays.toInt(), prefs.alertHour)
                        ?: return@forEach
                    val alertId = "reminder_${rem.id}_${rem.dueDate}_${rem.offsetDays}"
                    val dateStr = DateUtils.formatDisplay(rem.dueDate)
                    planned[alertId] = ScheduledAlert(
                        id = alertId,
                        category = "REMINDER",
                        title = "Upcoming Reminder: ${rem.title}",
                        body = "Due on $dateStr (${rem.offsetDays}d advance alert). Tap to review details in Augur.",
                        triggerAtMillis = triggerMillis,
                        targetTab = 3,
                        highPriority = rem.offsetDays <= 3L
                    )
                }
        }

        // Cancel old alarms that are no longer in the planned set
        val previous = loadPersistedAlerts(appContext)
        val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
        previous.forEach { old ->
            if (old.id !in planned) {
                cancelAlarm(appContext, alarmManager, old.id)
            }
        }

        val futureToPersist = mutableListOf<ScheduledAlert>()
        val store = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val firedKeys = store.getStringSet(KEY_FIRED_KEYS, emptySet())?.toMutableSet() ?: mutableSetOf()
        var immediateCount = 0

        planned.values.forEach { alert ->
            if (alert.triggerAtMillis > nowMillis) {
                scheduleAlarm(appContext, alarmManager, alert)
                futureToPersist.add(alert)
            } else {
                // Alert's target morning already passed today or within the active early warning window!
                // Fire immediately once per day for imminent AutoPay / renewal / warranty deadlines (<= 24h past trigger)
                val ageHours = TimeUnit.MILLISECONDS.toHours(nowMillis - alert.triggerAtMillis)
                val todayKey = "${alert.id}_$todayIso"
                if (ageHours in 0..24 && todayKey !in firedKeys && immediateCount < 2) {
                    if (AugurNotificationManager.postAlertNotification(
                            context = appContext,
                            alertId = alert.id,
                            category = alert.category,
                            title = alert.title,
                            body = alert.body,
                            targetTab = alert.targetTab,
                            highPriority = alert.highPriority
                        )
                    ) {
                        firedKeys.add(todayKey)
                        immediateCount++
                    }
                }
            }
        }

        savePersistedAlerts(appContext, futureToPersist)
        // Trim fired keys to keep SharedPreferences small
        val trimmedFired = firedKeys.toList().takeLast(120).toSet()
        store.edit().putStringSet(KEY_FIRED_KEYS, trimmedFired).apply()
        Log.d(SCHED_TAG, "Synced ${futureToPersist.size} upcoming local notifications (fired $immediateCount immediate alerts).")
    }

    fun scheduleSnoozeOneDay(context: Context, alert: ScheduledAlert) {
        val appContext = context.applicationContext
        val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
        val snoozed = alert.copy(
            triggerAtMillis = System.currentTimeMillis() + TimeUnit.DAYS.toMillis(1)
        )
        scheduleAlarm(appContext, alarmManager, snoozed)
        val existing = loadPersistedAlerts(appContext).filterNot { it.id == snoozed.id } + snoozed
        savePersistedAlerts(appContext, existing)
    }

    fun reschedulePersistedAlertsAfterBoot(context: Context) {
        val appContext = context.applicationContext
        AugurNotificationManager.ensureChannels(appContext)
        val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val now = System.currentTimeMillis()
        val future = loadPersistedAlerts(appContext).filter { it.triggerAtMillis > now }
        future.forEach { scheduleAlarm(appContext, alarmManager, it) }
        savePersistedAlerts(appContext, future)
        Log.d(SCHED_TAG, "Restored ${future.size} scheduled notifications after device reboot.")
    }

    fun cancelAllScheduledAlerts(context: Context) {
        val appContext = context.applicationContext
        val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
        loadPersistedAlerts(appContext).forEach { alert ->
            cancelAlarm(appContext, alarmManager, alert.id)
        }
        appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_ALERTS_JSON)
            .apply()
    }

    private fun computeTriggerMillis(dueDateIso: String, offsetDays: Int, alertHour: Int): Long? {
        val dueDate = DateUtils.parseIso(dueDateIso) ?: return null
        val cal = Calendar.getInstance().apply {
            time = dueDate
            add(Calendar.DAY_OF_YEAR, -offsetDays)
            set(Calendar.HOUR_OF_DAY, alertHour)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    private fun scheduleAlarm(context: Context, alarmManager: AlarmManager?, alert: ScheduledAlert) {
        if (alarmManager == null) return
        val intent = Intent(context, AugurNotificationReceiver::class.java).apply {
            action = AugurNotificationManager.ACTION_FIRE_ALERT
            putExtra(AugurNotificationManager.EXTRA_ALERT_ID, alert.id)
            putExtra(AugurNotificationManager.EXTRA_ALERT_CATEGORY, alert.category)
            putExtra(AugurNotificationManager.EXTRA_ALERT_TITLE, alert.title)
            putExtra(AugurNotificationManager.EXTRA_ALERT_BODY, alert.body)
            putExtra(AugurNotificationManager.EXTRA_ALERT_TARGET_TAB, alert.targetTab)
            putExtra(AugurNotificationManager.EXTRA_ALERT_HIGH_PRIORITY, alert.highPriority)
        }
        val pi = PendingIntent.getBroadcast(
            context,
            alert.id.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        try {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, alert.triggerAtMillis, pi)
        } catch (e: Exception) {
            Log.w(SCHED_TAG, "Failed to schedule alert ${alert.id}", e)
        }
    }

    private fun cancelAlarm(context: Context, alarmManager: AlarmManager?, alertId: String) {
        if (alarmManager == null) return
        val intent = Intent(context, AugurNotificationReceiver::class.java).apply {
            action = AugurNotificationManager.ACTION_FIRE_ALERT
        }
        val pi = PendingIntent.getBroadcast(
            context,
            alertId.hashCode(),
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pi != null) {
            alarmManager.cancel(pi)
            pi.cancel()
        }
    }

    private fun savePersistedAlerts(context: Context, alerts: List<ScheduledAlert>) {
        val arr = JSONArray()
        alerts.forEach { a ->
            arr.put(
                JSONObject().apply {
                    put("id", a.id)
                    put("category", a.category)
                    put("title", a.title)
                    put("body", a.body)
                    put("triggerAtMillis", a.triggerAtMillis)
                    put("targetTab", a.targetTab)
                    put("highPriority", a.highPriority)
                }
            )
        }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_ALERTS_JSON, arr.toString())
            .apply()
    }

    private fun loadPersistedAlerts(context: Context): List<ScheduledAlert> {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_ALERTS_JSON, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    add(
                        ScheduledAlert(
                            id = obj.optString("id"),
                            category = obj.optString("category", "REMINDER"),
                            title = obj.optString("title"),
                            body = obj.optString("body"),
                            triggerAtMillis = obj.optLong("triggerAtMillis", 0L),
                            targetTab = obj.optInt("targetTab", 3),
                            highPriority = obj.optBoolean("highPriority", false)
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }
}

class AugurNotificationReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getStringExtra(AugurNotificationManager.EXTRA_ALERT_ID).orEmpty()
        val category = intent.getStringExtra(AugurNotificationManager.EXTRA_ALERT_CATEGORY) ?: "REMINDER"
        val title = intent.getStringExtra(AugurNotificationManager.EXTRA_ALERT_TITLE).orEmpty()
        val body = intent.getStringExtra(AugurNotificationManager.EXTRA_ALERT_BODY).orEmpty()
        val targetTab = intent.getIntExtra(AugurNotificationManager.EXTRA_ALERT_TARGET_TAB, 1)
        val highPriority = intent.getBooleanExtra(AugurNotificationManager.EXTRA_ALERT_HIGH_PRIORITY, false)

        if (id.isBlank() || title.isBlank()) return

        when (intent.action) {
            AugurNotificationManager.ACTION_FIRE_ALERT -> {
                AugurNotificationManager.postAlertNotification(
                    context = context,
                    alertId = id,
                    category = category,
                    title = title,
                    body = body,
                    targetTab = targetTab,
                    highPriority = highPriority
                )
            }
            AugurNotificationManager.ACTION_SNOOZE_ALERT -> {
                androidx.core.app.NotificationManagerCompat.from(context).cancel(id.hashCode())
                AugurAlertScheduler.scheduleSnoozeOneDay(
                    context = context,
                    alert = ScheduledAlert(
                        id = id,
                        category = category,
                        title = title,
                        body = body,
                        triggerAtMillis = System.currentTimeMillis(),
                        targetTab = targetTab,
                        highPriority = highPriority
                    )
                )
            }
        }
    }
}

class AugurBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
            AugurAlertScheduler.reschedulePersistedAlertsAfterBoot(context)
        }
    }
}
