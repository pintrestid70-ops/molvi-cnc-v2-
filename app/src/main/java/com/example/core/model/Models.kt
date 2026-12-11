package com.example.core.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.util.UUID

enum class UserRole(val label: String) {
    USER("User"),
    VIEWER("Viewer"),
    MANAGER("Manager"),
    OWNER("Owner");

    fun isModeratorRole(): Boolean = this == VIEWER || this == MANAGER || this == OWNER
    fun canEditData(): Boolean = this == MANAGER || this == OWNER

    companion object {
        fun fromRaw(raw: String?): UserRole =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: USER
    }
}

enum class UserStatus(val label: String) {
    ACTIVE("Active"),
    PENDING("Pending"),
    BLOCKED("Blocked");

    companion object {
        fun fromRaw(raw: String?): UserStatus =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: ACTIVE
    }
}

enum class OrderStatus(val romanLabel: String) {
    NAYA("Naya"),
    CUTTING("Cutting"),
    TAYYAR("Tayyar"),
    DELIVER("Deliver");

    companion object {
        fun fromRaw(raw: String?): OrderStatus =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) || it.romanLabel.equals(raw, ignoreCase = true) } ?: NAYA
    }
}

enum class PaymentStatus(val label: String) {
    UNPAID("Unpaid"),
    PARTIAL("Partial"),
    PAID("Paid");

    companion object {
        fun fromRaw(raw: String?): PaymentStatus =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: UNPAID
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val uid: String = "",
    val email: String = "",
    val displayName: String = "",
    val photoUrl: String = "",
    val role: String = UserRole.USER.name,
    val status: String = UserStatus.ACTIVE.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun parsedRole(): UserRole = UserRole.fromRaw(role)
    fun parsedStatus(): UserStatus = UserStatus.fromRaw(status)
}

@Keep
@IgnoreExtraProperties
data class InvoiceRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val ownerEmail: String = "",
    val invoiceNumber: String = "",
    val customerName: String = "",
    val customerMobile: String = "",
    val billDate: String = "",
    val itemCount: Long = 0L,
    val totalTFit: Double = 0.0,
    val totalAmount: Double = 0.0,
    val advanceAmount: Double = 0.0,
    val balanceAmount: Double = 0.0,
    val paymentStatus: String = PaymentStatus.UNPAID.name,
    val orderStatus: String = OrderStatus.NAYA.name,
    val draftFlag: Boolean = false,
    val pendingNumberFlag: Boolean = false,
    val deletedFlag: Boolean = false,
    val notes: String = "",
    val deletedBy: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun parsedPaymentStatus(): PaymentStatus = PaymentStatus.fromRaw(paymentStatus)
    fun parsedOrderStatus(): OrderStatus = OrderStatus.fromRaw(orderStatus)
}

@Keep
@IgnoreExtraProperties
data class InvoiceItemRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val invoiceId: String = "",
    val sortOrder: Long = 0L,
    val designNo: String = "",
    val height: Double = 0.0,
    val length: Double = 0.0,
    val gauge: String = "",
    val qty: Long = 1L,
    val rate: Double = 0.0,
    val ft: Double = 0.0,
    val tFit: Double = 0.0,
    val total: Double = 0.0,
    val photoUri: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PublicSettings(
    @DocumentId val id: String = "public",
    val appName: String = "MOLVI CNC",
    val logoUrl: String = "",
    val heroTitle: String = "MOLVI CNC Laser & Sheet Cutting",
    val heroSubtitle: String = "Tez, durust aur asaan sheet-metal cutting billing system — photo se auto-fill ya manual entry.",
    val howItWorksTitle: String = "Kaise kaam karta hai",
    val howItWorksStep1: String = "1. Apna naam, mobile aur tareekh darj karein.",
    val howItWorksStep2: String = "2. Label ki photo khinchein ya manual size (Height x Length) likhein.",
    val howItWorksStep3: String = "3. Advance likhein aur foran PDF ya WhatsApp bill tayyar karein.",
    val billFormTitle: String = "Apna Bill Banayein",
    val step1Title: String = "1. Aap ki maloomat",
    val step2Title: String = "2. Maal ki tafseel",
    val step3Title: String = "3. Advance aur bill",
    val createBillBtnLabel: String = "Bill Banayein",
    val dashboardBtnLabel: String = "Mera Dashboard",
    val newBillBtnLabel: String = "Naya Bill",
    val addItemBtnLabel: String = "+ Aur item jodein",
    val footerShopName: String = "MOLVI CNC Cutting Works",
    val footerPhone: String = "+92 300 0000000",
    val footerAddress: String = "Industrial Market, Lahore",
    val billHeader: String = "MOLVI CNC — Sheet-Metal Laser Cutting Invoice",
    val billFooter: String = "Shukriya! Maal check kar ke wasool karein.",
    val billTerms: String = "Cutting shuru hone ke baad design tabdeel nahi hoga. Balance delivery par ada karein.",
    val currency: String = "Rs.",
    val defaultRate: Double = 45.0,
    val gauges: List<String> = listOf("14", "16", "18", "20", "22", "24"),
    val gaugeRates: Map<String, Double> = mapOf(
        "14" to 55.0,
        "16" to 45.0,
        "18" to 40.0,
        "20" to 35.0,
        "22" to 30.0,
        "24" to 28.0
    ),
    val heroVisible: Boolean = true,
    val howItWorksVisible: Boolean = true,
    val photoUploadVisible: Boolean = true,
    val footerVisible: Boolean = true,
    val primaryColorHex: String = "#0F766E",
    val accentColorHex: String = "#E8590C",
    val headerColorHex: String = "#14202B",
    val announcementBanner: String = "",
    val maintenanceEnabled: Boolean = false,
    val maintenanceMessage: String = "System ki marammat jaari hai, kuch dair baad koshish karein.",
    val aiModelName: String = "gemini-4-hydrogen",
    val updatedBy: String = "",
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun rateForGauge(gauge: String): Double {
        val cleaned = gauge.trim().lowercase().removeSuffix("g").trim()
        return gaugeRates[cleaned] ?: defaultRate
    }

    companion object {
        val DEFAULT = PublicSettings()
    }
}

@Keep
@IgnoreExtraProperties
data class AuditLogEntry(
    @DocumentId val id: String = "",
    val actorUid: String = "",
    val actorEmail: String = "",
    val actorRole: String = "",
    val action: String = "",
    val targetPath: String = "",
    val summary: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

data class BillItemDraft(
    val localId: String = UUID.randomUUID().toString(),
    val designNo: String = "",
    val heightText: String = "",
    val lengthText: String = "",
    val gauge: String = "16",
    val qtyText: String = "1",
    val rateText: String = "45",
    val photoUri: String = "",
    val aiNoteVisible: Boolean = false,
    val aiError: String? = null,
    val isReadingPhoto: Boolean = false
) {
    fun isEmptyForAutoFill(): Boolean {
        return designNo.isBlank() &&
            heightText.isBlank() &&
            lengthText.isBlank() &&
            photoUri.isBlank()
    }
}

data class ParsedLabelItem(
    val designNo: String?,
    val height: Double?,
    val length: Double?,
    val gauge: String?,
    val qty: Int?
)

enum class SyncStatus {
    SAVED,
    SAVING,
    OFFLINE
}

data class CustomerSummary(
    val customerName: String,
    val customerMobile: String,
    val billCount: Int,
    val totalAmount: Double,
    val totalAdvance: Double,
    val outstandingBalance: Double,
    val invoices: List<InvoiceRecord>
)
