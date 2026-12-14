package com.example.data

import android.content.Context
import com.example.R
import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class AugurRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
        }
        return uid
    }

    private fun userDoc(uid: String) = db.collection("users").document(uid)

    private inline fun <T> observeCollection(
        userId: String,
        subcollection: String,
        clazz: Class<T>
    ): Flow<List<T>> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        val path = "users/$userId/$subcollection"
        emitAll(
            userDoc(userId).collection(subcollection)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(clazz, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeProfile(userId: String): Flow<UserProfile?> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        val path = "users/$userId"
        emitAll(
            userDoc(userId)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            UserProfile::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else null
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(toLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeDocuments(userId: String): Flow<List<VaultDocument>> =
        observeCollection(userId, "documents", VaultDocument::class.java)
            .map { list -> list.sortedByDescending { it.createdAt ?: Timestamp(0, 0) } }

    fun observeWarranties(userId: String): Flow<List<WarrantyRecord>> =
        observeCollection(userId, "warranties", WarrantyRecord::class.java)
            .map { list -> list.sortedBy { it.expiryDate.ifBlank { "9999-12-31" } } }

    fun observeSubscriptions(userId: String): Flow<List<SubscriptionRecord>> =
        observeCollection(userId, "subscriptions", SubscriptionRecord::class.java)
            .map { list -> list.sortedBy { it.nextRenewalDate.ifBlank { "9999-12-31" } } }

    fun observePurchases(userId: String): Flow<List<PurchaseRecord>> =
        observeCollection(userId, "purchases", PurchaseRecord::class.java)
            .map { list -> list.sortedByDescending { it.purchaseDate.ifBlank { "0000-01-01" } } }

    fun observeReminders(userId: String): Flow<List<ReminderRecord>> =
        observeCollection(userId, "reminders", ReminderRecord::class.java)
            .map { list -> list.sortedBy { it.dueDate.ifBlank { "9999-12-31" } } }

    fun observeAssistantMessages(userId: String): Flow<List<AssistantMessage>> =
        observeCollection(userId, "assistantMessages", AssistantMessage::class.java)
            .map { list -> list.sortedBy { it.createdAt ?: Timestamp(0, 0) } }

    // --- PROFILE ---

    suspend fun ensureProfileExists(displayName: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid"
        return try {
            val snap = userDoc(uid).get().await()
            if (!snap.exists()) {
                val profile = UserProfile(
                    userId = uid,
                    displayName = displayName.ifBlank { "Augur User" },
                    aiConsentAccepted = false,
                    reminderOffsets = listOf(30L, 7L, 3L, 1L),
                    currency = "INR",
                    darkModePreference = "SYSTEM"
                )
                userDoc(uid).set(profile.toCreateMap(uid)).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateProfile(
        displayName: String? = null,
        aiConsentAccepted: Boolean? = null,
        reminderOffsets: List<Long>? = null,
        currency: String? = null,
        darkModePreference: String? = null
    ): Result<Unit> {
        var path = "users/unknown"
        return try {
            val uid = requireUserId()
            path = "users/$uid"
            val updates = mutableMapOf<String, Any>("updatedAt" to FieldValue.serverTimestamp())
            displayName?.let { updates["displayName"] = it.trim().ifBlank { "Augur User" }.take(100) }
            aiConsentAccepted?.let { updates["aiConsentAccepted"] = it }
            reminderOffsets?.let { updates["reminderOffsets"] = it.distinct().sortedDescending().take(10) }
            currency?.let { updates["currency"] = it.trim().ifBlank { "INR" }.take(10) }
            darkModePreference?.let {
                if (it in listOf("SYSTEM", "LIGHT", "DARK")) {
                    updates["darkModePreference"] = it
                }
            }
            userDoc(uid).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- DOCUMENTS ---

    suspend fun createDocument(doc: VaultDocument): Result<String> {
        var path = "users/unknown/documents"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("documents").document()
            path = ref.path
            ref.set(doc.toCreateMap(uid)).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateDocumentExtraction(
        documentId: String,
        title: String,
        category: DocumentCategory,
        tags: List<String>,
        status: ExtractionStatus,
        fields: List<ExtractedField>,
        summary: String
    ): Result<Unit> {
        var path = "users/unknown/documents/$documentId"
        return try {
            val uid = requireUserId()
            require(documentId.isNotBlank()) { "Document ID required" }
            val ref = userDoc(uid).collection("documents").document(documentId)
            path = ref.path
            ref.update(
                mapOf(
                    "title" to title.trim().ifBlank { "Untitled Document" }.take(160),
                    "category" to category.name,
                    "tags" to tags.map { it.trim().take(32) }.filter { it.isNotEmpty() }.distinct().take(10),
                    "extractionStatus" to status.name,
                    "extractedFields" to fields.take(30).map { it.toMap() },
                    "summary" to summary.take(4000),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateDocumentAnalysis(
        documentId: String,
        overallConcernLevel: ConcernLevel,
        signRecommendation: SignRecommendation,
        clauses: List<AgreementClause>,
        suspiciousIndicators: List<SuspiciousIndicator>,
        summary: String
    ): Result<Unit> {
        var path = "users/unknown/documents/$documentId"
        return try {
            val uid = requireUserId()
            require(documentId.isNotBlank()) { "Document ID required" }
            val ref = userDoc(uid).collection("documents").document(documentId)
            path = ref.path
            ref.update(
                mapOf(
                    "overallConcernLevel" to overallConcernLevel.name,
                    "signRecommendation" to signRecommendation.name,
                    "clauses" to clauses.take(40).map { it.toMap() },
                    "suspiciousIndicators" to suspiciousIndicators.take(25).map { it.toMap() },
                    "summary" to summary.take(4000),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteDocument(documentId: String): Result<Unit> =
        deleteFromSubcollection("documents", documentId)

    // --- WARRANTIES ---

    suspend fun addWarranty(record: WarrantyRecord): Result<String> {
        var path = "users/unknown/warranties"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("warranties").document()
            path = ref.path
            ref.set(record.toCreateMap(uid)).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteWarranty(warrantyId: String): Result<Unit> =
        deleteFromSubcollection("warranties", warrantyId)

    // --- SUBSCRIPTIONS ---

    suspend fun addSubscription(record: SubscriptionRecord): Result<String> {
        var path = "users/unknown/subscriptions"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("subscriptions").document()
            path = ref.path
            ref.set(record.toCreateMap(uid)).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateSubscriptionAutopay(
        subscriptionId: String,
        status: String,
        autopayStatus: String,
        autopayProvider: String,
        revocationNote: String
    ): Result<Unit> {
        var path = "users/unknown/subscriptions/$subscriptionId"
        return try {
            val uid = requireUserId()
            require(subscriptionId.isNotBlank()) { "Subscription ID required" }
            val ref = userDoc(uid).collection("subscriptions").document(subscriptionId)
            path = ref.path
            ref.update(
                mapOf(
                    "status" to if (status in listOf("ACTIVE", "PAUSED", "CANCELLATION_PENDING", "CANCELLED")) status else "ACTIVE",
                    "autopayStatus" to if (autopayStatus in listOf("ENABLED", "DISABLED", "UNKNOWN")) autopayStatus else "UNKNOWN",
                    "autopayProvider" to autopayProvider.trim().take(80),
                    "revocationNote" to revocationNote.trim().take(500),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteSubscription(subscriptionId: String): Result<Unit> =
        deleteFromSubcollection("subscriptions", subscriptionId)

    // --- PURCHASES ---

    suspend fun addPurchase(record: PurchaseRecord): Result<String> {
        var path = "users/unknown/purchases"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("purchases").document()
            path = ref.path
            ref.set(record.toCreateMap(uid)).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deletePurchase(purchaseId: String): Result<Unit> =
        deleteFromSubcollection("purchases", purchaseId)

    // --- REMINDERS (Deduplicated by deterministic document ID) ---

    suspend fun scheduleReminders(
        targetType: String,
        targetId: String,
        title: String,
        dueDate: String,
        offsets: List<Long>
    ): Result<Unit> {
        if (dueDate.isBlank()) return Result.success(Unit)
        var path = "users/unknown/reminders"
        return try {
            val uid = requireUserId()
            val col = userDoc(uid).collection("reminders")
            for (offset in offsets.distinct().take(6)) {
                val safeTarget = targetId.replace(Regex("[^a-zA-Z0-9_\\-]"), "").take(40)
                val safeDate = dueDate.replace(Regex("[^0-9]"), "").take(10)
                val docId = "${targetType}_${safeTarget}_${safeDate}_${offset}".take(120)
                val ref = col.document(docId)
                path = ref.path
                val snap = ref.get().await()
                if (!snap.exists()) {
                    val record = ReminderRecord(
                        userId = uid,
                        targetType = targetType,
                        targetId = targetId.take(128),
                        title = title.take(160),
                        dueDate = dueDate.take(20),
                        offsetDays = offset.coerceIn(0L, 365L),
                        status = "SCHEDULED",
                        dedupeKey = "$targetType:$targetId:$dueDate:$offset"
                    )
                    ref.set(record.toCreateMap(uid)).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateReminderStatus(
        reminderId: String,
        newStatus: String,
        newDueDate: String? = null
    ): Result<Unit> {
        var path = "users/unknown/reminders/$reminderId"
        return try {
            val uid = requireUserId()
            require(reminderId.isNotBlank()) { "Reminder ID required" }
            val ref = userDoc(uid).collection("reminders").document(reminderId)
            path = ref.path
            val updates = mutableMapOf<String, Any>(
                "status" to newStatus,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (newDueDate != null) {
                updates["dueDate"] = newDueDate.take(20)
            }
            ref.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteReminder(reminderId: String): Result<Unit> =
        deleteFromSubcollection("reminders", reminderId)

    // --- ASSISTANT MESSAGES ---

    suspend fun addAssistantMessage(
        role: String,
        content: String,
        citations: List<DocumentCitation> = emptyList()
    ): Result<String> {
        var path = "users/unknown/assistantMessages"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("assistantMessages").document()
            path = ref.path
            val msg = AssistantMessage(
                userId = uid,
                role = role,
                content = content,
                citations = citations
            )
            ref.set(msg.toCreateMap(uid)).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun clearAssistantHistory(): Result<Unit> {
        var path = "users/unknown/assistantMessages"
        return try {
            val uid = requireUserId()
            val col = userDoc(uid).collection("assistantMessages")
            path = col.path
            val snap = col.get().await()
            for (doc in snap.documents) {
                doc.reference.delete().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- HARD DELETE ALL USER DATA (DPDP Right to Erasure) ---

    suspend fun deleteAllUserData(): Result<Unit> {
        var path = "users/unknown"
        return try {
            val uid = requireUserId()
            path = "users/$uid"
            val subcollections = listOf(
                "documents",
                "warranties",
                "subscriptions",
                "purchases",
                "reminders",
                "assistantMessages"
            )
            for (sub in subcollections) {
                val snap = userDoc(uid).collection(sub).get().await()
                for (doc in snap.documents) {
                    doc.reference.delete().await()
                }
            }
            userDoc(uid).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    private suspend fun deleteFromSubcollection(subcollection: String, id: String): Result<Unit> {
        var path = "users/unknown/$subcollection/$id"
        return try {
            val uid = requireUserId()
            require(id.isNotBlank()) { "Document ID required for delete" }
            val ref = userDoc(uid).collection(subcollection).document(id)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
