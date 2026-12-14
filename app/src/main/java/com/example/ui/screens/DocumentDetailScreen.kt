package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Gavel
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.example.core.PdfReportExporter
import com.example.data.ConcernLevel
import com.example.data.DocumentCategory
import com.example.data.ExtractedField
import com.example.data.ExtractionStatus
import com.example.data.SignRecommendation
import com.example.data.VaultDocument
import com.example.ui.AiOperationState
import com.example.ui.components.AnimatedConcernGauge
import com.example.ui.components.AugurCard
import com.example.ui.components.ConcernBadge
import com.example.ui.components.DisclaimerBanner
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ScanningPulseBanner
import com.example.ui.components.StatusPill
import com.example.ui.theme.LocalAugurColors
import com.example.ui.theme.TabularNumberSmall

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DocumentDetailScreen(
    document: VaultDocument,
    aiOpState: AiOperationState,
    onBack: () -> Unit,
    onConfirmExtraction: (title: String, category: DocumentCategory, fields: List<ExtractedField>, corrected: Boolean, createLinked: Boolean) -> Unit,
    onRunAgreementAnalysis: () -> Unit,
    onRunSuspiciousCheck: () -> Unit,
    onCreateWarrantyFromDoc: () -> Unit,
    onToggleClauseReviewed: (Int) -> Unit,
    onDeleteDocument: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    var selectedTab by remember { mutableIntStateOf(if (document.clauses.isNotEmpty()) 1 else 0) }
    var highlightedExcerpt by remember { mutableStateOf<String?>(null) }

    // Editable extraction review state
    var editedTitle by remember(document.id, document.title) { mutableStateOf(document.title) }
    var editedCategory by remember(document.id, document.category) { mutableStateOf(DocumentCategory.fromRaw(document.category)) }
    val editableFields = remember(document.id, document.extractedFields) {
        mutableStateListOf<ExtractedField>().apply { addAll(document.extractedFields) }
    }
    var createLinkedRecord by remember { mutableStateOf(true) }
    var hasEdits by remember { mutableStateOf(false) }

    val tabs = listOf(
        "Review",
        "Agreement (${document.clauses.size})",
        "Indicators (${document.suspiciousIndicators.size})",
        "Source Text"
    )

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    titleContentColor = MaterialTheme.colorScheme.onSurface,
                    navigationIconContentColor = MaterialTheme.colorScheme.onSurface,
                    actionIconContentColor = MaterialTheme.colorScheme.onSurface
                ),
                title = {
                    Text(
                        text = document.title,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("doc_detail_back")) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (document.clauses.isNotEmpty() || document.suspiciousIndicators.isNotEmpty()) {
                        IconButton(
                            onClick = {
                                PdfReportExporter.exportAgreementPdfAndShare(context, document)
                                    .onFailure { onShowMessage("Failed to export PDF: ${it.localizedMessage}") }
                            },
                            modifier = Modifier.testTag("export_pdf_button")
                        ) {
                            Icon(Icons.Outlined.PictureAsPdf, contentDescription = "Export PDF Report")
                        }
                    }
                    IconButton(
                        onClick = {
                            onDeleteDocument()
                            onBack()
                        },
                        modifier = Modifier.testTag("delete_doc_button")
                    ) {
                        Icon(
                            Icons.Outlined.DeleteOutline,
                            contentDescription = "Delete document",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            ScrollableTabRow(selectedTabIndex = selectedTab, edgePadding = 16.dp) {
                tabs.forEachIndexed { idx, label ->
                    Tab(
                        selected = selectedTab == idx,
                        onClick = { selectedTab = idx },
                        text = { Text(label) }
                    )
                }
            }

            if (aiOpState.active) {
                BoxPadding {
                    ScanningPulseBanner(stageLabel = aiOpState.stageLabel)
                }
            }

            when (selectedTab) {
                // TAB 0: EXTRACTION REVIEW & CORRECTION
                0 -> {
                    val augurColors = LocalAugurColors.current
                    val status = ExtractionStatus.fromRaw(document.extractionStatus)
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item {
                            AugurCard(modifier = Modifier.fillMaxWidth()) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("Extraction Status", style = MaterialTheme.typography.titleSmall)
                                        StatusPill(
                                            text = status.label,
                                            contentColor = if (status == ExtractionStatus.PENDING_REVIEW) augurColors.riskModerate else augurColors.safe,
                                            containerColor = if (status == ExtractionStatus.PENDING_REVIEW) augurColors.riskModerateContainer else augurColors.safeContainer
                                        )
                                    }
                                    OutlinedTextField(
                                        value = editedTitle,
                                        onValueChange = {
                                            editedTitle = it
                                            hasEdits = true
                                        },
                                        label = { Text("Document Title") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    if (document.summary.isNotBlank()) {
                                        Text(
                                            text = document.summary,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }

                        item {
                            Text(
                                text = "Extracted Fields (tap any value to correct)",
                                style = MaterialTheme.typography.titleMedium
                            )
                        }

                        if (editableFields.isEmpty()) {
                            item {
                                Text(
                                    text = "No structured fields extracted from this document.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        } else {
                            itemsIndexed(editableFields) { idx, field ->
                                val isLowConf = field.uncertain || field.confidence < 0.75
                                AugurCard(
                                    containerColor = if (isLowConf) augurColors.riskModerateContainer.copy(alpha = 0.4f) else MaterialTheme.colorScheme.surface,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = field.key,
                                                style = MaterialTheme.typography.labelLarge,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = "p.${field.sourcePage} · ${(field.confidence * 100).toInt()}%${if (field.uncertain) " · Uncertain" else ""}",
                                                style = TabularNumberSmall,
                                                color = if (isLowConf) augurColors.riskModerate else augurColors.safe
                                            )
                                        }
                                        OutlinedTextField(
                                            value = field.value,
                                            onValueChange = { newVal ->
                                                editableFields[idx] = field.copy(value = newVal, uncertain = false, confidence = 1.0)
                                                hasEdits = true
                                            },
                                            singleLine = true,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }
                                }
                            }
                        }

                        item {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(
                                    checked = createLinkedRecord,
                                    onCheckedChange = { createLinkedRecord = it }
                                )
                                Text(
                                    text = "Create linked Warranty / Subscription / Purchase & schedule reminders upon confirming",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }

                        item {
                            Button(
                                onClick = {
                                    onConfirmExtraction(
                                        editedTitle,
                                        editedCategory,
                                        editableFields.toList(),
                                        hasEdits,
                                        createLinkedRecord
                                    )
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("confirm_extraction_button"),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Icon(Icons.Outlined.CheckCircle, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(if (hasEdits) "Save Corrections & Confirm" else "Confirm Extracted Data")
                            }
                        }

                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = onRunAgreementAnalysis,
                                    enabled = !aiOpState.active,
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Icon(Icons.Outlined.Gavel, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Analyse Clauses")
                                }
                                OutlinedButton(
                                    onClick = onCreateWarrantyFromDoc,
                                    enabled = !aiOpState.active,
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Icon(Icons.Outlined.VerifiedUser, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Warranty Check")
                                }
                            }
                        }

                        item { DisclaimerBanner() }
                    }
                }

                // TAB 1: AGREEMENT CLAUSE-BY-CLAUSE REPORT
                1 -> {
                    val concern = ConcernLevel.fromRaw(document.overallConcernLevel)
                    val recommendation = SignRecommendation.fromRaw(document.signRecommendation)
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (document.clauses.isEmpty()) {
                            item {
                                EmptyStateCard(
                                    icon = Icons.Outlined.Gavel,
                                    title = "No agreement analysis yet",
                                    subtitle = "Run the Agreement Analyser to break down clauses into plain language, flag India-relevant concerns, and generate a shareable PDF report.",
                                    action = {
                                        Button(
                                            onClick = onRunAgreementAnalysis,
                                            enabled = !aiOpState.active,
                                            modifier = Modifier.testTag("run_agreement_analysis_button")
                                        ) {
                                            Text("Run Agreement Analyser")
                                        }
                                    }
                                )
                            }
                        } else {
                            // Animated Concern Gauge + "Should I Sign?" Card
                            item {
                                AugurCard(modifier = Modifier.fillMaxWidth()) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(20.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        AnimatedConcernGauge(level = concern)
                                        ConcernBadge(level = concern)
                                        Surface(
                                            shape = RoundedCornerShape(14.dp),
                                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(14.dp),
                                                verticalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Text(
                                                    text = "Should I Sign? — ${recommendation.headline}",
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                Text(
                                                    text = recommendation.guidance,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                        OutlinedButton(
                                            onClick = {
                                                PdfReportExporter.exportAgreementPdfAndShare(context, document)
                                                    .onFailure { onShowMessage("PDF export failed: ${it.localizedMessage}") }
                                            },
                                            modifier = Modifier.fillMaxWidth(),
                                            shape = RoundedCornerShape(12.dp)
                                        ) {
                                            Icon(Icons.Outlined.PictureAsPdf, contentDescription = null)
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text("Export & Share PDF Report")
                                        }
                                    }
                                }
                            }

                            item { DisclaimerBanner() }

                            itemsIndexed(document.clauses) { idx, clause ->
                                val cLevel = ConcernLevel.fromRaw(clause.concernLevel)
                                AugurCard(modifier = Modifier.fillMaxWidth()) {
                                    Column(
                                        modifier = Modifier.padding(16.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "${clause.clauseNumber} · Page ${clause.page}",
                                                style = TabularNumberSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                            ConcernBadge(level = cLevel)
                                        }
                                        if (clause.originalText.isNotBlank()) {
                                            Surface(
                                                shape = RoundedCornerShape(10.dp),
                                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                                            ) {
                                                Text(
                                                    text = "\"${clause.originalText}\"",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.padding(10.dp)
                                                )
                                            }
                                        }
                                        Text(
                                            text = clause.plainExplanation,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        if (clause.whyConcerning.isNotBlank()) {
                                            Text(
                                                text = "Why it matters: ${clause.whyConcerning}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        if (clause.consequences.isNotBlank()) {
                                            Text(
                                                text = "Potential impact: ${clause.consequences}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        if (clause.suggestedQuestion.isNotBlank()) {
                                            Surface(
                                                shape = RoundedCornerShape(10.dp),
                                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                                            ) {
                                                Text(
                                                    text = "Ask before signing: \"${clause.suggestedQuestion}\"",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    fontWeight = FontWeight.Medium,
                                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                    modifier = Modifier.padding(10.dp)
                                                )
                                            }
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Checkbox(
                                                    checked = clause.reviewed,
                                                    onCheckedChange = { onToggleClauseReviewed(idx) }
                                                )
                                                Text(
                                                    text = if (clause.reviewed) "Reviewed" else "Mark reviewed",
                                                    style = MaterialTheme.typography.labelMedium
                                                )
                                            }
                                            if (clause.originalText.isNotBlank()) {
                                                TextButton(
                                                    onClick = {
                                                        highlightedExcerpt = clause.originalText
                                                        selectedTab = 3
                                                    }
                                                ) {
                                                    Text("Jump to Source")
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // TAB 2: SUSPICIOUS-DOCUMENT INDICATORS
                2 -> {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item {
                            DisclaimerBanner(
                                text = "Indicators highlight formatting mismatches or unusual wording worth independent verification. Augur never labels any person or company as fraudulent."
                            )
                        }
                        item {
                            OutlinedButton(
                                onClick = onRunSuspiciousCheck,
                                enabled = !aiOpState.active,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("run_indicator_check_button"),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Icon(Icons.Outlined.Security, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(if (document.suspiciousIndicators.isEmpty()) "Run Suspicious-Document Check" else "Re-run Indicator Check")
                            }
                        }
                        if (document.suspiciousIndicators.isEmpty()) {
                            item {
                                EmptyStateCard(
                                    icon = Icons.Outlined.Security,
                                    title = "No indicators flagged",
                                    subtitle = "Run the hybrid rule + AI check to verify GSTIN/IFSC formats, shortened links, and advance-payment wording."
                                )
                            }
                        } else {
                            itemsIndexed(document.suspiciousIndicators) { _, ind ->
                                val sev = ConcernLevel.fromRaw(ind.severity)
                                AugurCard(modifier = Modifier.fillMaxWidth()) {
                                    Column(
                                        modifier = Modifier.padding(16.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Outlined.WarningAmber,
                                                    contentDescription = null,
                                                    tint = LocalAugurColors.current.riskHigh
                                                )
                                                Text(text = ind.indicator, style = MaterialTheme.typography.titleSmall)
                                            }
                                            ConcernBadge(level = sev)
                                        }
                                        if (ind.exactText.isNotBlank()) {
                                            Text(
                                                text = "Observed text: \"${ind.exactText}\"",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                        Text(text = ind.reason, style = MaterialTheme.typography.bodyMedium)
                                        if (ind.implication.isNotBlank()) {
                                            Text(
                                                text = "Implication: ${ind.implication}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        if (ind.verificationStep.isNotBlank()) {
                                            Surface(
                                                shape = RoundedCornerShape(10.dp),
                                                color = LocalAugurColors.current.safeContainer
                                            ) {
                                                Text(
                                                    text = "How to verify: ${ind.verificationStep}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = LocalAugurColors.current.safe,
                                                    modifier = Modifier.padding(10.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // TAB 3: SOURCE TEXT WITH JUMP-TO-HIGHLIGHT
                3 -> {
                    val highlightBg = LocalAugurColors.current.riskModerateContainer
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (!highlightedExcerpt.isNullOrBlank()) {
                            item {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = highlightBg,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Highlighting matched clause excerpt",
                                            style = MaterialTheme.typography.labelMedium
                                        )
                                        TextButton(onClick = { highlightedExcerpt = null }) {
                                            Text("Clear")
                                        }
                                    }
                                }
                            }
                        }
                        item {
                            AugurCard(modifier = Modifier.fillMaxWidth()) {
                                val raw = document.rawText.ifBlank { "No text content available." }
                                val query = highlightedExcerpt?.trim().orEmpty()
                                val annotated = buildAnnotatedString {
                                    val matchIdx = if (query.length >= 6) raw.indexOf(query, ignoreCase = true) else -1
                                    if (matchIdx >= 0) {
                                        append(raw.substring(0, matchIdx))
                                        withStyle(SpanStyle(background = highlightBg, fontWeight = FontWeight.SemiBold)) {
                                            append(raw.substring(matchIdx, (matchIdx + query.length).coerceAtMost(raw.length)))
                                        }
                                        append(raw.substring((matchIdx + query.length).coerceAtMost(raw.length)))
                                    } else {
                                        append(raw)
                                    }
                                }
                                Text(
                                    text = annotated,
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.padding(16.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BoxPadding(content: @Composable () -> Unit) {
    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
        content()
    }
}
