package com.example.data.repository

import android.content.Context
import android.util.Log
import com.example.BuildConfig
import com.example.R
import com.example.core.calc.BillingCalculator
import com.example.core.firebase.OperationType
import com.example.core.firebase.handleFirestoreError
import com.example.core.model.BillItemDraft
import com.example.core.model.InvoiceItemRecord
import com.example.core.model.InvoiceRecord
import com.example.core.model.OrderStatus
import com.example.core.model.PublicSettings
import com.example.core.model.UserProfile
import com.example.core.model.UserRole
import com.example.core.model.UserStatus
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.PersistentCacheSettings
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

class BillingRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) {
    constructor(context: Context) : this(createConfiguredFirestore(context))

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("Google se login karna zaroori hai.")
    }

    suspend fun ensureUserProfile(user: FirebaseUser): Result<UserProfile> {
        val uid = user.uid
        val docPath = "users/$uid"
        return try {
            val docRef = db.collection("users").document(uid)
            val existing = docRef.get().await()
            val email = user.email.orEmpty().trim().lowercase()
            val displayName = user.displayName.orEmpty().trim().ifBlank {
                email.substringBefore("@").ifBlank { "MOLVI User" }
            }.take(80)
            val photoUrl = user.photoUrl?.toString().orEmpty().take(500)
            val isBootstrappedOwner = email.equals(BuildConfig.OWNER_EMAIL, ignoreCase = true) && user.isEmailVerified

            if (!existing.exists()) {
                val role = if (isBootstrappedOwner) UserRole.OWNER.name else UserRole.USER.name
                val payload = mapOf(
                    "uid" to uid,
                    "email" to email,
                    "displayName" to displayName,
                    "photoUrl" to photoUrl,
                    "role" to role,
                    "status" to UserStatus.ACTIVE.name,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
                val created = docRef.get().await().toObject(
                    UserProfile::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ) ?: UserProfile(id = uid, uid = uid, email = email, displayName = displayName, photoUrl = photoUrl, role = role)
                Result.success(created)
            } else {
                val updates = mutableMapOf<String, Any>(
                    "displayName" to displayName,
                    "photoUrl" to photoUrl,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.update(updates).await()
                val profile = existing.toObject(
                    UserProfile::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ) ?: UserProfile(id = uid, uid = uid, email = email, displayName = displayName, photoUrl = photoUrl)
                Result.success(profile)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        require(userId.isNotBlank()) { "User ID khali nahi ho sakti." }
        val path = "users/$userId"
        emitAll(
            db.collection("users").document(userId)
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
                    if (auth.currentUser?.uid == userId) {
                        handleFirestoreError(firestoreError ?: error, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun requestStaffAccess(userId: String): Result<Unit> {
        val docPath = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Sirf apni profile update ki ja sakti hai." }
            db.collection("users").document(uid)
                .update(
                    mapOf(
                        "status" to UserStatus.PENDING.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    fun observePublicSettings(): Flow<PublicSettings> {
        val path = "settings/public"
        return db.collection("settings").document("public")
            .snapshots()
            .map { snapshot ->
                if (snapshot.exists()) {
                    snapshot.toObject(
                        PublicSettings::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ) ?: PublicSettings.DEFAULT
                } else {
                    PublicSettings.DEFAULT
                }
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                if (auth.currentUser != null) {
                    handleFirestoreError(firestoreError ?: error, OperationType.GET, path)
                }
                emit(PublicSettings.DEFAULT)
            }
    }

    fun observeUserInvoices(userId: String): Flow<List<InvoiceRecord>> = flow {
        require(userId.isNotBlank()) { "User ID zaroori hai." }
        val path = "users/$userId/invoices"
        emitAll(
            db.collection("users").document(userId).collection("invoices")
                .whereEqualTo("deletedFlag", false)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        InvoiceRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.seconds ?: Long.MAX_VALUE }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == userId) {
                        handleFirestoreError(firestoreError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun getInvoiceItems(userId: String, invoiceId: String): Result<List<InvoiceItemRecord>> {
        val path = "users/$userId/invoices/$invoiceId/items"
        return try {
            requireUserId()
            val snapshot = db.collection("users").document(userId)
                .collection("invoices").document(invoiceId)
                .collection("items")
                .get()
                .await()
            val list = snapshot.toObjects(
                InvoiceItemRecord::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ).sortedBy { it.sortOrder }
            Result.success(list)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    suspend fun allocateNextInvoiceNumber(): Result<String> {
        val path = "counters/invoice"
        return try {
            requireUserId()
            val counterRef = db.collection("counters").document("invoice")
            val nextNumber = db.runTransaction { transaction ->
                val snapshot = transaction.get(counterRef)
                val next = if (!snapshot.exists()) {
                    1L
                } else {
                    (snapshot.getLong("lastNumber") ?: 0L) + 1L
                }
                transaction.set(
                    counterRef,
                    mapOf(
                        "lastNumber" to next,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                next
            }.await()
            Result.success(String.format("INV-%04d", nextNumber))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun saveInvoice(
        existingInvoice: InvoiceRecord?,
        invoiceIdOverride: String?,
        customerName: String,
        customerMobile: String,
        billDate: String,
        items: List<BillItemDraft>,
        advanceAmount: Double,
        isDraft: Boolean,
        isOnline: Boolean
    ): Result<Pair<InvoiceRecord, List<InvoiceItemRecord>>> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }

        val targetUserId = existingInvoice?.userId?.takeIf { it.isNotBlank() } ?: uid
        val invoiceId = existingInvoice?.id?.takeIf { it.isNotBlank() }
            ?: invoiceIdOverride?.takeIf { it.isNotBlank() }
            ?: UUID.randomUUID().toString().replace("-", "").take(20)
        val docPath = "users/$targetUserId/invoices/$invoiceId"

        return try {
            val totals = BillingCalculator.computeInvoiceTotals(items, advanceAmount)
            val needsOfficialNumber = !isDraft && (
                existingInvoice == null ||
                    existingInvoice.invoiceNumber.isBlank() ||
                    existingInvoice.invoiceNumber.startsWith("DRAFT-") ||
                    existingInvoice.pendingNumberFlag
                )

            var assignedNumber = existingInvoice?.invoiceNumber.orEmpty()
            var pendingNumber = existingInvoice?.pendingNumberFlag ?: false

            if (isDraft) {
                if (assignedNumber.isBlank()) {
                    assignedNumber = "DRAFT-${invoiceId.take(6).uppercase()}"
                }
                pendingNumber = true
            } else if (needsOfficialNumber) {
                if (isOnline) {
                    val numRes = allocateNextInvoiceNumber()
                    if (numRes.isSuccess) {
                        assignedNumber = numRes.getOrThrow()
                        pendingNumber = false
                    } else {
                        assignedNumber = "DRAFT-${invoiceId.take(6).uppercase()}"
                        pendingNumber = true
                    }
                } else {
                    assignedNumber = "DRAFT-${invoiceId.take(6).uppercase()}"
                    pendingNumber = true
                }
            }

            val invoiceRef = db.collection("users").document(targetUserId)
                .collection("invoices").document(invoiceId)

            val safeName = customerName.trim().take(100)
            val safeMobile = customerMobile.trim().take(30)
            val safeDate = billDate.trim().take(30)
            val ownerEmail = existingInvoice?.ownerEmail?.takeIf { it.isNotBlank() }
                ?: auth.currentUser?.email.orEmpty().lowercase()

            val batch = db.batch()
            if (existingInvoice == null) {
                val createMap = mapOf(
                    "userId" to targetUserId,
                    "ownerEmail" to ownerEmail,
                    "invoiceNumber" to assignedNumber,
                    "customerName" to safeName,
                    "customerMobile" to safeMobile,
                    "billDate" to safeDate,
                    "itemCount" to items.size.toLong(),
                    "totalTFit" to totals.totalTFit,
                    "totalAmount" to totals.totalAmount,
                    "advanceAmount" to totals.advanceAmount,
                    "balanceAmount" to totals.balanceAmount,
                    "paymentStatus" to totals.paymentStatus.name,
                    "orderStatus" to OrderStatus.NAYA.name,
                    "draftFlag" to isDraft,
                    "pendingNumberFlag" to pendingNumber,
                    "deletedFlag" to false,
                    "notes" to "",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                batch.set(invoiceRef, createMap)
            } else {
                val updateMap = mapOf(
                    "invoiceNumber" to assignedNumber,
                    "customerName" to safeName,
                    "customerMobile" to safeMobile,
                    "billDate" to safeDate,
                    "itemCount" to items.size.toLong(),
                    "totalTFit" to totals.totalTFit,
                    "totalAmount" to totals.totalAmount,
                    "advanceAmount" to totals.advanceAmount,
                    "balanceAmount" to totals.balanceAmount,
                    "paymentStatus" to totals.paymentStatus.name,
                    "draftFlag" to isDraft,
                    "pendingNumberFlag" to pendingNumber,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                batch.update(invoiceRef, updateMap)
            }

            val itemsCol = invoiceRef.collection("items")
            val existingItemsSnap = if (existingInvoice != null) {
                try {
                    itemsCol.get().await().documents
                } catch (_: Exception) {
                    emptyList()
                }
            } else emptyList()

            val newItemIds = mutableSetOf<String>()
            val savedItems = items.mapIndexed { index, draft ->
                val itemId = "item_${index}_${draft.localId.replace("-", "").take(8)}"
                newItemIds.add(itemId)
                val calc = BillingCalculator.computeDraftItem(draft)
                val h = draft.heightText.toDoubleOrNull() ?: 0.0
                val l = draft.lengthText.toDoubleOrNull() ?: 0.0
                val q = (draft.qtyText.toIntOrNull() ?: 1).coerceAtLeast(1).toLong()
                val r = (draft.rateText.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0)
                val itemMap = mapOf(
                    "userId" to targetUserId,
                    "invoiceId" to invoiceId,
                    "sortOrder" to index.toLong(),
                    "designNo" to draft.designNo.trim().take(50),
                    "height" to h,
                    "length" to l,
                    "gauge" to draft.gauge.trim().take(20),
                    "qty" to q,
                    "rate" to r,
                    "ft" to calc.ft,
                    "tFit" to calc.tFit,
                    "total" to calc.total,
                    "photoUri" to draft.photoUri.take(500),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                batch.set(itemsCol.document(itemId), itemMap)
                InvoiceItemRecord(
                    id = itemId,
                    userId = targetUserId,
                    invoiceId = invoiceId,
                    sortOrder = index.toLong(),
                    designNo = draft.designNo.trim(),
                    height = h,
                    length = l,
                    gauge = draft.gauge.trim(),
                    qty = q,
                    rate = r,
                    ft = calc.ft,
                    tFit = calc.tFit,
                    total = calc.total,
                    photoUri = draft.photoUri
                )
            }

            existingItemsSnap.forEach { oldDoc ->
                if (oldDoc.id !in newItemIds) {
                    batch.delete(oldDoc.reference)
                }
            }

            // Fire-and-forget commit when offline so offline autosave returns immediately from local cache,
            // while still awaiting normally when online.
            val commitTask = batch.commit()
            if (isOnline) {
                commitTask.await()
            }

            val savedRecord = InvoiceRecord(
                id = invoiceId,
                userId = targetUserId,
                ownerEmail = ownerEmail,
                invoiceNumber = assignedNumber,
                customerName = safeName,
                customerMobile = safeMobile,
                billDate = safeDate,
                itemCount = items.size.toLong(),
                totalTFit = totals.totalTFit,
                totalAmount = totals.totalAmount,
                advanceAmount = totals.advanceAmount,
                balanceAmount = totals.balanceAmount,
                paymentStatus = totals.paymentStatus.name,
                orderStatus = existingInvoice?.orderStatus ?: OrderStatus.NAYA.name,
                draftFlag = isDraft,
                pendingNumberFlag = pendingNumber,
                deletedFlag = false,
                createdAt = existingInvoice?.createdAt
            )
            Result.success(savedRecord to savedItems)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun syncPendingInvoices(userId: String): Result<Int> {
        val path = "users/$userId/invoices"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            db.waitForPendingWrites().await()
            val pendingSnap = db.collection("users").document(uid)
                .collection("invoices")
                .whereEqualTo("pendingNumberFlag", true)
                .get()
                .await()
            var syncedCount = 0
            pendingSnap.documents.forEach { doc ->
                val isDraft = doc.getBoolean("draftFlag") ?: false
                if (!isDraft) {
                    val numberResult = allocateNextInvoiceNumber()
                    if (numberResult.isSuccess) {
                        doc.reference.update(
                            mapOf(
                                "invoiceNumber" to numberResult.getOrThrow(),
                                "pendingNumberFlag" to false,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                        syncedCount++
                    }
                }
            }
            Result.success(syncedCount)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("BillingRepo", "Sync pending invoices warning: ${e.message}")
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun flushPendingWrites(): Result<Unit> {
        return try {
            db.waitForPendingWrites().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun softDeleteInvoice(userId: String, invoiceId: String): Result<Unit> {
        val path = "users/$userId/invoices/$invoiceId"
        return try {
            val uid = requireUserId()
            db.collection("users").document(userId)
                .collection("invoices").document(invoiceId)
                .update(
                    mapOf(
                        "deletedFlag" to true,
                        "deletedBy" to uid,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    companion object {
        @Volatile
        private var firestoreConfigured = false

        fun createConfiguredFirestore(context: Context): FirebaseFirestore {
            val dbId = context.applicationContext.getString(R.string.firestore_database_id)
            val firestore = FirebaseFirestore.getInstance(dbId)
            if (!firestoreConfigured) {
                synchronized(this) {
                    if (!firestoreConfigured) {
                        try {
                            val settings = com.google.firebase.firestore.FirebaseFirestoreSettings.Builder()
                                .setLocalCacheSettings(PersistentCacheSettings.newBuilder().build())
                                .build()
                            firestore.firestoreSettings = settings
                        } catch (_: Exception) {
                            // Settings already applied before first use
                        }
                        firestoreConfigured = true
                    }
                }
            }
            return firestore
        }
    }
}
