package com.example.ui.screens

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Autorenew
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Snooze
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.DateUtils
import com.example.data.PurchaseRecord
import com.example.data.ReminderRecord
import com.example.data.SubscriptionRecord
import com.example.data.WarrantyRecord
import com.example.ui.components.AugurCard
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.SpendCategoryBarChart
import com.example.ui.components.StatusPill
import com.example.ui.components.WarrantyCountdownRing
import com.example.ui.theme.LocalAugurColors
import com.example.ui.theme.TabularNumberLarge
import com.example.ui.theme.TabularNumberMedium
import com.example.ui.theme.TabularNumberSmall

@Composable
fun TrackersScreen(
    initialTab: Int,
    currency: String,
    warranties: List<WarrantyRecord>,
    subscriptions: List<SubscriptionRecord>,
    purchases: List<PurchaseRecord>,
    reminders: List<ReminderRecord>,
    alertsEnabled: Boolean,
    autopayLeadDays: Int,
    onAddWarranty: (String, String, String, Long, Double, List<String>, List<String>, List<String>) -> Unit,
    onDeleteWarranty: (String) -> Unit,
    onAddSubscription: (String, String, Double, String, String, String, String, String) -> Unit,
    onUpdateSubscriptionAutopay: (String, String, String, String, String) -> Unit,
    onDeleteSubscription: (String) -> Unit,
    onAddPurchase: (String, String, String, Double, String) -> Unit,
    onDeletePurchase: (String) -> Unit,
    onAddCustomReminder: (String, String, Long) -> Unit,
    onSnoozeReminder: (ReminderRecord, Int) -> Unit,
    onCompleteReminder: (String) -> Unit,
    onDeleteReminder: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedTab by remember(initialTab) { mutableIntStateOf(initialTab.coerceIn(0, 3)) }
    var showAddDialog by remember { mutableStateOf(false) }
    var editingAutopaySub by remember { mutableStateOf<SubscriptionRecord?>(null) }

    val tabs = listOf(
        "Warranties (${warranties.size})",
        "Subscriptions (${subscriptions.size})",
        "Purchases (${purchases.size})",
        "Reminders (${reminders.count { it.status != "COMPLETED" }})"
    )

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Trackers & Alerts",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
            OutlinedButton(
                onClick = { showAddDialog = true },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.testTag("trackers_add_button")
            ) {
                Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Add")
            }
        }

        ScrollableTabRow(selectedTabIndex = selectedTab, edgePadding = 16.dp) {
            tabs.forEachIndexed { idx, label ->
                Tab(
                    selected = selectedTab == idx,
                    onClick = { selectedTab = idx },
                    text = { Text(label) }
                )
            }
        }

        when (selectedTab) {
            0 -> WarrantiesTab(
                warranties = warranties,
                alertsEnabled = alertsEnabled,
                onDelete = onDeleteWarranty,
                onAddClick = { showAddDialog = true }
            )
            1 -> SubscriptionsTab(
                currency = currency,
                subscriptions = subscriptions,
                alertsEnabled = alertsEnabled,
                autopayLeadDays = autopayLeadDays,
                onManageAutopay = { editingAutopaySub = it },
                onDelete = onDeleteSubscription,
                onAddClick = { showAddDialog = true }
            )
            2 -> PurchasesTab(currency = currency, purchases = purchases, onDelete = onDeletePurchase, onAddClick = { showAddDialog = true })
            3 -> RemindersTab(
                reminders = reminders,
                onSnooze = onSnoozeReminder,
                onComplete = onCompleteReminder,
                onDelete = onDeleteReminder,
                onAddClick = { showAddDialog = true }
            )
        }
    }

    if (showAddDialog) {
        when (selectedTab) {
            0 -> AddWarrantyDialog(onDismiss = { showAddDialog = false }, onSave = onAddWarranty)
            1 -> AddSubscriptionDialog(onDismiss = { showAddDialog = false }, onSave = onAddSubscription)
            2 -> AddPurchaseDialog(onDismiss = { showAddDialog = false }, onSave = onAddPurchase)
            3 -> AddReminderDialog(onDismiss = { showAddDialog = false }, onSave = onAddCustomReminder)
        }
    }

    editingAutopaySub?.let { sub ->
        AutoPayManagerDialog(
            subscription = sub,
            onDismiss = { editingAutopaySub = null },
            onSave = { status, autopayStatus, provider, note ->
                onUpdateSubscriptionAutopay(sub.id, status, autopayStatus, provider, note)
                editingAutopaySub = null
            }
        )
    }
}

@Composable
private fun WarrantiesTab(
    warranties: List<WarrantyRecord>,
    alertsEnabled: Boolean,
    onDelete: (String) -> Unit,
    onAddClick: () -> Unit
) {
    val augurColors = LocalAugurColors.current
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (warranties.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Outlined.VerifiedUser,
                    title = "No warranties tracked yet",
                    subtitle = "Add a product warranty manually or confirm a scanned warranty card. Expiry is computed strictly from verified purchase date + duration.",
                    action = { Button(onClick = onAddClick) { Text("Add Warranty") } }
                )
            }
        } else {
            items(warranties, key = { it.id }) { w ->
                val daysLeft = DateUtils.daysUntil(w.expiryDate)
                AugurCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            WarrantyCountdownRing(
                                daysRemaining = daysLeft,
                                totalDays = (w.durationMonths * 30).toInt().coerceAtLeast(30)
                            )
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(text = w.productName, style = MaterialTheme.typography.titleMedium)
                                if (w.seller.isNotBlank()) {
                                    Text(
                                        text = "Seller: ${w.seller}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = "Purchased ${DateUtils.formatDisplay(w.purchaseDate)} · ${w.durationMonths} mo",
                                    style = TabularNumberSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "Expires: ${DateUtils.formatDisplay(w.expiryDate)}",
                                    style = TabularNumberSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if ((daysLeft ?: 999) <= 30) augurColors.riskHigh else augurColors.safe
                                )
                            }
                            IconButton(onClick = { onDelete(w.id) }) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete warranty")
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            StatusPill(
                                text = "Source: ${w.sourceLabel.replace('_', ' ')}",
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                containerColor = MaterialTheme.colorScheme.primaryContainer
                            )
                            if (w.verified) {
                                StatusPill(
                                    text = "Verified Expiry",
                                    contentColor = augurColors.safe,
                                    containerColor = augurColors.safeContainer
                                )
                            }
                            if (alertsEnabled && (daysLeft ?: -1) >= 0) {
                                StatusPill(
                                    text = "Alert Armed",
                                    contentColor = augurColors.safe,
                                    containerColor = augurColors.safeContainer
                                )
                            }
                        }

                        if (w.coveredItems.isNotEmpty()) {
                            Text(
                                text = "Covered: ${w.coveredItems.joinToString(", ")}",
                                style = MaterialTheme.typography.bodySmall,
                                color = augurColors.safe
                            )
                        }
                        if (w.excludedItems.isNotEmpty()) {
                            Text(
                                text = "Excluded: ${w.excludedItems.joinToString(", ")}",
                                style = MaterialTheme.typography.bodySmall,
                                color = augurColors.riskModerate
                            )
                        }
                        if (w.claimSteps.isNotEmpty()) {
                            Text(
                                text = "Claim steps: ${w.claimSteps.joinToString(" -> ")}",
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

@Composable
private fun SubscriptionsTab(
    currency: String,
    subscriptions: List<SubscriptionRecord>,
    alertsEnabled: Boolean,
    autopayLeadDays: Int,
    onManageAutopay: (SubscriptionRecord) -> Unit,
    onDelete: (String) -> Unit,
    onAddClick: () -> Unit
) {
    val augurColors = LocalAugurColors.current
    val active = subscriptions.filter { it.status == "ACTIVE" }
    val monthly = active.sumOf { DateUtils.monthlyNormalized(it.price, it.frequency) }
    val yearly = active.sumOf { DateUtils.yearlyNormalized(it.price, it.frequency) }
    val byCategory = active.groupBy { it.category.ifBlank { "General" } }
        .map { (cat, list) -> cat to list.sumOf { DateUtils.monthlyNormalized(it.price, it.frequency) } }
        .sortedByDescending { it.second }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (subscriptions.isNotEmpty()) {
            item {
                AugurCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column {
                                Text("Monthly Spend", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(DateUtils.formatCurrency(monthly, currency), style = TabularNumberLarge, color = MaterialTheme.colorScheme.primary)
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text("Yearly Run-Rate", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(DateUtils.formatCurrency(yearly, currency), style = TabularNumberLarge, color = MaterialTheme.colorScheme.onSurface)
                            }
                        }
                        if (byCategory.isNotEmpty()) {
                            SpendCategoryBarChart(items = byCategory, currency = currency)
                        }
                    }
                }
            }
        }

        if (subscriptions.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Outlined.Autorenew,
                    title = "No subscriptions tracked",
                    subtitle = "Log OTT, cloud, gym, or software plans to track monthly/yearly spend, renewal dates, and AutoPay mandate status.",
                    action = { Button(onClick = onAddClick) { Text("Add Subscription") } }
                )
            }
        } else {
            items(subscriptions, key = { it.id }) { sub ->
                val autopayEnabled = sub.autopayStatus == "ENABLED"
                AugurCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(text = sub.name, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = "${sub.category} · Renews ${DateUtils.formatDisplay(sub.nextRenewalDate)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = DateUtils.formatCurrency(sub.price, sub.currency),
                                    style = TabularNumberMedium
                                )
                                Text(
                                    text = sub.frequency.lowercase().replaceFirstChar { it.uppercase() },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            StatusPill(
                                text = sub.status.replace('_', ' '),
                                contentColor = if (sub.status == "ACTIVE") augurColors.safe else MaterialTheme.colorScheme.onSurfaceVariant,
                                containerColor = if (sub.status == "ACTIVE") augurColors.safeContainer else MaterialTheme.colorScheme.surfaceVariant
                            )
                            StatusPill(
                                text = "AutoPay: ${sub.autopayStatus}",
                                contentColor = if (autopayEnabled) augurColors.riskModerate else augurColors.safe,
                                containerColor = if (autopayEnabled) augurColors.riskModerateContainer else augurColors.safeContainer
                            )
                        }

                        if (alertsEnabled && (sub.status == "ACTIVE" || sub.status == "CANCELLATION_PENDING")) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.NotificationsActive,
                                    contentDescription = null,
                                    tint = if (sub.autopayStatus != "DISABLED") augurColors.riskModerate else augurColors.safe,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = if (sub.autopayStatus != "DISABLED") {
                                        "Early AutoPay prevention alert armed (${autopayLeadDays}d & 1d before renewal)"
                                    } else {
                                        "Renewal reminder alerts armed"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        if (sub.revocationNote.isNotBlank()) {
                            Text(
                                text = "Recorded note: ${sub.revocationNote}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedButton(
                                onClick = { onManageAutopay(sub) },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.testTag("manage_autopay_${sub.id}")
                            ) {
                                Text("Manage AutoPay / Status")
                            }
                            IconButton(onClick = { onDelete(sub.id) }) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete subscription")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PurchasesTab(
    currency: String,
    purchases: List<PurchaseRecord>,
    onDelete: (String) -> Unit,
    onAddClick: () -> Unit
) {
    val total = purchases.sumOf { it.amount }
    val byCat = purchases.groupBy { it.category.ifBlank { "General" } }
        .map { (cat, list) -> cat to list.sumOf { it.amount } }
        .sortedByDescending { it.second }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (purchases.isNotEmpty()) {
            item {
                AugurCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("Recorded Purchase Total", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(DateUtils.formatCurrency(total, currency), style = TabularNumberLarge, color = MaterialTheme.colorScheme.primary)
                        SpendCategoryBarChart(items = byCat, currency = currency)
                    }
                }
            }
        }

        if (purchases.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Outlined.ReceiptLong,
                    title = "No purchases recorded",
                    subtitle = "Invoices you confirm in the vault auto-create purchase entries, or add major bills manually here.",
                    action = { Button(onClick = onAddClick) { Text("Record Purchase") } }
                )
            }
        } else {
            items(purchases, key = { it.id }) { p ->
                AugurCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(text = p.productName, style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "${p.seller.ifBlank { p.category }} · ${DateUtils.formatDisplay(p.purchaseDate)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = DateUtils.formatCurrency(p.amount, p.currency),
                            style = TabularNumberMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        IconButton(onClick = { onDelete(p.id) }) {
                            Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete purchase")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RemindersTab(
    reminders: List<ReminderRecord>,
    onSnooze: (ReminderRecord, Int) -> Unit,
    onComplete: (String) -> Unit,
    onDelete: (String) -> Unit,
    onAddClick: () -> Unit
) {
    val augurColors = LocalAugurColors.current
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (reminders.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Outlined.NotificationsActive,
                    title = "No reminders scheduled",
                    subtitle = "Reminders are auto-created from confirmed warranties and subscriptions, or you can schedule custom deadlines.",
                    action = { Button(onClick = onAddClick) { Text("Add Custom Reminder") } }
                )
            }
        } else {
            items(reminders, key = { it.id }) { rem ->
                val isCompleted = rem.status == "COMPLETED"
                AugurCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(text = rem.title, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = "Due ${DateUtils.formatDisplay(rem.dueDate)} · ${rem.offsetDays}d lead · ${rem.targetType}",
                                    style = TabularNumberSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            StatusPill(
                                text = rem.status,
                                contentColor = if (isCompleted) augurColors.safe else MaterialTheme.colorScheme.primary,
                                containerColor = if (isCompleted) augurColors.safeContainer else MaterialTheme.colorScheme.primaryContainer
                            )
                        }
                        if (!isCompleted) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedButton(
                                    onClick = { onSnooze(rem, 3) },
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Icon(Icons.Outlined.Snooze, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Snooze 3d")
                                }
                                Button(
                                    onClick = { onComplete(rem.id) },
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Icon(Icons.Outlined.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Done")
                                }
                                Spacer(modifier = Modifier.weight(1f))
                                IconButton(onClick = { onDelete(rem.id) }) {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete reminder")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// --- DIALOGS ---

@Composable
private fun AddWarrantyDialog(
    onDismiss: () -> Unit,
    onSave: (String, String, String, Long, Double, List<String>, List<String>, List<String>) -> Unit
) {
    var product by remember { mutableStateOf("") }
    var seller by remember { mutableStateOf("") }
    var purchaseDate by remember { mutableStateOf(DateUtils.todayIso()) }
    var durationMonths by remember { mutableStateOf("12") }
    var price by remember { mutableStateOf("") }
    var covered by remember { mutableStateOf("") }
    var excluded by remember { mutableStateOf("") }
    var claimSteps by remember { mutableStateOf("") }

    val calculatedExpiry = DateUtils.calculateExpiryIso(purchaseDate, durationMonths.toIntOrNull() ?: 0)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Warranty") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(value = product, onValueChange = { product = it }, label = { Text("Product Name*") }, singleLine = true)
                OutlinedTextField(value = seller, onValueChange = { seller = it }, label = { Text("Seller / Brand") }, singleLine = true)
                OutlinedTextField(value = purchaseDate, onValueChange = { purchaseDate = it }, label = { Text("Purchase Date (YYYY-MM-DD)") }, singleLine = true)
                OutlinedTextField(value = durationMonths, onValueChange = { durationMonths = it.filter(Char::isDigit) }, label = { Text("Duration (Months)") }, singleLine = true)
                if (calculatedExpiry.isNotBlank()) {
                    Text(
                        text = "Verified expiry date: ${DateUtils.formatDisplay(calculatedExpiry)}",
                        style = TabularNumberSmall,
                        color = LocalAugurColors.current.safe
                    )
                }
                OutlinedTextField(value = price, onValueChange = { price = it }, label = { Text("Price") }, singleLine = true)
                OutlinedTextField(value = covered, onValueChange = { covered = it }, label = { Text("Covered (comma-separated)") }, singleLine = true)
                OutlinedTextField(value = excluded, onValueChange = { excluded = it }, label = { Text("Excluded (comma-separated)") }, singleLine = true)
                OutlinedTextField(value = claimSteps, onValueChange = { claimSteps = it }, label = { Text("Claim steps") }, singleLine = true)
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (product.isNotBlank()) {
                        onSave(
                            product.trim(),
                            seller.trim(),
                            purchaseDate.trim(),
                            durationMonths.toLongOrNull() ?: 12L,
                            price.toDoubleOrNull() ?: 0.0,
                            covered.split(",").map { it.trim() }.filter { it.isNotEmpty() },
                            excluded.split(",").map { it.trim() }.filter { it.isNotEmpty() },
                            claimSteps.split(",").map { it.trim() }.filter { it.isNotEmpty() }
                        )
                        onDismiss()
                    }
                }
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun AddSubscriptionDialog(
    onDismiss: () -> Unit,
    onSave: (String, String, Double, String, String, String, String, String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("OTT & Media") }
    var price by remember { mutableStateOf("") }
    var frequency by remember { mutableStateOf("MONTHLY") }
    var nextRenewal by remember { mutableStateOf(DateUtils.addDaysIso(DateUtils.todayIso(), 30)) }
    var paymentMethod by remember { mutableStateOf("UPI AutoPay") }
    var autopayStatus by remember { mutableStateOf("ENABLED") }
    var provider by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Subscription") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Service Name*") }, singleLine = true)
                OutlinedTextField(value = category, onValueChange = { category = it }, label = { Text("Category") }, singleLine = true)
                OutlinedTextField(value = price, onValueChange = { price = it }, label = { Text("Price*") }, singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("MONTHLY", "QUARTERLY", "YEARLY").forEach { freq ->
                        FilterChip(
                            selected = frequency == freq,
                            onClick = { frequency = freq },
                            label = { Text(freq.take(3)) }
                        )
                    }
                }
                OutlinedTextField(value = nextRenewal, onValueChange = { nextRenewal = it }, label = { Text("Next Renewal (YYYY-MM-DD)") }, singleLine = true)
                OutlinedTextField(value = paymentMethod, onValueChange = { paymentMethod = it }, label = { Text("Payment Method") }, singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("ENABLED", "DISABLED", "UNKNOWN").forEach { ap ->
                        FilterChip(
                            selected = autopayStatus == ap,
                            onClick = { autopayStatus = ap },
                            label = { Text(ap.lowercase().replaceFirstChar { it.uppercase() }) }
                        )
                    }
                }
                OutlinedTextField(value = provider, onValueChange = { provider = it }, label = { Text("AutoPay Provider (e.g. GPay / Bank)") }, singleLine = true)
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.isNotBlank()) {
                        onSave(
                            name.trim(),
                            category.trim().ifBlank { "General" },
                            price.toDoubleOrNull() ?: 0.0,
                            frequency,
                            nextRenewal.trim(),
                            paymentMethod.trim(),
                            autopayStatus,
                            provider.trim()
                        )
                        onDismiss()
                    }
                }
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun AutoPayManagerDialog(
    subscription: SubscriptionRecord,
    onDismiss: () -> Unit,
    onSave: (status: String, autopayStatus: String, provider: String, note: String) -> Unit
) {
    var status by remember { mutableStateOf(subscription.status) }
    var autopayStatus by remember { mutableStateOf(subscription.autopayStatus) }
    var provider by remember { mutableStateOf(subscription.autopayProvider) }
    var note by remember { mutableStateOf(subscription.revocationNote) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("AutoPay & Cancellation — ${subscription.name}") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Text(
                        text = "Augur records the status you confirm after cancelling with the provider or revoking your UPI/card mandate. Augur does not cancel bank mandates automatically.",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(10.dp)
                    )
                }
                Text("Subscription Status", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("ACTIVE", "PAUSED", "CANCELLED").forEach { st ->
                        FilterChip(
                            selected = status == st,
                            onClick = { status = st },
                            label = { Text(st.lowercase().replaceFirstChar { it.uppercase() }) }
                        )
                    }
                }
                Text("AutoPay Mandate Status", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("ENABLED", "DISABLED", "UNKNOWN").forEach { ap ->
                        FilterChip(
                            selected = autopayStatus == ap,
                            onClick = { autopayStatus = ap },
                            label = { Text(ap.lowercase().replaceFirstChar { it.uppercase() }) }
                        )
                    }
                }
                OutlinedTextField(value = provider, onValueChange = { provider = it }, label = { Text("Mandate Provider") }, singleLine = true)
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Revocation / Confirmation Note") },
                    placeholder = { Text("e.g. Revoked UPI AutoPay in GPay on Dec 9") },
                    minLines = 2
                )
            }
        },
        confirmButton = {
            Button(onClick = { onSave(status, autopayStatus, provider, note) }) { Text("Record Status") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun AddPurchaseDialog(
    onDismiss: () -> Unit,
    onSave: (String, String, String, Double, String) -> Unit
) {
    var product by remember { mutableStateOf("") }
    var seller by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("Electronics") }
    var amount by remember { mutableStateOf("") }
    var date by remember { mutableStateOf(DateUtils.todayIso()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Record Purchase") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(value = product, onValueChange = { product = it }, label = { Text("Product / Item*") }, singleLine = true)
                OutlinedTextField(value = seller, onValueChange = { seller = it }, label = { Text("Seller / Store") }, singleLine = true)
                OutlinedTextField(value = category, onValueChange = { category = it }, label = { Text("Category") }, singleLine = true)
                OutlinedTextField(value = amount, onValueChange = { amount = it }, label = { Text("Amount*") }, singleLine = true)
                OutlinedTextField(value = date, onValueChange = { date = it }, label = { Text("Date (YYYY-MM-DD)") }, singleLine = true)
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (product.isNotBlank()) {
                        onSave(product.trim(), seller.trim(), category.trim().ifBlank { "General" }, amount.toDoubleOrNull() ?: 0.0, date.trim())
                        onDismiss()
                    }
                }
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun AddReminderDialog(
    onDismiss: () -> Unit,
    onSave: (String, String, Long) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var dueDate by remember { mutableStateOf(DateUtils.addDaysIso(DateUtils.todayIso(), 7)) }
    var offset by remember { mutableStateOf("3") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Custom Reminder") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Reminder Title*") }, singleLine = true)
                OutlinedTextField(value = dueDate, onValueChange = { dueDate = it }, label = { Text("Due Date (YYYY-MM-DD)") }, singleLine = true)
                OutlinedTextField(value = offset, onValueChange = { offset = it.filter(Char::isDigit) }, label = { Text("Notify Days Before") }, singleLine = true)
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (title.isNotBlank()) {
                        onSave(title.trim(), dueDate.trim(), offset.toLongOrNull() ?: 3L)
                        onDismiss()
                    }
                }
            ) { Text("Schedule") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
