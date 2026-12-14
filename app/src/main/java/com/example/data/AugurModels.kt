package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class DocumentCategory(val label: String) {
    AGREEMENT("Agreement"),
    WARRANTY("Warranty"),
    INVOICE("Invoice"),
    SUBSCRIPTION("Subscription"),
    INSURANCE("Insurance"),
    ID_CARD("ID Card"),
    OTHER("Other");

    companion object {
        fun fromRaw(raw: String): DocumentCategory =
            entries.firstOrNull { it.name.equals(raw.trim(), ignoreCase = true) } ?: OTHER
    }
}

enum class ConcernLevel(val label: String, val severityRank: Int) {
    NONE("Not assessed", 0),
    LOW("Low concern", 1),
    MODERATE("Moderate concern", 2),
    HIGH("High concern", 3),
    PROFESSIONAL_REVIEW("Professional review recommended", 4);

    companion object {
        fun fromRaw(raw: String): ConcernLevel =
            entries.firstOrNull { it.name.equals(raw.trim(), ignoreCase = true) } ?: NONE
    }
}

enum class SignRecommendation(val headline: String, val guidance: String) {
    NONE("Pending Analysis", "Run the Agreement Analyser to inspect clauses and potential concerns."),
    APPEARS_STANDARD(
        "Appears Generally Standard",
        "No unusual red-flag clauses stood out in this preliminary check, though you should still verify dates, amounts, and party details."
    ),
    NEGOTIATE_BEFORE_SIGNING(
        "Clarify & Negotiate Before Signing",
        "One or more clauses deserve clarification or written revision before you sign. Review the suggested questions below."
    ),
    SEEK_LEGAL_REVIEW(
        "Consider Professional Legal Review",
        "High-impact obligations, penalties, or restrictive terms were detected. Consider consulting a qualified advocate before signing."
    );

    companion object {
        fun fromRaw(raw: String): SignRecommendation =
            entries.firstOrNull { it.name.equals(raw.trim(), ignoreCase = true) } ?: NONE
    }
}

enum class ExtractionStatus(val label: String) {
    PENDING_REVIEW("Needs Review"),
    VERIFIED("Verified"),
    CORRECTED("Corrected");

    companion object {
        fun fromRaw(raw: String): ExtractionStatus =
            entries.firstOrNull { it.name.equals(raw.trim(), ignoreCase = true) } ?: PENDING_REVIEW
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val aiConsentAccepted: Boolean = false,
    val reminderOffsets: List<Long> = listOf(30L, 7L, 3L, 1L),
    val currency: String = "INR",
    val darkModePreference: String = "SYSTEM",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(uid: String): Map<String, Any> = mapOf(
        "userId" to uid,
        "displayName" to displayName.trim().ifBlank { "Augur User" }.take(100),
        "aiConsentAccepted" to aiConsentAccepted,
        "reminderOffsets" to reminderOffsets.take(10),
        "currency" to currency.trim().ifBlank { "INR" }.take(10),
        "darkModePreference" to if (darkModePreference in listOf("SYSTEM", "LIGHT", "DARK")) darkModePreference else "SYSTEM",
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class ExtractedField(
    val key: String = "",
    val value: String = "",
    val confidence: Double = 0.0,
    val sourcePage: Long = 1L,
    val uncertain: Boolean = false
) {
    fun toMap(): Map<String, Any> = mapOf(
        "key" to key.trim().take(80),
        "value" to value.trim().take(400),
        "confidence" to confidence.coerceIn(0.0, 1.0),
        "sourcePage" to sourcePage.coerceAtLeast(1L),
        "uncertain" to uncertain
    )
}

@Keep
@IgnoreExtraProperties
data class AgreementClause(
    val clauseNumber: String = "",
    val page: Long = 1L,
    val originalText: String = "",
    val plainExplanation: String = "",
    val concernLevel: String = ConcernLevel.LOW.name,
    val whyConcerning: String = "",
    val consequences: String = "",
    val suggestedQuestion: String = "",
    val reviewed: Boolean = false
) {
    fun toMap(): Map<String, Any> = mapOf(
        "clauseNumber" to clauseNumber.trim().take(40),
        "page" to page.coerceAtLeast(1L),
        "originalText" to originalText.trim().take(1200),
        "plainExplanation" to plainExplanation.trim().take(800),
        "concernLevel" to ConcernLevel.fromRaw(concernLevel).name,
        "whyConcerning" to whyConcerning.trim().take(600),
        "consequences" to consequences.trim().take(600),
        "suggestedQuestion" to suggestedQuestion.trim().take(400),
        "reviewed" to reviewed
    )
}

@Keep
@IgnoreExtraProperties
data class SuspiciousIndicator(
    val indicator: String = "",
    val exactText: String = "",
    val reason: String = "",
    val implication: String = "",
    val verificationStep: String = "",
    val severity: String = ConcernLevel.MODERATE.name
) {
    fun toMap(): Map<String, Any> = mapOf(
        "indicator" to indicator.trim().take(140),
        "exactText" to exactText.trim().take(500),
        "reason" to reason.trim().take(500),
        "implication" to implication.trim().take(500),
        "verificationStep" to verificationStep.trim().take(500),
        "severity" to ConcernLevel.fromRaw(severity).name
    )
}

@Keep
@IgnoreExtraProperties
data class VaultDocument(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val category: String = DocumentCategory.OTHER.name,
    val tags: List<String> = emptyList(),
    val sourceType: String = "TEXT",
    val rawText: String = "",
    val summary: String = "",
    val extractionStatus: String = ExtractionStatus.PENDING_REVIEW.name,
    val extractedFields: List<ExtractedField> = emptyList(),
    val overallConcernLevel: String = ConcernLevel.NONE.name,
    val signRecommendation: String = SignRecommendation.NONE.name,
    val clauses: List<AgreementClause> = emptyList(),
    val suspiciousIndicators: List<SuspiciousIndicator> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(uid: String): Map<String, Any> = mapOf(
        "userId" to uid,
        "title" to title.trim().ifBlank { "Untitled Document" }.take(160),
        "category" to DocumentCategory.fromRaw(category).name,
        "tags" to tags.map { it.trim().take(32) }.filter { it.isNotEmpty() }.distinct().take(10),
        "sourceType" to if (sourceType in listOf("IMAGE", "PDF", "TEXT")) sourceType else "TEXT",
        "rawText" to rawText.take(60000),
        "summary" to summary.take(4000),
        "extractionStatus" to ExtractionStatus.fromRaw(extractionStatus).name,
        "extractedFields" to extractedFields.take(30).map { it.toMap() },
        "overallConcernLevel" to ConcernLevel.fromRaw(overallConcernLevel).name,
        "signRecommendation" to SignRecommendation.fromRaw(signRecommendation).name,
        "clauses" to clauses.take(40).map { it.toMap() },
        "suspiciousIndicators" to suspiciousIndicators.take(25).map { it.toMap() },
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class WarrantyRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val documentId: String = "",
    val productName: String = "",
    val seller: String = "",
    val purchaseDate: String = "",
    val durationMonths: Long = 12L,
    val expiryDate: String = "",
    val price: Double = 0.0,
    val currency: String = "INR",
    val coveredItems: List<String> = emptyList(),
    val excludedItems: List<String> = emptyList(),
    val claimSteps: List<String> = emptyList(),
    val sourceLabel: String = "DOCUMENT",
    val verified: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(uid: String): Map<String, Any> = mapOf(
        "userId" to uid,
        "documentId" to documentId.take(128),
        "productName" to productName.trim().ifBlank { "Product Warranty" }.take(140),
        "seller" to seller.trim().take(140),
        "purchaseDate" to purchaseDate.trim().take(20),
        "durationMonths" to durationMonths.coerceIn(0L, 600L),
        "expiryDate" to expiryDate.trim().take(20),
        "price" to price.coerceIn(0.0, 100_000_000.0),
        "currency" to currency.trim().ifBlank { "INR" }.take(10),
        "coveredItems" to coveredItems.map { it.trim().take(140) }.filter { it.isNotEmpty() }.take(25),
        "excludedItems" to excludedItems.map { it.trim().take(140) }.filter { it.isNotEmpty() }.take(25),
        "claimSteps" to claimSteps.map { it.trim().take(200) }.filter { it.isNotEmpty() }.take(15),
        "sourceLabel" to if (sourceLabel in listOf("DOCUMENT", "USER_VERIFIED", "EXTERNAL_REFERENCE")) sourceLabel else "DOCUMENT",
        "verified" to verified,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class SubscriptionRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val documentId: String = "",
    val name: String = "",
    val category: String = "General",
    val price: Double = 0.0,
    val currency: String = "INR",
    val frequency: String = "MONTHLY",
    val nextRenewalDate: String = "",
    val paymentMethod: String = "",
    val status: String = "ACTIVE",
    val autopayStatus: String = "UNKNOWN",
    val autopayProvider: String = "",
    val revocationNote: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(uid: String): Map<String, Any> = mapOf(
        "userId" to uid,
        "documentId" to documentId.take(128),
        "name" to name.trim().ifBlank { "Subscription" }.take(120),
        "category" to category.trim().ifBlank { "General" }.take(60),
        "price" to price.coerceIn(0.0, 10_000_000.0),
        "currency" to currency.trim().ifBlank { "INR" }.take(10),
        "frequency" to if (frequency in listOf("WEEKLY", "MONTHLY", "QUARTERLY", "YEARLY")) frequency else "MONTHLY",
        "nextRenewalDate" to nextRenewalDate.trim().take(20),
        "paymentMethod" to paymentMethod.trim().take(80),
        "status" to if (status in listOf("ACTIVE", "PAUSED", "CANCELLATION_PENDING", "CANCELLED")) status else "ACTIVE",
        "autopayStatus" to if (autopayStatus in listOf("ENABLED", "DISABLED", "UNKNOWN")) autopayStatus else "UNKNOWN",
        "autopayProvider" to autopayProvider.trim().take(80),
        "revocationNote" to revocationNote.trim().take(500),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class PurchaseRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val documentId: String = "",
    val linkedWarrantyId: String = "",
    val productName: String = "",
    val seller: String = "",
    val category: String = "General",
    val amount: Double = 0.0,
    val currency: String = "INR",
    val purchaseDate: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(uid: String): Map<String, Any> = mapOf(
        "userId" to uid,
        "documentId" to documentId.take(128),
        "linkedWarrantyId" to linkedWarrantyId.take(128),
        "productName" to productName.trim().ifBlank { "Purchase" }.take(140),
        "seller" to seller.trim().take(140),
        "category" to category.trim().ifBlank { "General" }.take(60),
        "amount" to amount.coerceIn(0.0, 100_000_000.0),
        "currency" to currency.trim().ifBlank { "INR" }.take(10),
        "purchaseDate" to purchaseDate.trim().take(20),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class ReminderRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val targetType: String = "CUSTOM",
    val targetId: String = "",
    val title: String = "",
    val dueDate: String = "",
    val offsetDays: Long = 7L,
    val status: String = "SCHEDULED",
    val dedupeKey: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(uid: String): Map<String, Any> = mapOf(
        "userId" to uid,
        "targetType" to if (targetType in listOf("WARRANTY", "SUBSCRIPTION", "AGREEMENT", "DOCUMENT", "CUSTOM")) targetType else "CUSTOM",
        "targetId" to targetId.take(128),
        "title" to title.trim().ifBlank { "Reminder" }.take(160),
        "dueDate" to dueDate.trim().take(20),
        "offsetDays" to offsetDays.coerceIn(0L, 365L),
        "status" to if (status in listOf("SCHEDULED", "SNOOZED", "COMPLETED", "DISMISSED")) status else "SCHEDULED",
        "dedupeKey" to dedupeKey.trim().ifBlank { "${targetType}_${targetId}_${dueDate}_${offsetDays}" }.take(200),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class DocumentCitation(
    val documentId: String = "",
    val documentTitle: String = "",
    val page: Long = 1L,
    val clauseRef: String = ""
) {
    fun toMap(): Map<String, Any> = mapOf(
        "documentId" to documentId.take(128),
        "documentTitle" to documentTitle.take(160),
        "page" to page.coerceAtLeast(1L),
        "clauseRef" to clauseRef.take(80)
    )
}

@Keep
@IgnoreExtraProperties
data class AssistantMessage(
    @DocumentId val id: String = "",
    val userId: String = "",
    val role: String = "USER",
    val content: String = "",
    val citations: List<DocumentCitation> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    fun toCreateMap(uid: String): Map<String, Any> = mapOf(
        "userId" to uid,
        "role" to if (role in listOf("USER", "ASSISTANT")) role else "USER",
        "content" to content.trim().ifBlank { " " }.take(12000),
        "citations" to citations.take(15).map { it.toMap() },
        "createdAt" to FieldValue.serverTimestamp()
    )
}
