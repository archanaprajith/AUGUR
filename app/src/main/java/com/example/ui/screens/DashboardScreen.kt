package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddCard
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.DocumentScanner
import androidx.compose.material.icons.outlined.Gavel
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.DateUtils
import com.example.data.ConcernLevel
import com.example.data.ExtractionStatus
import com.example.data.ReminderRecord
import com.example.data.SubscriptionRecord
import com.example.data.UserProfile
import com.example.data.VaultDocument
import com.example.data.WarrantyRecord
import com.example.ui.AiOperationState
import com.example.ui.components.AugurCard
import com.example.ui.components.ConcernBadge
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ScanningPulseBanner
import com.example.ui.components.StatusPill
import com.example.ui.components.WarrantyCountdownRing
import com.example.ui.theme.LocalAugurColors
import com.example.ui.theme.TabularNumberLarge
import com.example.ui.theme.TabularNumberMedium
import com.example.ui.theme.TabularNumberSmall

@Composable
fun DashboardScreen(
    profile: UserProfile?,
    documents: List<VaultDocument>,
    warranties: List<WarrantyRecord>,
    subscriptions: List<SubscriptionRecord>,
    reminders: List<ReminderRecord>,
    aiOpState: AiOperationState,
    hasNotificationPermission: Boolean,
    autopayLeadDays: Int,
    onRequestNotificationPermission: () -> Unit,
    onOpenScanDialog: (autoAgreement: Boolean) -> Unit,
    onOpenDocument: (String) -> Unit,
    onNavigateToTrackers: (tabIndex: Int) -> Unit,
    onNavigateToAssistant: () -> Unit,
    onNavigateToProfile: () -> Unit,
    modifier: Modifier = Modifier
) {
    val augurColors = LocalAugurColors.current
    val currency = profile?.currency ?: "INR"

    val activeSubs = subscriptions.filter { it.status == "ACTIVE" || it.status == "CANCELLATION_PENDING" }
    val monthlySpend = activeSubs.sumOf { DateUtils.monthlyNormalized(it.price, it.frequency) }
    val pendingReviewDocs = documents.filter { it.extractionStatus == ExtractionStatus.PENDING_REVIEW.name }
    val highConcernDocs = documents.filter {
        val lvl = ConcernLevel.fromRaw(it.overallConcernLevel)
        lvl == ConcernLevel.HIGH || lvl == ConcernLevel.PROFESSIONAL_REVIEW
    }
    val expiringWarranties = warranties.filter { w ->
        val d = DateUtils.daysUntil(w.expiryDate)
        d != null && d in 0..90
    }
    val autopayWindowDays = maxOf(7, autopayLeadDays)
    val imminentAutopaySubs = activeSubs.filter { s ->
        val d = DateUtils.daysUntil(s.nextRenewalDate)
        d != null && d in 0..autopayWindowDays && s.autopayStatus != "DISABLED"
    }
    val upcomingRenewals = activeSubs.filter { s ->
        val d = DateUtils.daysUntil(s.nextRenewalDate)
        d != null && d in 0..30
    }
    val activeReminders = reminders.filter { it.status == "SCHEDULED" || it.status == "SNOOZED" }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Theme-Aware Hero Header (Soft Frosted Indigo in Light Mode, Midnight Indigo in Dark Mode)
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                border = BorderStroke(1.dp, augurColors.cardBorder),
                color = MaterialTheme.colorScheme.surface
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                colors = listOf(augurColors.headerStart, augurColors.headerEnd)
                            )
                        )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Welcome back, ${profile?.displayName?.substringBefore(" ") ?: "Protected"}",
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = augurColors.heroOnSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "See what's coming. Know before you sign.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = augurColors.heroOnSurfaceSecondary
                                )
                            }
                            IconButton(
                                onClick = onNavigateToProfile,
                                modifier = Modifier.testTag("dashboard_profile_button")
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = augurColors.heroActionSurface,
                                    border = BorderStroke(1.dp, augurColors.cardBorder),
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Outlined.Shield,
                                            contentDescription = "Profile & Settings",
                                            tint = augurColors.heroAccentIcon
                                        )
                                    }
                                }
                            }
                        }

                        // 3 Key Summary Counters
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            HeaderStatTile(
                                label = "Vault Docs",
                                value = documents.size.toString(),
                                modifier = Modifier.weight(1f)
                            )
                            HeaderStatTile(
                                label = "Monthly Subs",
                                value = DateUtils.formatCurrency(monthlySpend, currency),
                                modifier = Modifier.weight(1.3f)
                            )
                            HeaderStatTile(
                                label = "Reminders",
                                value = activeReminders.size.toString(),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }

        // Live AI Processing Progress
        if (aiOpState.active) {
            item {
                ScanningPulseBanner(stageLabel = aiOpState.stageLabel)
            }
        }

        // Quick Action Strip
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Quick Actions",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    QuickActionChip(
                        icon = Icons.Outlined.DocumentScanner,
                        label = "Scan Doc",
                        accent = MaterialTheme.colorScheme.primary,
                        tag = "quick_scan_doc",
                        onClick = { onOpenScanDialog(false) }
                    )
                    QuickActionChip(
                        icon = Icons.Outlined.Gavel,
                        label = "Analyse Agreement",
                        accent = augurColors.riskModerate,
                        tag = "quick_analyse_agreement",
                        onClick = { onOpenScanDialog(true) }
                    )
                    QuickActionChip(
                        icon = Icons.Outlined.AddCard,
                        label = "Subscriptions",
                        accent = augurColors.safe,
                        tag = "quick_add_subscription",
                        onClick = { onNavigateToTrackers(1) }
                    )
                    QuickActionChip(
                        icon = Icons.Outlined.VerifiedUser,
                        label = "Warranties",
                        accent = MaterialTheme.colorScheme.tertiary,
                        tag = "quick_check_warranty",
                        onClick = { onNavigateToTrackers(0) }
                    )
                    QuickActionChip(
                        icon = Icons.Outlined.AutoAwesome,
                        label = "Ask Augur",
                        accent = augurColors.safe,
                        tag = "quick_ask_augur",
                        onClick = onNavigateToAssistant
                    )
                }
            }
        }

        // Notification Permission Prompt Banner (Android 13+ early alert activation)
        if (!hasNotificationPermission) {
            item {
                AugurCard(
                    containerColor = augurColors.riskModerateContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("enable_notifications_banner")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.NotificationsActive,
                                contentDescription = null,
                                tint = augurColors.riskModerate
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Turn on early AutoPay & renewal alerts",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = augurColors.riskModerate
                                )
                                Text(
                                    text = "Get notified before AutoPay debits, subscriptions renew, or product warranties expire.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = augurColors.riskModerate
                                )
                            }
                        }
                        Button(
                            onClick = onRequestNotificationPermission,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("dashboard_enable_alerts_button")
                        ) {
                            Text("Enable Early Notifications")
                        }
                    }
                }
            }
        }

        // Imminent AutoPay Prevention Watch
        if (imminentAutopaySubs.isNotEmpty()) {
            item {
                SectionHeader(
                    title = "AutoPay Prevention Watch",
                    actionLabel = "Manage",
                    onAction = { onNavigateToTrackers(1) }
                )
                Spacer(modifier = Modifier.height(8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    imminentAutopaySubs.take(3).forEach { sub ->
                        val days = DateUtils.daysUntil(sub.nextRenewalDate) ?: 0
                        val urgent = days <= autopayLeadDays
                        AugurCard(
                            onClick = { onNavigateToTrackers(1) },
                            containerColor = if (urgent) augurColors.riskHighContainer else augurColors.riskModerateContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("autopay_watch_card_${sub.id}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.WarningAmber,
                                    contentDescription = null,
                                    tint = if (urgent) augurColors.riskHigh else augurColors.riskModerate
                                )
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = "${sub.name} · ${DateUtils.formatCurrency(sub.price, sub.currency)}",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (urgent) augurColors.riskHigh else augurColors.riskModerate
                                    )
                                    val providerInfo = if (sub.autopayProvider.isNotBlank()) " via ${sub.autopayProvider}" else ""
                                    val statusHint = if (sub.autopayStatus == "ENABLED") {
                                        "AutoPay enabled$providerInfo — pause or revoke before debit"
                                    } else {
                                        "AutoPay status unverified — verify mandate before renewal"
                                    }
                                    Text(
                                        text = statusHint,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (urgent) augurColors.riskHigh else augurColors.riskModerate
                                    )
                                }
                                StatusPill(
                                    text = if (days == 0) "Today" else "${days}d left",
                                    contentColor = MaterialTheme.colorScheme.onSurface,
                                    containerColor = MaterialTheme.colorScheme.surface
                                )
                            }
                        }
                    }
                }
            }
        }

        // Pending Review Banner (Mandatory User Review Principle)
        if (pendingReviewDocs.isNotEmpty()) {
            item {
                AugurCard(
                    onClick = { onOpenDocument(pendingReviewDocs.first().id) },
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("pending_review_banner")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Description,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${pendingReviewDocs.size} extraction(s) awaiting your review",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                text = "Verify extracted fields before reminders or warranties are activated.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                            )
                        }
                        Text(
                            text = "Review",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }

        // Risk & Concern Alerts
        if (highConcernDocs.isNotEmpty()) {
            item {
                SectionHeader(title = "Agreement Concerns to Review", actionLabel = null, onAction = null)
                Spacer(modifier = Modifier.height(8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    highConcernDocs.take(3).forEach { doc ->
                        AugurCard(
                            onClick = { onOpenDocument(doc.id) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.WarningAmber,
                                    contentDescription = null,
                                    tint = augurColors.riskHigh
                                )
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        text = doc.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    ConcernBadge(level = ConcernLevel.fromRaw(doc.overallConcernLevel))
                                }
                                Text(
                                    text = "${doc.clauses.size} clauses",
                                    style = TabularNumberSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }

        // Upcoming Renewals
        item {
            SectionHeader(
                title = "Upcoming Renewals",
                actionLabel = "All Subs",
                onAction = { onNavigateToTrackers(1) }
            )
            Spacer(modifier = Modifier.height(8.dp))
            if (upcomingRenewals.isEmpty()) {
                AugurCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.NotificationsActive,
                            contentDescription = null,
                            tint = augurColors.safe
                        )
                        Text(
                            text = if (activeSubs.isEmpty()) {
                                "No subscriptions tracked yet. Add your OTT, cloud, or software renewals to stop surprise AutoPay debits."
                            } else {
                                "No renewals due in the next 30 days. You're all clear."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    upcomingRenewals.take(3).forEach { sub ->
                        val days = DateUtils.daysUntil(sub.nextRenewalDate)
                        AugurCard(
                            onClick = { onNavigateToTrackers(1) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(text = sub.name, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        text = "Renews ${DateUtils.formatDisplay(sub.nextRenewalDate)} · AutoPay: ${sub.autopayStatus}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = DateUtils.formatCurrency(sub.price, sub.currency),
                                        style = TabularNumberMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    if (days != null) {
                                        StatusPill(
                                            text = if (days == 0) "Today" else "In ${days}d",
                                            contentColor = if (days <= 3) augurColors.riskHigh else augurColors.riskModerate,
                                            containerColor = if (days <= 3) augurColors.riskHighContainer else augurColors.riskModerateContainer
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Expiring Warranties
        if (expiringWarranties.isNotEmpty()) {
            item {
                SectionHeader(
                    title = "Expiring Warranties",
                    actionLabel = "All",
                    onAction = { onNavigateToTrackers(0) }
                )
                Spacer(modifier = Modifier.height(8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    expiringWarranties.take(3).forEach { w ->
                        val days = DateUtils.daysUntil(w.expiryDate)
                        AugurCard(
                            onClick = { onNavigateToTrackers(0) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                WarrantyCountdownRing(
                                    daysRemaining = days,
                                    totalDays = (w.durationMonths * 30).toInt().coerceAtLeast(30),
                                    size = 54.dp
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(text = w.productName, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        text = "Expires ${DateUtils.formatDisplay(w.expiryDate)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Empty State Onboarding Helper for brand-new vaults
        if (documents.isEmpty() && warranties.isEmpty() && subscriptions.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Outlined.DocumentScanner,
                    title = "Your protection vault is ready",
                    subtitle = "Scan or paste your first rental agreement, laptop warranty, or invoice. Augur will extract dates, flag concerning clauses, and set up reminders.",
                    action = {
                        Button(
                            onClick = { onOpenScanDialog(false) },
                            modifier = Modifier.testTag("empty_dashboard_scan_button"),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Outlined.DocumentScanner, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Scan or Add First Document")
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun HeaderStatTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    val augurColors = LocalAugurColors.current
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = augurColors.heroTileSurface,
        border = BorderStroke(1.dp, augurColors.cardBorder.copy(alpha = 0.65f))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = value,
                style = TabularNumberLarge,
                color = augurColors.heroOnSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = augurColors.heroOnSurfaceSecondary,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun QuickActionChip(
    icon: ImageVector,
    label: String,
    accent: Color,
    tag: String,
    onClick: () -> Unit
) {
    AugurCard(
        onClick = onClick,
        modifier = Modifier.testTag(tag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun SectionHeader(
    title: String,
    actionLabel: String?,
    onAction: (() -> Unit)?
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground
        )
        if (actionLabel != null && onAction != null) {
            TextButton(onClick = onAction) {
                Text(actionLabel)
            }
        }
    }
}
