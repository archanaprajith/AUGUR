package com.example.ui

import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.DateUtils
import com.example.data.AgreementClause
import com.example.data.AssistantMessage
import com.example.data.AugurAiService
import com.example.data.AugurRepository
import com.example.data.ConcernLevel
import com.example.data.DocumentCategory
import com.example.data.ExtractedField
import com.example.data.ExtractionStatus
import com.example.data.PurchaseRecord
import com.example.data.ReminderRecord
import com.example.data.SignRecommendation
import com.example.data.SubscriptionRecord
import com.example.data.UserProfile
import com.example.data.VaultDocument
import com.example.data.WarrantyRecord
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val VM_TAG = "AugurViewModel"

sealed interface DataUiState<out T> {
    data object Loading : DataUiState<Nothing>
    data class Success<T>(val data: T) : DataUiState<T>
    data class Error(val message: String) : DataUiState<Nothing>
}

data class AiOperationState(
    val active: Boolean = false,
    val stageLabel: String = "",
    val errorMessage: String? = null,
    val lastCreatedDocId: String? = null
)

data class AssistantStreamState(
    val streaming: Boolean = false,
    val partialText: String = "",
    val errorMessage: String? = null
)

class AugurViewModel(
    private val repository: AugurRepository,
    private val aiService: AugurAiService,
    val currentUserId: String,
    initialDisplayName: String
) : ViewModel() {

    private fun <T> Flow<T>.toDataUiState(label: String): StateFlow<DataUiState<T>> =
        map<T, DataUiState<T>> { DataUiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val root = firestoreError ?: error
                Log.w(VM_TAG, "Error observing $label", root)
                emit(DataUiState.Error(root.message ?: "Failed to load $label"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = DataUiState.Loading
            )

    val profileState: StateFlow<DataUiState<UserProfile?>> =
        repository.observeProfile(currentUserId).toDataUiState("profile")

    val documentsState: StateFlow<DataUiState<List<VaultDocument>>> =
        repository.observeDocuments(currentUserId).toDataUiState("documents")

    val warrantiesState: StateFlow<DataUiState<List<WarrantyRecord>>> =
        repository.observeWarranties(currentUserId).toDataUiState("warranties")

    val subscriptionsState: StateFlow<DataUiState<List<SubscriptionRecord>>> =
        repository.observeSubscriptions(currentUserId).toDataUiState("subscriptions")

    val purchasesState: StateFlow<DataUiState<List<PurchaseRecord>>> =
        repository.observePurchases(currentUserId).toDataUiState("purchases")

    val remindersState: StateFlow<DataUiState<List<ReminderRecord>>> =
        repository.observeReminders(currentUserId).toDataUiState("reminders")

    val assistantMessagesState: StateFlow<DataUiState<List<AssistantMessage>>> =
        repository.observeAssistantMessages(currentUserId).toDataUiState("assistant")

    private val _aiOpState = MutableStateFlow(AiOperationState())
    val aiOpState: StateFlow<AiOperationState> = _aiOpState.asStateFlow()

    private val _assistantStreamState = MutableStateFlow(AssistantStreamState())
    val assistantStreamState: StateFlow<AssistantStreamState> = _assistantStreamState.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    init {
        viewModelScope.launch {
            repository.ensureProfileExists(initialDisplayName)
        }
    }

    fun consumeSnackbar() {
        _snackbarMessage.value = null
    }

    fun clearAiError() {
        _aiOpState.update { it.copy(errorMessage = null) }
    }

    fun consumeLastCreatedDocId() {
        _aiOpState.update { it.copy(lastCreatedDocId = null) }
    }

    // --- PROFILE & CONSENT ---

    fun acceptAiConsent() {
        viewModelScope.launch {
            repository.updateProfile(aiConsentAccepted = true)
                .onSuccess { _snackbarMessage.value = "AI processing consent saved." }
                .onFailure { _snackbarMessage.value = it.localizedMessage ?: "Failed to save consent." }
        }
    }

    fun setAiConsent(enabled: Boolean) {
        viewModelScope.launch {
            repository.updateProfile(aiConsentAccepted = enabled)
                .onSuccess {
                    _snackbarMessage.value = if (enabled) "AI document analysis enabled." else "AI processing paused."
                }
        }
    }

    fun updateDarkModePreference(mode: String) {
        viewModelScope.launch {
            repository.updateProfile(darkModePreference = mode)
        }
    }

    fun updateReminderOffsets(offsets: List<Long>) {
        viewModelScope.launch {
            repository.updateProfile(reminderOffsets = offsets)
                .onSuccess { _snackbarMessage.value = "Default reminder schedule updated." }
        }
    }

    fun updateCurrency(currency: String) {
        viewModelScope.launch {
            repository.updateProfile(currency = currency)
                .onSuccess { _snackbarMessage.value = "Currency updated to $currency." }
        }
    }

    // --- SCAN / UPLOAD & AI EXTRACTION PIPELINE ---

    fun scanAndExtractDocument(
        rawTextInput: String?,
        imageBitmap: Bitmap?,
        hintTitle: String?,
        sourceType: String,
        autoRunAgreementAnalysis: Boolean = false
    ) {
        val profile = (profileState.value as? DataUiState.Success)?.data
        if (profile != null && !profile.aiConsentAccepted) {
            _aiOpState.value = AiOperationState(
                active = false,
                errorMessage = "Please review and enable AI processing consent in Settings or the consent prompt first."
            )
            return
        }

        viewModelScope.launch {
            _aiOpState.value = AiOperationState(
                active = true,
                stageLabel = if (imageBitmap != null) "Running Vision OCR & classifying document..." else "Classifying & extracting structured fields..."
            )
            try {
                val extracted = aiService.extractDocument(
                    rawTextInput = rawTextInput,
                    imageBitmap = imageBitmap,
                    hintTitle = hintTitle
                )
                var concernLevel = ConcernLevel.NONE
                var recommendation = SignRecommendation.NONE
                var clauses: List<AgreementClause> = emptyList()
                var summary = extracted.summary

                if (autoRunAgreementAnalysis || extracted.category == DocumentCategory.AGREEMENT) {
                    _aiOpState.update { it.copy(stageLabel = "Checking agreement clauses & India-relevant risk checklist...") }
                    val analysis = aiService.analyzeAgreement(extracted.title, extracted.rawText)
                    concernLevel = analysis.overallConcernLevel
                    recommendation = analysis.signRecommendation
                    clauses = analysis.clauses
                    if (analysis.summary.isNotBlank()) summary = analysis.summary
                }

                _aiOpState.update { it.copy(stageLabel = "Saving pending extraction for your review...") }
                val doc = VaultDocument(
                    userId = currentUserId,
                    title = extracted.title,
                    category = extracted.category.name,
                    tags = extracted.tags,
                    sourceType = sourceType,
                    rawText = extracted.rawText,
                    summary = summary,
                    extractionStatus = ExtractionStatus.PENDING_REVIEW.name,
                    extractedFields = extracted.fields,
                    overallConcernLevel = concernLevel.name,
                    signRecommendation = recommendation.name,
                    clauses = clauses,
                    suspiciousIndicators = emptyList()
                )
                val createRes = repository.createDocument(doc)
                createRes.onSuccess { docId ->
                    _aiOpState.value = AiOperationState(
                        active = false,
                        lastCreatedDocId = docId
                    )
                    _snackbarMessage.value = "Extraction ready! Please review and confirm fields."
                }.onFailure { err ->
                    _aiOpState.value = AiOperationState(
                        active = false,
                        errorMessage = err.localizedMessage ?: "Failed to save document to vault."
                    )
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(VM_TAG, "Document extraction timed out", e)
                _aiOpState.value = AiOperationState(
                    active = false,
                    errorMessage = "Document analysis timed out. Please try again with a shorter excerpt or clearer photo."
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(VM_TAG, "Document extraction failed", e)
                _aiOpState.value = AiOperationState(
                    active = false,
                    errorMessage = e.localizedMessage ?: "Document extraction failed."
                )
            }
        }
    }

    // --- EXTRACTION REVIEW & CONFIRMATION (Post-Confirmation Actions) ---

    fun confirmDocumentExtraction(
        document: VaultDocument,
        editedTitle: String,
        editedCategory: DocumentCategory,
        editedFields: List<ExtractedField>,
        wasCorrected: Boolean,
        createLinkedRecord: Boolean
    ) {
        viewModelScope.launch {
            val status = if (wasCorrected) ExtractionStatus.CORRECTED else ExtractionStatus.VERIFIED
            val res = repository.updateDocumentExtraction(
                documentId = document.id,
                title = editedTitle,
                category = editedCategory,
                tags = document.tags,
                status = status,
                fields = editedFields,
                summary = document.summary
            )
            res.onFailure {
                _snackbarMessage.value = it.localizedMessage ?: "Failed to confirm extraction."
                return@launch
            }

            if (createLinkedRecord) {
                createPostConfirmationRecords(document.copy(title = editedTitle, category = editedCategory.name, extractedFields = editedFields))
            }
            _snackbarMessage.value = "Document confirmed and saved to your protected vault."
        }
    }

    private suspend fun createPostConfirmationRecords(doc: VaultDocument) {
        val offsets = (profileState.value as? DataUiState.Success)?.data?.reminderOffsets ?: listOf(30L, 7L, 3L, 1L)
        val currency = (profileState.value as? DataUiState.Success)?.data?.currency ?: "INR"
        fun findField(vararg keywords: String): String =
            doc.extractedFields.firstOrNull { f ->
                keywords.any { kw -> f.key.contains(kw, ignoreCase = true) } &&
                    !f.value.equals("Not stated", ignoreCase = true) &&
                    f.value.isNotBlank()
            }?.value.orEmpty()

        fun parseAmount(raw: String): Double =
            raw.replace(Regex("[^0-9.]"), "").toDoubleOrNull() ?: 0.0

        when (DocumentCategory.fromRaw(doc.category)) {
            DocumentCategory.WARRANTY -> {
                val product = findField("product", "item", "device", "model").ifBlank { doc.title }
                val seller = findField("seller", "store", "brand", "vendor")
                val purchaseDate = findField("purchase date", "invoice date", "date")
                val durationRaw = findField("warranty", "duration", "period")
                val months = Regex("(\\d+)").find(durationRaw)?.groupValues?.get(1)?.toLongOrNull()?.let { num ->
                    if (durationRaw.contains("year", ignoreCase = true)) num * 12 else num
                } ?: 12L
                val expiry = DateUtils.calculateExpiryIso(purchaseDate, months.toInt())
                val price = parseAmount(findField("price", "amount", "total"))

                val wRes = repository.addWarranty(
                    WarrantyRecord(
                        userId = currentUserId,
                        documentId = doc.id,
                        productName = product,
                        seller = seller,
                        purchaseDate = purchaseDate,
                        durationMonths = months,
                        expiryDate = expiry,
                        price = price,
                        currency = currency,
                        sourceLabel = "DOCUMENT",
                        verified = expiry.isNotBlank()
                    )
                )
                wRes.onSuccess { wId ->
                    if (expiry.isNotBlank()) {
                        repository.scheduleReminders("WARRANTY", wId, "$product warranty expires", expiry, offsets)
                    }
                }
            }
            DocumentCategory.INVOICE -> {
                val product = findField("product", "item", "description").ifBlank { doc.title }
                val seller = findField("seller", "vendor", "merchant", "store")
                val date = findField("date", "invoice date").ifBlank { DateUtils.todayIso() }
                val amount = parseAmount(findField("total", "amount", "price"))
                repository.addPurchase(
                    PurchaseRecord(
                        userId = currentUserId,
                        documentId = doc.id,
                        productName = product,
                        seller = seller,
                        category = "Invoice",
                        amount = amount,
                        currency = currency,
                        purchaseDate = date
                    )
                )
            }
            DocumentCategory.SUBSCRIPTION -> {
                val name = findField("service", "plan", "subscription", "provider").ifBlank { doc.title }
                val price = parseAmount(findField("price", "amount", "total", "fee"))
                val renewal = findField("renewal", "next billing", "due date").ifBlank { DateUtils.addDaysIso(DateUtils.todayIso(), 30) }
                val combinedText = (doc.rawText + " " + doc.extractedFields.joinToString(" ") { "${it.key} ${it.value}" }).lowercase()
                val detectedAutopay = listOf(
                    "autopay", "auto-pay", "auto debit", "auto-debit", "e-mandate",
                    "emandate", "mandate", "standing instruction", "auto-renew", "auto renew", "recurring"
                ).any { combinedText.contains(it) }
                val detectedProvider = when {
                    combinedText.contains("google pay") || combinedText.contains("gpay") -> "Google Pay UPI"
                    combinedText.contains("phonepe") -> "PhonePe UPI"
                    combinedText.contains("paytm") -> "Paytm UPI"
                    combinedText.contains("upi") -> "UPI AutoPay"
                    combinedText.contains("credit card") || combinedText.contains("visa") || combinedText.contains("mastercard") -> "Card AutoPay"
                    detectedAutopay -> "Bank / Mandate"
                    else -> ""
                }
                val sRes = repository.addSubscription(
                    SubscriptionRecord(
                        userId = currentUserId,
                        documentId = doc.id,
                        name = name,
                        category = "Subscription",
                        price = price,
                        currency = currency,
                        frequency = "MONTHLY",
                        nextRenewalDate = renewal,
                        status = "ACTIVE",
                        autopayStatus = if (detectedAutopay) "ENABLED" else "UNKNOWN",
                        autopayProvider = detectedProvider
                    )
                )
                sRes.onSuccess { sId ->
                    repository.scheduleReminders("SUBSCRIPTION", sId, "$name subscription renews", renewal, offsets)
                }
            }
            DocumentCategory.AGREEMENT -> {
                val endDate = findField("end date", "expiry", "termination", "lease end")
                if (DateUtils.parseIso(endDate) != null) {
                    repository.scheduleReminders("AGREEMENT", doc.id, "${doc.title} ends", endDate, offsets)
                }
            }
            else -> Unit
        }
    }

    // --- ON-DEMAND AGREEMENT ANALYSIS & SUSPICIOUS INDICATOR CHECKS ---

    fun runAgreementAnalysis(document: VaultDocument) {
        viewModelScope.launch {
            _aiOpState.value = AiOperationState(
                active = true,
                stageLabel = "Analysing clauses, obligations, and India legal checklists..."
            )
            try {
                val result = aiService.analyzeAgreement(document.title, document.rawText)
                repository.updateDocumentAnalysis(
                    documentId = document.id,
                    overallConcernLevel = result.overallConcernLevel,
                    signRecommendation = result.signRecommendation,
                    clauses = result.clauses,
                    suspiciousIndicators = document.suspiciousIndicators,
                    summary = result.summary.ifBlank { document.summary }
                )
                _aiOpState.value = AiOperationState(active = false)
                _snackbarMessage.value = "Agreement clause report updated."
            } catch (e: TimeoutCancellationException) {
                _aiOpState.value = AiOperationState(active = false, errorMessage = "Agreement analysis timed out. Please retry.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(VM_TAG, "Agreement analysis failed", e)
                _aiOpState.value = AiOperationState(active = false, errorMessage = e.localizedMessage ?: "Agreement analysis failed.")
            }
        }
    }

    fun runSuspiciousIndicatorCheck(document: VaultDocument) {
        viewModelScope.launch {
            _aiOpState.value = AiOperationState(
                active = true,
                stageLabel = "Checking GSTIN/IFSC formats, links, and unusual wording..."
            )
            try {
                val indicators = aiService.checkSuspiciousIndicators(document.title, document.rawText)
                repository.updateDocumentAnalysis(
                    documentId = document.id,
                    overallConcernLevel = ConcernLevel.fromRaw(document.overallConcernLevel),
                    signRecommendation = SignRecommendation.fromRaw(document.signRecommendation),
                    clauses = document.clauses,
                    suspiciousIndicators = indicators,
                    summary = document.summary
                )
                _aiOpState.value = AiOperationState(active = false)
                _snackbarMessage.value = if (indicators.isEmpty()) {
                    "No unusual document indicators detected."
                } else {
                    "Found ${indicators.size} indicator(s) worth verifying."
                }
            } catch (e: TimeoutCancellationException) {
                _aiOpState.value = AiOperationState(active = false, errorMessage = "Indicator check timed out. Please retry.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(VM_TAG, "Indicator check failed", e)
                _aiOpState.value = AiOperationState(active = false, errorMessage = e.localizedMessage ?: "Indicator check failed.")
            }
        }
    }

    fun toggleClauseReviewed(document: VaultDocument, clauseIndex: Int) {
        if (clauseIndex !in document.clauses.indices) return
        viewModelScope.launch {
            val updated = document.clauses.mapIndexed { idx, clause ->
                if (idx == clauseIndex) clause.copy(reviewed = !clause.reviewed) else clause
            }
            repository.updateDocumentAnalysis(
                documentId = document.id,
                overallConcernLevel = ConcernLevel.fromRaw(document.overallConcernLevel),
                signRecommendation = SignRecommendation.fromRaw(document.signRecommendation),
                clauses = updated,
                suspiciousIndicators = document.suspiciousIndicators,
                summary = document.summary
            )
        }
    }

    fun extractAndCreateWarrantyFromDocument(document: VaultDocument) {
        viewModelScope.launch {
            _aiOpState.value = AiOperationState(active = true, stageLabel = "Extracting warranty coverage, exclusions & claim steps...")
            try {
                val res = aiService.extractWarrantyDetails(document.title, document.rawText)
                val expiry = DateUtils.calculateExpiryIso(res.purchaseDate, res.durationMonths.toInt())
                val offsets = (profileState.value as? DataUiState.Success)?.data?.reminderOffsets ?: listOf(30L, 7L, 3L, 1L)
                val wRes = repository.addWarranty(
                    WarrantyRecord(
                        userId = currentUserId,
                        documentId = document.id,
                        productName = res.productName,
                        seller = res.seller,
                        purchaseDate = res.purchaseDate,
                        durationMonths = res.durationMonths,
                        expiryDate = expiry,
                        price = res.price,
                        currency = res.currency,
                        coveredItems = res.coveredItems,
                        excludedItems = res.excludedItems,
                        claimSteps = res.claimSteps,
                        sourceLabel = "DOCUMENT",
                        verified = expiry.isNotBlank()
                    )
                )
                wRes.onSuccess { wId ->
                    if (expiry.isNotBlank()) {
                        repository.scheduleReminders("WARRANTY", wId, "${res.productName} warranty expires", expiry, offsets)
                    }
                    _snackbarMessage.value = "Warranty added to tracker."
                }
                _aiOpState.value = AiOperationState(active = false)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(VM_TAG, "Warranty extraction failed", e)
                _aiOpState.value = AiOperationState(active = false, errorMessage = e.localizedMessage ?: "Warranty extraction failed.")
            }
        }
    }

    fun deleteDocument(documentId: String) {
        viewModelScope.launch {
            repository.deleteDocument(documentId)
                .onSuccess { _snackbarMessage.value = "Document permanently removed from vault." }
                .onFailure { _snackbarMessage.value = it.localizedMessage ?: "Delete failed." }
        }
    }

    // --- MANUAL TRACKER CRUD ---

    fun addWarrantyManual(
        productName: String,
        seller: String,
        purchaseDate: String,
        durationMonths: Long,
        price: Double,
        covered: List<String>,
        excluded: List<String>,
        claimSteps: List<String>
    ) {
        viewModelScope.launch {
            val currency = (profileState.value as? DataUiState.Success)?.data?.currency ?: "INR"
            val offsets = (profileState.value as? DataUiState.Success)?.data?.reminderOffsets ?: listOf(30L, 7L, 3L, 1L)
            val expiry = DateUtils.calculateExpiryIso(purchaseDate, durationMonths.toInt())
            val record = WarrantyRecord(
                userId = currentUserId,
                productName = productName,
                seller = seller,
                purchaseDate = purchaseDate,
                durationMonths = durationMonths,
                expiryDate = expiry,
                price = price,
                currency = currency,
                coveredItems = covered,
                excludedItems = excluded,
                claimSteps = claimSteps,
                sourceLabel = "USER_VERIFIED",
                verified = expiry.isNotBlank()
            )
            repository.addWarranty(record)
                .onSuccess { wId ->
                    if (expiry.isNotBlank()) {
                        repository.scheduleReminders("WARRANTY", wId, "$productName warranty expires", expiry, offsets)
                    }
                    _snackbarMessage.value = "Warranty saved${if (expiry.isNotBlank()) " with reminders" else ""}."
                }
                .onFailure { _snackbarMessage.value = it.localizedMessage ?: "Failed to save warranty." }
        }
    }

    fun deleteWarranty(id: String) {
        viewModelScope.launch { repository.deleteWarranty(id) }
    }

    fun addSubscriptionManual(
        name: String,
        category: String,
        price: Double,
        frequency: String,
        nextRenewalDate: String,
        paymentMethod: String,
        autopayStatus: String,
        autopayProvider: String
    ) {
        viewModelScope.launch {
            val currency = (profileState.value as? DataUiState.Success)?.data?.currency ?: "INR"
            val offsets = (profileState.value as? DataUiState.Success)?.data?.reminderOffsets ?: listOf(30L, 7L, 3L, 1L)
            val record = SubscriptionRecord(
                userId = currentUserId,
                name = name,
                category = category,
                price = price,
                currency = currency,
                frequency = frequency,
                nextRenewalDate = nextRenewalDate,
                paymentMethod = paymentMethod,
                status = "ACTIVE",
                autopayStatus = autopayStatus,
                autopayProvider = autopayProvider
            )
            repository.addSubscription(record)
                .onSuccess { sId ->
                    if (DateUtils.parseIso(nextRenewalDate) != null) {
                        repository.scheduleReminders("SUBSCRIPTION", sId, "$name renews", nextRenewalDate, offsets)
                    }
                    _snackbarMessage.value = "Subscription tracked with renewal reminders."
                }
                .onFailure { _snackbarMessage.value = it.localizedMessage ?: "Failed to save subscription." }
        }
    }

    fun updateSubscriptionAutopay(
        subscriptionId: String,
        status: String,
        autopayStatus: String,
        autopayProvider: String,
        revocationNote: String
    ) {
        viewModelScope.launch {
            repository.updateSubscriptionAutopay(subscriptionId, status, autopayStatus, autopayProvider, revocationNote)
                .onSuccess { _snackbarMessage.value = "AutoPay & cancellation status recorded." }
                .onFailure { _snackbarMessage.value = it.localizedMessage ?: "Update failed." }
        }
    }

    fun deleteSubscription(id: String) {
        viewModelScope.launch { repository.deleteSubscription(id) }
    }

    fun addPurchaseManual(
        productName: String,
        seller: String,
        category: String,
        amount: Double,
        purchaseDate: String
    ) {
        viewModelScope.launch {
            val currency = (profileState.value as? DataUiState.Success)?.data?.currency ?: "INR"
            repository.addPurchase(
                PurchaseRecord(
                    userId = currentUserId,
                    productName = productName,
                    seller = seller,
                    category = category,
                    amount = amount,
                    currency = currency,
                    purchaseDate = purchaseDate
                )
            ).onSuccess { _snackbarMessage.value = "Purchase recorded." }
                .onFailure { _snackbarMessage.value = it.localizedMessage ?: "Failed to save purchase." }
        }
    }

    fun deletePurchase(id: String) {
        viewModelScope.launch { repository.deletePurchase(id) }
    }

    fun addCustomReminder(title: String, dueDate: String, offsetDays: Long) {
        viewModelScope.launch {
            repository.scheduleReminders(
                targetType = "CUSTOM",
                targetId = "custom_${System.currentTimeMillis()}",
                title = title,
                dueDate = dueDate,
                offsets = listOf(offsetDays)
            ).onSuccess { _snackbarMessage.value = "Reminder scheduled." }
                .onFailure { _snackbarMessage.value = it.localizedMessage ?: "Failed to create reminder." }
        }
    }

    fun snoozeReminder(reminder: ReminderRecord, days: Int) {
        viewModelScope.launch {
            val newDue = DateUtils.addDaysIso(reminder.dueDate, days)
            repository.updateReminderStatus(reminder.id, "SNOOZED", newDue)
                .onSuccess { _snackbarMessage.value = "Reminder snoozed by $days day(s)." }
        }
    }

    fun completeReminder(reminderId: String) {
        viewModelScope.launch {
            repository.updateReminderStatus(reminderId, "COMPLETED")
                .onSuccess { _snackbarMessage.value = "Reminder marked completed." }
        }
    }

    fun deleteReminder(id: String) {
        viewModelScope.launch { repository.deleteReminder(id) }
    }

    // --- RAG ASSISTANT ---

    fun askAssistant(question: String) {
        val trimmed = question.trim()
        if (trimmed.isBlank() || _assistantStreamState.value.streaming) return

        val profile = (profileState.value as? DataUiState.Success)?.data
        if (profile != null && !profile.aiConsentAccepted) {
            _assistantStreamState.value = AssistantStreamState(
                errorMessage = "Enable AI document processing in Settings to use Ask Augur."
            )
            return
        }

        viewModelScope.launch {
            repository.addAssistantMessage(role = "USER", content = trimmed)
            _assistantStreamState.value = AssistantStreamState(streaming = true, partialText = "")
            try {
                val docs = (documentsState.value as? DataUiState.Success)?.data.orEmpty()
                val wars = (warrantiesState.value as? DataUiState.Success)?.data.orEmpty()
                val subs = (subscriptionsState.value as? DataUiState.Success)?.data.orEmpty()
                val purs = (purchasesState.value as? DataUiState.Success)?.data.orEmpty()

                val (answer, citations) = aiService.streamAssistantAnswer(
                    question = trimmed,
                    documents = docs,
                    warranties = wars,
                    subscriptions = subs,
                    purchases = purs,
                    onChunk = { partial ->
                        _assistantStreamState.update { it.copy(partialText = partial) }
                    }
                )
                repository.addAssistantMessage(
                    role = "ASSISTANT",
                    content = answer.ifBlank { "I couldn't generate a response right now. Please try again." },
                    citations = citations
                )
                _assistantStreamState.value = AssistantStreamState(streaming = false)
            } catch (e: TimeoutCancellationException) {
                _assistantStreamState.value = AssistantStreamState(
                    streaming = false,
                    errorMessage = "Assistant response timed out. Please try again."
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(VM_TAG, "Assistant chat failed", e)
                _assistantStreamState.value = AssistantStreamState(
                    streaming = false,
                    errorMessage = e.localizedMessage ?: "Assistant failed to respond."
                )
            }
        }
    }

    fun clearAssistantChat() {
        viewModelScope.launch {
            repository.clearAssistantHistory()
                .onSuccess { _snackbarMessage.value = "Assistant conversation cleared." }
        }
    }

    fun deleteAccountData(onDeleted: () -> Unit) {
        viewModelScope.launch {
            repository.deleteAllUserData()
                .onSuccess {
                    _snackbarMessage.value = "All cloud vault data permanently deleted."
                    onDeleted()
                }
                .onFailure {
                    _snackbarMessage.value = it.localizedMessage ?: "Failed to erase account data."
                }
        }
    }
}
