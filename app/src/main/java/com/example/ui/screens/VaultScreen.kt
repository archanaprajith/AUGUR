package com.example.ui.screens

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.DocumentScanner
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material.icons.outlined.ViewList
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ConcernLevel
import com.example.data.DocumentCategory
import com.example.data.ExtractionStatus
import com.example.data.VaultDocument
import com.example.ui.AiOperationState
import com.example.ui.components.AugurCard
import com.example.ui.components.ConcernBadge
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ScanningPulseBanner
import com.example.ui.components.StatusPill
import com.example.ui.theme.LocalAugurColors

@Composable
fun VaultScreen(
    documents: List<VaultDocument>,
    aiOpState: AiOperationState,
    onOpenDocument: (String) -> Unit,
    onOpenScanDialog: () -> Unit,
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf<DocumentCategory?>(null) }
    var gridMode by remember { mutableStateOf(false) }

    val filtered = remember(documents, searchQuery, selectedCategory) {
        documents.filter { doc ->
            val catMatch = selectedCategory == null || doc.category == selectedCategory?.name
            val q = searchQuery.trim()
            val queryMatch = q.isEmpty() ||
                doc.title.contains(q, ignoreCase = true) ||
                doc.summary.contains(q, ignoreCase = true) ||
                doc.rawText.contains(q, ignoreCase = true) ||
                doc.tags.any { it.contains(q, ignoreCase = true) }
            catMatch && queryMatch
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        Spacer(modifier = Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "Document Vault",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "${documents.size} protected record(s)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(
                onClick = { gridMode = !gridMode },
                modifier = Modifier.testTag("vault_layout_toggle")
            ) {
                Icon(
                    imageVector = if (gridMode) Icons.Outlined.ViewList else Icons.Outlined.GridView,
                    contentDescription = if (gridMode) "Switch to list view" else "Switch to grid view"
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("Search titles, tags, clauses, OCR text...") },
            leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("vault_search_input")
        )

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = selectedCategory == null,
                onClick = { selectedCategory = null },
                label = { Text("All") }
            )
            DocumentCategory.entries.forEach { cat ->
                FilterChip(
                    selected = selectedCategory == cat,
                    onClick = { selectedCategory = if (selectedCategory == cat) null else cat },
                    label = { Text(cat.label) }
                )
            }
        }

        if (aiOpState.active) {
            Spacer(modifier = Modifier.height(10.dp))
            ScanningPulseBanner(stageLabel = aiOpState.stageLabel)
        }

        Spacer(modifier = Modifier.height(10.dp))

        if (filtered.isEmpty()) {
            EmptyStateCard(
                icon = Icons.Outlined.FolderOpen,
                title = if (documents.isEmpty()) "No documents in your vault yet" else "No matching documents",
                subtitle = if (documents.isEmpty()) {
                    "Upload a photo, PDF, or paste agreement text. Augur extracts key terms and waits for your review."
                } else {
                    "Try a different search keyword or clear category filters."
                },
                action = if (documents.isEmpty()) {
                    {
                        Button(
                            onClick = onOpenScanDialog,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.testTag("vault_empty_add_button")
                        ) {
                            Icon(Icons.Outlined.DocumentScanner, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Scan or Upload Document")
                        }
                    }
                } else null
            )
        } else if (gridMode) {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 160.dp),
                contentPadding = PaddingValues(bottom = 96.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(filtered, key = { it.id }) { doc ->
                    VaultDocCard(doc = doc, compact = true, onClick = { onOpenDocument(doc.id) })
                }
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(filtered, key = { it.id }) { doc ->
                    VaultDocCard(doc = doc, compact = false, onClick = { onOpenDocument(doc.id) })
                }
            }
        }
    }
}

@Composable
private fun VaultDocCard(
    doc: VaultDocument,
    compact: Boolean,
    onClick: () -> Unit
) {
    val augurColors = LocalAugurColors.current
    val category = DocumentCategory.fromRaw(doc.category)
    val status = ExtractionStatus.fromRaw(doc.extractionStatus)
    val concern = ConcernLevel.fromRaw(doc.overallConcernLevel)

    AugurCard(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("vault_doc_card_${doc.id}")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                StatusPill(
                    text = category.label,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    containerColor = MaterialTheme.colorScheme.primaryContainer
                )
                StatusPill(
                    text = status.label,
                    contentColor = if (status == ExtractionStatus.PENDING_REVIEW) augurColors.riskModerate else augurColors.safe,
                    containerColor = if (status == ExtractionStatus.PENDING_REVIEW) augurColors.riskModerateContainer else augurColors.safeContainer
                )
            }
            Text(
                text = doc.title,
                style = MaterialTheme.typography.titleMedium,
                maxLines = if (compact) 2 else 1,
                overflow = TextOverflow.Ellipsis
            )
            if (doc.summary.isNotBlank()) {
                Text(
                    text = doc.summary,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = if (compact) 3 else 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (concern != ConcernLevel.NONE) {
                    ConcernBadge(level = concern)
                } else {
                    Text(
                        text = "${doc.extractedFields.size} extracted fields",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (!compact && doc.tags.isNotEmpty()) {
                    Text(
                        text = doc.tags.take(2).joinToString(" · ") { "#$it" },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}

/**
 * Play-Policy Compliant Scan & Upload Dialog:
 * - Android Photo Picker (zero storage permission) for scanning/uploading photos
 * - Storage Access Framework OpenDocument (zero storage permission) for PDFs & text files
 * - Direct text paste for instant agreement or invoice analysis
 */
@Composable
fun ScanUploadDocumentDialog(
    initialAutoAgreement: Boolean,
    onDismiss: () -> Unit,
    onSubmitText: (title: String, rawText: String, autoAgreement: Boolean) -> Unit,
    onSubmitImage: (title: String, bitmap: Bitmap, sourceType: String, autoAgreement: Boolean) -> Unit
) {
    val context = LocalContext.current
    var docTitle by remember { mutableStateOf("") }
    var pastedText by remember { mutableStateOf("") }
    var autoAgreement by remember { mutableStateOf(initialAutoAgreement) }
    var localError by remember { mutableStateOf<String?>(null) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            val bitmap = decodeScaledBitmap(context, uri)
            if (bitmap != null) {
                val name = docTitle.ifBlank { queryDisplayName(context, uri) ?: "Scanned Photo" }
                onSubmitImage(name, bitmap, "IMAGE", autoAgreement)
                onDismiss()
            } else {
                localError = "Unable to decode selected image. Please try another photo."
            }
        }
    }

    val pdfOrTextPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            val name = docTitle.ifBlank { queryDisplayName(context, uri) ?: "Imported Document" }
            val mime = context.contentResolver.getType(uri).orEmpty()
            if (mime.contains("pdf", ignoreCase = true) || name.endsWith(".pdf", ignoreCase = true)) {
                val pageBitmap = renderPdfFirstPage(context, uri)
                if (pageBitmap != null) {
                    onSubmitImage(name, pageBitmap, "PDF", autoAgreement)
                    onDismiss()
                } else {
                    localError = "Could not render PDF page. Try pasting the text or uploading an image."
                }
            } else {
                val text = runCatching {
                    context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                }.getOrNull()
                if (!text.isNullOrBlank()) {
                    onSubmitText(name, text, autoAgreement)
                    onDismiss()
                } else {
                    localError = "File appears empty or unreadable."
                }
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Outlined.DocumentScanner, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text("Scan or Upload Document")
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = docTitle,
                    onValueChange = { docTitle = it },
                    label = { Text("Document title (optional)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("scan_doc_title_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            photoPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("pick_photo_doc_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Outlined.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Photo")
                    }
                    OutlinedButton(
                        onClick = {
                            pdfOrTextPicker.launch(arrayOf("application/pdf", "text/plain"))
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("pick_pdf_doc_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Outlined.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("PDF / TXT")
                    }
                }

                Text(
                    text = "Or paste agreement, invoice, or warranty text directly:",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedTextField(
                    value = pastedText,
                    onValueChange = {
                        pastedText = it
                        localError = null
                    },
                    placeholder = { Text("Paste clauses, invoice fields, or warranty terms here...") },
                    minLines = 4,
                    maxLines = 8,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("scan_doc_text_input")
                )

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = autoAgreement,
                        onCheckedChange = { autoAgreement = it },
                        modifier = Modifier.testTag("auto_agreement_checkbox")
                    )
                    Text(
                        text = "Also run full Clause-by-Clause Agreement Analyser",
                        style = MaterialTheme.typography.bodySmall
                    )
                }

                if (!localError.isNullOrBlank()) {
                    Text(
                        text = localError.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (pastedText.trim().length < 15) {
                        localError = "Paste at least a short excerpt (15+ characters) or pick a Photo / PDF above."
                    } else {
                        onSubmitText(
                            docTitle.trim().ifBlank { "Pasted Document" },
                            pastedText.trim(),
                            autoAgreement
                        )
                        onDismiss()
                    }
                },
                modifier = Modifier.testTag("submit_text_doc_button")
            ) {
                Text("Extract with AI")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

private fun decodeScaledBitmap(context: Context, uri: Uri, maxDim: Int = 1600): Bitmap? = runCatching {
    val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
    var sample = 1
    while (opts.outWidth / sample > maxDim || opts.outHeight / sample > maxDim) {
        sample *= 2
    }
    val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
    context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, decodeOpts) }
}.getOrNull()

private fun renderPdfFirstPage(context: Context, uri: Uri): Bitmap? = runCatching {
    context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
        PdfRenderer(pfd).use { renderer ->
            if (renderer.pageCount <= 0) return null
            renderer.openPage(0).use { page ->
                val scale = (1400f / page.width.coerceAtLeast(1)).coerceIn(1f, 2.5f)
                val w = (page.width * scale).toInt()
                val h = (page.height * scale).toInt()
                val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                bmp.eraseColor(android.graphics.Color.WHITE)
                page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                bmp
            }
        }
    }
}.getOrNull()

private fun queryDisplayName(context: Context, uri: Uri): String? = runCatching {
    context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
        if (cursor.moveToFirst()) cursor.getString(0) else null
    }
}.getOrNull()
