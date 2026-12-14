package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.BrightnessAuto
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.NotificationPreferences
import com.example.core.PdfReportExporter
import com.example.core.ThemeMode
import com.example.data.PurchaseRecord
import com.example.data.SubscriptionRecord
import com.example.data.UserProfile
import com.example.data.VaultDocument
import com.example.data.WarrantyRecord
import com.example.ui.components.AugurCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.LocalAugurColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileSettingsScreen(
    email: String,
    profile: UserProfile?,
    currentThemeMode: ThemeMode,
    notificationPreferences: NotificationPreferences,
    hasNotificationPermission: Boolean,
    documents: List<VaultDocument>,
    warranties: List<WarrantyRecord>,
    subscriptions: List<SubscriptionRecord>,
    purchases: List<PurchaseRecord>,
    onBack: () -> Unit,
    onToggleAiConsent: (Boolean) -> Unit,
    onChangeTheme: (ThemeMode) -> Unit,
    onChangeCurrency: (String) -> Unit,
    onChangeReminderOffsets: (List<Long>) -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onUpdateNotificationPrefs: (NotificationPreferences) -> Unit,
    onSendTestNotification: () -> Unit,
    onSignOut: () -> Unit,
    onDeleteAllData: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val currentCurrency = profile?.currency ?: "INR"
    val currentOffsets = profile?.reminderOffsets ?: listOf(30L, 7L, 3L, 1L)
    val aiEnabled = profile?.aiConsentAccepted ?: false

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("Profile & Settings") },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    titleContentColor = MaterialTheme.colorScheme.onSurface,
                    navigationIconContentColor = MaterialTheme.colorScheme.onSurface
                ),
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("profile_back_button")) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                AugurCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Shield,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Column {
                            Text(
                                text = profile?.displayName?.ifBlank { "Augur User" } ?: "Augur User",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = email.ifBlank { "Signed in with Google" },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Settings — Appearance (System default / Light / Dark) + Currency
            item {
                AugurCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "Appearance",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Applies instantly across the app and syncs with your account.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            ThemeMode.entries.forEach { mode ->
                                val icon = when (mode) {
                                    ThemeMode.SYSTEM -> Icons.Outlined.BrightnessAuto
                                    ThemeMode.LIGHT -> Icons.Outlined.LightMode
                                    ThemeMode.DARK -> Icons.Outlined.DarkMode
                                }
                                ThemeOptionRow(
                                    mode = mode,
                                    icon = icon,
                                    selected = currentThemeMode == mode,
                                    onSelect = { onChangeTheme(mode) }
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Currency",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("INR", "USD", "EUR", "GBP").forEach { cur ->
                                FilterChip(
                                    selected = currentCurrency == cur,
                                    onClick = { onChangeCurrency(cur) },
                                    label = { Text(cur) }
                                )
                            }
                        }
                    }
                }
            }

            // Early Notifications & AutoPay Protection
            item {
                val augurColors = LocalAugurColors.current
                AugurCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Early Notifications & AutoPay Alerts",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Proactive device notifications before charges or expiries hit.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            StatusPill(
                                text = if (hasNotificationPermission && notificationPreferences.alertsEnabled) "Active" else "Off",
                                contentColor = if (hasNotificationPermission && notificationPreferences.alertsEnabled) augurColors.safe else augurColors.riskModerate,
                                containerColor = if (hasNotificationPermission && notificationPreferences.alertsEnabled) augurColors.safeContainer else augurColors.riskModerateContainer
                            )
                        }

                        if (!hasNotificationPermission) {
                            Button(
                                onClick = onRequestNotificationPermission,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("settings_allow_notifications_button"),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Outlined.NotificationsActive, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Allow Device Notifications")
                            }
                        }

                        AlertToggleRow(
                            title = "AutoPay Debit Prevention",
                            subtitle = "High-priority alerts before UPI/card mandates debit so you can pause or revoke in time.",
                            checked = notificationPreferences.autopayAlertsEnabled,
                            tag = "toggle_autopay_alerts",
                            onCheckedChange = {
                                onUpdateNotificationPrefs(notificationPreferences.copy(autopayAlertsEnabled = it))
                            }
                        )
                        AlertToggleRow(
                            title = "Subscription Renewals",
                            subtitle = "Advance reminders before recurring OTT, cloud, and software plans renew.",
                            checked = notificationPreferences.subscriptionAlertsEnabled,
                            tag = "toggle_subscription_alerts",
                            onCheckedChange = {
                                onUpdateNotificationPrefs(notificationPreferences.copy(subscriptionAlertsEnabled = it))
                            }
                        )
                        AlertToggleRow(
                            title = "Warranty Expiry Alerts",
                            subtitle = "Early notices before product warranties lapse so you can inspect and file claims.",
                            checked = notificationPreferences.warrantyAlertsEnabled,
                            tag = "toggle_warranty_alerts",
                            onCheckedChange = {
                                onUpdateNotificationPrefs(notificationPreferences.copy(warrantyAlertsEnabled = it))
                            }
                        )
                        AlertToggleRow(
                            title = "Agreements & Custom Reminders",
                            subtitle = "Lease end dates, lock-in notice windows, and custom reminders.",
                            checked = notificationPreferences.agreementAlertsEnabled,
                            tag = "toggle_agreement_alerts",
                            onCheckedChange = {
                                onUpdateNotificationPrefs(notificationPreferences.copy(agreementAlertsEnabled = it))
                            }
                        )

                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "AutoPay Early Warning (Days Before Debit)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(1, 3, 5, 7).forEach { days ->
                                FilterChip(
                                    selected = notificationPreferences.autopayLeadDays == days,
                                    onClick = {
                                        onUpdateNotificationPrefs(notificationPreferences.copy(autopayLeadDays = days))
                                    },
                                    label = { Text("${days}d early") },
                                    modifier = Modifier.testTag("autopay_lead_$days")
                                )
                            }
                        }

                        Text(
                            text = "Default Reminder Schedule (Days Before)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(30L, 14L, 7L, 3L, 1L).forEach { day ->
                                val selected = day in currentOffsets
                                FilterChip(
                                    selected = selected,
                                    onClick = {
                                        val next = if (selected) {
                                            currentOffsets.filterNot { it == day }.ifEmpty { listOf(7L) }
                                        } else {
                                            (currentOffsets + day).distinct().sortedDescending()
                                        }
                                        onChangeReminderOffsets(next)
                                    },
                                    label = { Text("${day}d") }
                                )
                            }
                        }

                        OutlinedButton(
                            onClick = onSendTestNotification,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("send_test_notification_button"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Outlined.NotificationsActive, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Send Test AutoPay Alert")
                        }
                    }
                }
            }

            // AI Consent & DPDP Controls
            item {
                AugurCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = "AI Disclosure & DPDP Controls",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "AI Document Analysis",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Send uploaded documents to Gemini via Firebase AI Logic for extraction & clause checks.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = aiEnabled,
                                onCheckedChange = onToggleAiConsent,
                                modifier = Modifier.testTag("ai_consent_switch")
                            )
                        }

                        OutlinedButton(
                            onClick = {
                                PdfReportExporter.exportUserDataJsonAndShare(
                                    context = context,
                                    profile = profile,
                                    documents = documents,
                                    warranties = warranties,
                                    subscriptions = subscriptions,
                                    purchases = purchases
                                ).onFailure { onShowMessage("Export failed: ${it.localizedMessage}") }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("export_data_button"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Outlined.Download, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Export All My Data (JSON)")
                        }
                    }
                }
            }

            // Product Principles Card
            item {
                AugurCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Augur Protection Principles",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text("• Never invents missing terms; uncertain fields are always flagged.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("• Findings are preliminary AI assessments, never legal advice.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("• Suspicious indicators never label any person or business fraudulent.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("• Tracks AutoPay & cancellations as recorded by you; no unauthorized mandate access.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            // Sign Out & Hard Erase
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = onSignOut,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("sign_out_button"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Outlined.Logout, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Sign Out")
                    }

                    Button(
                        onClick = { showDeleteConfirm = true },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer,
                            contentColor = MaterialTheme.colorScheme.onErrorContainer
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("delete_account_data_button"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Outlined.DeleteForever, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Erase All Vault Data")
                    }
                }
            }
        }
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Permanently Erase All Vault Data?") },
            text = {
                Text("This permanently deletes all your documents, agreement reports, warranties, subscriptions, purchases, reminders, and chat history from the cloud. This cannot be undone.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        onDeleteAllData()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Erase Permanently")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun ThemeOptionRow(
    mode: ThemeMode,
    icon: ImageVector,
    selected: Boolean,
    onSelect: () -> Unit
) {
    val augurColors = LocalAugurColors.current
    Surface(
        onClick = onSelect,
        shape = RoundedCornerShape(14.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) MaterialTheme.colorScheme.primary else augurColors.cardBorder
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("theme_option_${mode.storageKey}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(22.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = mode.label,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = mode.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (selected) {
                Icon(
                    imageVector = Icons.Outlined.CheckCircle,
                    contentDescription = "Selected",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun AlertToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    tag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(tag)
        )
    }
}
