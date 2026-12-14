package com.example.core

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.augurNotificationDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "augur_notification_prefs"
)

data class NotificationPreferences(
    val alertsEnabled: Boolean = true,
    val autopayAlertsEnabled: Boolean = true,
    val subscriptionAlertsEnabled: Boolean = true,
    val warrantyAlertsEnabled: Boolean = true,
    val agreementAlertsEnabled: Boolean = true,
    val autopayLeadDays: Int = 3,
    val alertHour: Int = 9
)

class NotificationPreferencesRepository(private val context: Context) {

    private val keyAlertsEnabled = booleanPreferencesKey("alerts_enabled")
    private val keyAutopayEnabled = booleanPreferencesKey("autopay_alerts_enabled")
    private val keySubscriptionEnabled = booleanPreferencesKey("subscription_alerts_enabled")
    private val keyWarrantyEnabled = booleanPreferencesKey("warranty_alerts_enabled")
    private val keyAgreementEnabled = booleanPreferencesKey("agreement_alerts_enabled")
    private val keyAutopayLeadDays = intPreferencesKey("autopay_lead_days")
    private val keyAlertHour = intPreferencesKey("alert_hour")

    val preferencesFlow: Flow<NotificationPreferences> = context.augurNotificationDataStore.data.map { prefs ->
        NotificationPreferences(
            alertsEnabled = prefs[keyAlertsEnabled] ?: true,
            autopayAlertsEnabled = prefs[keyAutopayEnabled] ?: true,
            subscriptionAlertsEnabled = prefs[keySubscriptionEnabled] ?: true,
            warrantyAlertsEnabled = prefs[keyWarrantyEnabled] ?: true,
            agreementAlertsEnabled = prefs[keyAgreementEnabled] ?: true,
            autopayLeadDays = (prefs[keyAutopayLeadDays] ?: 3).coerceIn(1, 14),
            alertHour = (prefs[keyAlertHour] ?: 9).coerceIn(6, 21)
        )
    }

    suspend fun setAlertsEnabled(enabled: Boolean) {
        context.augurNotificationDataStore.edit { it[keyAlertsEnabled] = enabled }
    }

    suspend fun setAutopayAlertsEnabled(enabled: Boolean) {
        context.augurNotificationDataStore.edit { it[keyAutopayEnabled] = enabled }
    }

    suspend fun setSubscriptionAlertsEnabled(enabled: Boolean) {
        context.augurNotificationDataStore.edit { it[keySubscriptionEnabled] = enabled }
    }

    suspend fun setWarrantyAlertsEnabled(enabled: Boolean) {
        context.augurNotificationDataStore.edit { it[keyWarrantyEnabled] = enabled }
    }

    suspend fun setAgreementAlertsEnabled(enabled: Boolean) {
        context.augurNotificationDataStore.edit { it[keyAgreementEnabled] = enabled }
    }

    suspend fun setAutopayLeadDays(days: Int) {
        context.augurNotificationDataStore.edit { it[keyAutopayLeadDays] = days.coerceIn(1, 14) }
    }
}
