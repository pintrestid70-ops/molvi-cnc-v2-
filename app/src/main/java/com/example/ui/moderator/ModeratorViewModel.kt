package com.example.ui.moderator

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.model.AuditLogEntry
import com.example.core.model.CustomerSummary
import com.example.core.model.InvoiceItemRecord
import com.example.core.model.InvoiceRecord
import com.example.core.model.OrderStatus
import com.example.core.model.PublicSettings
import com.example.core.model.UserProfile
import com.example.core.model.UserRole
import com.example.core.model.UserStatus
import com.example.core.preferences.AppPreferences
import com.example.data.repository.BillingRepository
import com.example.data.repository.ModeratorRepository
import com.example.ui.user.UiState
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class ModeratorDashboardStats(
    val todaySales: Double = 0.0,
    val weekSales: Double = 0.0,
    val monthSales: Double = 0.0,
    val totalBillCount: Int = 0,
    val advanceReceived: Double = 0.0,
    val pendingBalance: Double = 0.0,
    val totalTFit: Double = 0.0,
    val paidCount: Int = 0,
    val partialCount: Int = 0,
    val unpaidCount: Int = 0,
    val last7DaysSales: List<Pair<String, Double>> = emptyList()
)

class ModeratorViewModel(
    private val moderatorRepository: ModeratorRepository,
    private val billingRepository: BillingRepository,
    private val appPreferences: AppPreferences,
    private val currentUserId: String
) : ViewModel() {

    val allInvoicesState: StateFlow<UiState<List<InvoiceRecord>>> =
        moderatorRepository.observeAllInvoices()
            .map<List<InvoiceRecord>, UiState<List<InvoiceRecord>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing all invoices", rootError)
                emit(UiState.Error(rootError.message ?: "Tamam bills load nahi ho sake."))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )

    val allUsersState: StateFlow<UiState<List<UserProfile>>> =
        moderatorRepository.observeAllUsers()
            .map<List<UserProfile>, UiState<List<UserProfile>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing users", rootError)
                emit(UiState.Error(rootError.message ?: "Users load nahi ho sake."))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )

    val auditLogsState: StateFlow<UiState<List<AuditLogEntry>>> =
        moderatorRepository.observeAuditLogs()
            .map<List<AuditLogEntry>, UiState<List<AuditLogEntry>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing audit logs", rootError)
                emit(UiState.Error(rootError.message ?: "Audit logs load nahi ho sake."))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )

    val biometricLockEnabled: StateFlow<Boolean> = appPreferences.biometricLockEnabled
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = false
        )

    private val _selectedInvoiceItems = MutableStateFlow<List<InvoiceItemRecord>>(emptyList())
    val selectedInvoiceItems: StateFlow<List<InvoiceItemRecord>> = _selectedInvoiceItems.asStateFlow()

    private val _actionMessage = MutableStateFlow<String?>(null)
    val actionMessage: StateFlow<String?> = _actionMessage.asStateFlow()

    fun clearMessage() {
        _actionMessage.value = null
    }

    fun loadInvoiceItems(invoice: InvoiceRecord) {
        viewModelScope.launch {
            _selectedInvoiceItems.value = billingRepository.getInvoiceItems(invoice.userId, invoice.id)
                .getOrNull().orEmpty()
        }
    }

    fun updateOrderStatus(invoice: InvoiceRecord, newStatus: OrderStatus, actor: UserProfile) {
        viewModelScope.launch {
            val res = moderatorRepository.updateOrderStatus(invoice, newStatus, actor)
            _actionMessage.value = res.fold(
                onSuccess = { "${invoice.invoiceNumber} ka status ${newStatus.romanLabel} ho gaya." },
                onFailure = { it.message ?: "Status update fail ho gaya." }
            )
        }
    }

    fun recordPayment(invoice: InvoiceRecord, newAdvance: Double, actor: UserProfile) {
        viewModelScope.launch {
            val res = moderatorRepository.recordPayment(invoice, newAdvance, actor)
            _actionMessage.value = res.fold(
                onSuccess = { "${invoice.invoiceNumber} ki payment record ho gayi." },
                onFailure = { it.message ?: "Payment save nahi ho saki." }
            )
        }
    }

    fun setRecycleBinState(invoice: InvoiceRecord, deleted: Boolean, actor: UserProfile) {
        viewModelScope.launch {
            val res = moderatorRepository.setRecycleBinState(invoice, deleted, actor)
            _actionMessage.value = res.fold(
                onSuccess = {
                    if (deleted) "${invoice.invoiceNumber} Recycle Bin mein bhej diya gaya."
                    else "${invoice.invoiceNumber} wapas restore ho gaya."
                },
                onFailure = { it.message ?: "Action fail ho gaya." }
            )
        }
    }

    fun permanentlyDelete(invoice: InvoiceRecord, actor: UserProfile) {
        viewModelScope.launch {
            val res = moderatorRepository.permanentlyDeleteInvoice(invoice, actor)
            _actionMessage.value = res.fold(
                onSuccess = { "${invoice.invoiceNumber} hamesha ke liye delete ho gaya." },
                onFailure = { it.message ?: "Delete fail ho gaya." }
            )
        }
    }

    fun updateUserAccess(
        target: UserProfile,
        newRole: UserRole,
        newStatus: UserStatus,
        actor: UserProfile
    ) {
        viewModelScope.launch {
            val res = moderatorRepository.updateUserAccess(target, newRole, newStatus, actor)
            _actionMessage.value = res.fold(
                onSuccess = { "${target.email} update ho gaya (${newRole.label} / ${newStatus.label})." },
                onFailure = { it.message ?: "User update fail ho gaya." }
            )
        }
    }

    fun saveAppControl(settings: PublicSettings, actor: UserProfile, isReset: Boolean = false) {
        viewModelScope.launch {
            val res = moderatorRepository.savePublicSettings(settings, actor, isReset)
            _actionMessage.value = res.fold(
                onSuccess = {
                    if (isReset) "Tamam settings default par reset ho gayein."
                    else "Tabdeeli live save ho gayi — User App mein foran nazar aayegi!"
                },
                onFailure = { it.message ?: "Settings save nahi ho sakein." }
            )
        }
    }

    fun setBiometricLock(enabled: Boolean) {
        viewModelScope.launch {
            appPreferences.setBiometricLockEnabled(enabled)
        }
    }

    fun computeStats(invoices: List<InvoiceRecord>): ModeratorDashboardStats {
        val active = invoices.filter { !it.deletedFlag && !it.draftFlag }
        val sdf = SimpleDateFormat("dd-MM-yyyy", Locale.US)
        val dayLabelFmt = SimpleDateFormat("dd/MM", Locale.US)
        val nowCal = Calendar.getInstance()
        val todayStr = sdf.format(nowCal.time)

        val weekStart = (nowCal.clone() as Calendar).apply {
            add(Calendar.DAY_OF_YEAR, -6)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
        }.time

        val monthStart = (nowCal.clone() as Calendar).apply {
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
        }.time

        var todaySales = 0.0
        var weekSales = 0.0
        var monthSales = 0.0
        var adv = 0.0
        var bal = 0.0
        var tFit = 0.0
        var paid = 0
        var partial = 0
        var unpaid = 0

        val dailyTotals = linkedMapOf<String, Double>()
        for (offset in 6 downTo 0) {
            val c = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -offset) }
            dailyTotals[sdf.format(c.time)] = 0.0
        }

        active.forEach { inv ->
            adv += inv.advanceAmount
            bal += inv.balanceAmount
            tFit += inv.totalTFit
            when (inv.paymentStatus.uppercase()) {
                "PAID" -> paid++
                "PARTIAL" -> partial++
                else -> unpaid++
            }

            val parsedDate: Date? = inv.createdAt?.toDate() ?: try {
                sdf.parse(inv.billDate)
            } catch (_: Exception) {
                null
            }
            val invDayStr = parsedDate?.let { sdf.format(it) } ?: inv.billDate

            if (invDayStr == todayStr) todaySales += inv.totalAmount
            if (parsedDate != null && !parsedDate.before(weekStart)) weekSales += inv.totalAmount
            if (parsedDate != null && !parsedDate.before(monthStart)) monthSales += inv.totalAmount
            if (dailyTotals.containsKey(invDayStr)) {
                dailyTotals[invDayStr] = (dailyTotals[invDayStr] ?: 0.0) + inv.totalAmount
            }
        }

        val chartPoints = dailyTotals.entries.map { (dateStr, amount) ->
            val short = try {
                val d = sdf.parse(dateStr)
                if (d != null) dayLabelFmt.format(d) else dateStr.take(5)
            } catch (_: Exception) {
                dateStr.take(5)
            }
            short to amount
        }

        return ModeratorDashboardStats(
            todaySales = todaySales,
            weekSales = weekSales,
            monthSales = monthSales,
            totalBillCount = active.size,
            advanceReceived = adv,
            pendingBalance = bal,
            totalTFit = tFit,
            paidCount = paid,
            partialCount = partial,
            unpaidCount = unpaid,
            last7DaysSales = chartPoints
        )
    }

    fun buildCustomerSummaries(invoices: List<InvoiceRecord>): List<CustomerSummary> {
        val active = invoices.filter { !it.deletedFlag && !it.draftFlag }
        return active
            .groupBy { inv ->
                val mobileKey = inv.customerMobile.filter { it.isDigit() }
                mobileKey.ifBlank { inv.customerName.trim().lowercase() }
            }
            .values
            .map { group ->
                val first = group.first()
                CustomerSummary(
                    customerName = first.customerName.ifBlank { "Unknown" },
                    customerMobile = first.customerMobile,
                    billCount = group.size,
                    totalAmount = group.sumOf { it.totalAmount },
                    totalAdvance = group.sumOf { it.advanceAmount },
                    outstandingBalance = group.sumOf { it.balanceAmount },
                    invoices = group
                )
            }
            .sortedByDescending { it.outstandingBalance }
    }

    private companion object {
        const val TAG = "ModeratorVM"
    }
}
