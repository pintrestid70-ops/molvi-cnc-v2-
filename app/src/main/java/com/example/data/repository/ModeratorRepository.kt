package com.example.data.repository

import android.content.Context
import com.example.core.calc.BillingCalculator
import com.example.core.firebase.OperationType
import com.example.core.firebase.handleFirestoreError
import com.example.core.model.AuditLogEntry
import com.example.core.model.InvoiceRecord
import com.example.core.model.OrderStatus
import com.example.core.model.PublicSettings
import com.example.core.model.UserProfile
import com.example.core.model.UserRole
import com.example.core.model.UserStatus
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class ModeratorRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) {
    constructor(context: Context) : this(BillingRepository.createConfiguredFirestore(context))

    private fun requireActorUid(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("Moderator login zaroori hai.")
    }

    fun observeAllInvoices(): Flow<List<InvoiceRecord>> = flow {
        requireActorUid()
        val path = "collectionGroup/invoices"
        emitAll(
            db.collectionGroup("invoices")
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
                    if (auth.currentUser != null) {
                        handleFirestoreError(firestoreError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeAllUsers(): Flow<List<UserProfile>> = flow {
        requireActorUid()
        val path = "users"
        emitAll(
            db.collection("users")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        UserProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { it.email }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser != null) {
                        handleFirestoreError(firestoreError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeAuditLogs(): Flow<List<AuditLogEntry>> = flow {
        requireActorUid()
        val path = "audit_logs"
        emitAll(
            db.collection("audit_logs")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(200)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        AuditLogEntry::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser != null) {
                        handleFirestoreError(firestoreError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun updateOrderStatus(
        invoice: InvoiceRecord,
        newStatus: OrderStatus,
        actor: UserProfile
    ): Result<Unit> {
        val path = "users/${invoice.userId}/invoices/${invoice.id}"
        return try {
            requireActorUid()
            db.collection("users").document(invoice.userId)
                .collection("invoices").document(invoice.id)
                .update(
                    mapOf(
                        "orderStatus" to newStatus.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            logAction(actor, "ORDER_STATUS", path, "${invoice.invoiceNumber}: ${newStatus.romanLabel}")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun recordPayment(
        invoice: InvoiceRecord,
        newAdvanceAmount: Double,
        actor: UserProfile
    ): Result<Unit> {
        val path = "users/${invoice.userId}/invoices/${invoice.id}"
        return try {
            requireActorUid()
            val clampedAdvance = BillingCalculator.round2(newAdvanceAmount.coerceIn(0.0, invoice.totalAmount))
            val balance = BillingCalculator.round2((invoice.totalAmount - clampedAdvance).coerceAtLeast(0.0))
            val paymentStatus = BillingCalculator.derivePaymentStatus(invoice.totalAmount, clampedAdvance)
            db.collection("users").document(invoice.userId)
                .collection("invoices").document(invoice.id)
                .update(
                    mapOf(
                        "advanceAmount" to clampedAdvance,
                        "balanceAmount" to balance,
                        "paymentStatus" to paymentStatus.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            logAction(
                actor,
                "PAYMENT_RECORDED",
                path,
                "${invoice.invoiceNumber}: Advance $clampedAdvance, Status ${paymentStatus.label}"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun setRecycleBinState(
        invoice: InvoiceRecord,
        deleted: Boolean,
        actor: UserProfile
    ): Result<Unit> {
        val path = "users/${invoice.userId}/invoices/${invoice.id}"
        return try {
            val actorUid = requireActorUid()
            val updates = mutableMapOf<String, Any>(
                "deletedFlag" to deleted,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (deleted) {
                updates["deletedBy"] = actorUid
            }
            db.collection("users").document(invoice.userId)
                .collection("invoices").document(invoice.id)
                .update(updates).await()
            logAction(
                actor,
                if (deleted) "SOFT_DELETE_BILL" else "RESTORE_BILL",
                path,
                "${invoice.invoiceNumber} (${invoice.customerName})"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun permanentlyDeleteInvoice(
        invoice: InvoiceRecord,
        actor: UserProfile
    ): Result<Unit> {
        val path = "users/${invoice.userId}/invoices/${invoice.id}"
        return try {
            requireActorUid()
            val invoiceRef = db.collection("users").document(invoice.userId)
                .collection("invoices").document(invoice.id)
            val itemsSnap = invoiceRef.collection("items").get().await()
            val batch = db.batch()
            itemsSnap.documents.forEach { batch.delete(it.reference) }
            batch.delete(invoiceRef)
            batch.commit().await()
            logAction(actor, "PERMANENT_DELETE_BILL", path, "${invoice.invoiceNumber} deleted permanently")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun updateUserAccess(
        targetUser: UserProfile,
        newRole: UserRole,
        newStatus: UserStatus,
        actor: UserProfile
    ): Result<Unit> {
        val path = "users/${targetUser.uid}"
        return try {
            requireActorUid()
            db.collection("users").document(targetUser.uid)
                .update(
                    mapOf(
                        "role" to newRole.name,
                        "status" to newStatus.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            logAction(
                actor,
                "USER_ACCESS_UPDATE",
                path,
                "${targetUser.email} -> Role: ${newRole.label}, Status: ${newStatus.label}"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun savePublicSettings(
        settings: PublicSettings,
        actor: UserProfile,
        isReset: Boolean = false
    ): Result<Unit> {
        val path = "settings/public"
        return try {
            requireActorUid()
            val payload = mapOf(
                "appName" to settings.appName.trim().ifBlank { "MOLVI CNC" }.take(60),
                "logoUrl" to settings.logoUrl.trim().take(500),
                "heroTitle" to settings.heroTitle.trim().take(120),
                "heroSubtitle" to settings.heroSubtitle.trim().take(300),
                "howItWorksTitle" to settings.howItWorksTitle.trim().take(100),
                "howItWorksStep1" to settings.howItWorksStep1.trim().take(200),
                "howItWorksStep2" to settings.howItWorksStep2.trim().take(200),
                "howItWorksStep3" to settings.howItWorksStep3.trim().take(200),
                "billFormTitle" to settings.billFormTitle.trim().take(100),
                "step1Title" to settings.step1Title.trim().take(100),
                "step2Title" to settings.step2Title.trim().take(100),
                "step3Title" to settings.step3Title.trim().take(100),
                "createBillBtnLabel" to settings.createBillBtnLabel.trim().take(60),
                "dashboardBtnLabel" to settings.dashboardBtnLabel.trim().take(60),
                "newBillBtnLabel" to settings.newBillBtnLabel.trim().take(60),
                "addItemBtnLabel" to settings.addItemBtnLabel.trim().take(60),
                "footerShopName" to settings.footerShopName.trim().take(100),
                "footerPhone" to settings.footerPhone.trim().take(40),
                "footerAddress" to settings.footerAddress.trim().take(200),
                "billHeader" to settings.billHeader.trim().take(160),
                "billFooter" to settings.billFooter.trim().take(200),
                "billTerms" to settings.billTerms.trim().take(400),
                "currency" to settings.currency.trim().ifBlank { "Rs." }.take(10),
                "defaultRate" to settings.defaultRate.coerceAtLeast(0.0),
                "gauges" to settings.gauges.take(30),
                "gaugeRates" to settings.gaugeRates,
                "heroVisible" to settings.heroVisible,
                "howItWorksVisible" to settings.howItWorksVisible,
                "photoUploadVisible" to settings.photoUploadVisible,
                "footerVisible" to settings.footerVisible,
                "primaryColorHex" to settings.primaryColorHex.trim().take(12),
                "accentColorHex" to settings.accentColorHex.trim().take(12),
                "headerColorHex" to settings.headerColorHex.trim().take(12),
                "announcementBanner" to settings.announcementBanner.trim().take(300),
                "maintenanceEnabled" to settings.maintenanceEnabled,
                "maintenanceMessage" to settings.maintenanceMessage.trim().take(300),
                "aiModelName" to settings.aiModelName.trim().ifBlank { "gemini-4-hydrogen" }.take(60),
                "updatedBy" to actor.email,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("settings").document("public").set(payload).await()
            logAction(
                actor,
                if (isReset) "RESET_APP_CONTROL" else "SAVE_APP_CONTROL",
                path,
                if (isReset) "App Control default par reset kiya gaya" else "App Control settings save ki gayein (${settings.appName})"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    private suspend fun logAction(
        actor: UserProfile,
        action: String,
        targetPath: String,
        summary: String
    ) {
        val logRef = db.collection("audit_logs").document()
        val payload = mapOf(
            "actorUid" to actor.uid,
            "actorEmail" to actor.email.take(120),
            "actorRole" to actor.role.take(20),
            "action" to action.take(60),
            "targetPath" to targetPath.take(200),
            "summary" to summary.take(300),
            "createdAt" to FieldValue.serverTimestamp()
        )
        try {
            logRef.set(payload).await()
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, logRef.path)
        }
    }
}
