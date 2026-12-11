package com.example.ui.user

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.calc.BillingCalculator
import com.example.core.calc.ValidationResult
import com.example.core.model.BillItemDraft
import com.example.core.model.InvoiceItemRecord
import com.example.core.model.InvoiceRecord
import com.example.core.model.ParsedLabelItem
import com.example.core.model.PublicSettings
import com.example.core.model.SyncStatus
import com.example.core.model.UserProfile
import com.example.core.network.ConnectivityObserver
import com.example.core.preferences.AppPreferences
import com.example.data.ai.OnDeviceLabelOcr
import com.example.data.ai.PhotoLabelReader
import com.example.data.repository.BillingRepository
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

data class BillFormState(
    val activeDraftId: String = UUID.randomUUID().toString().replace("-", "").take(20),
    val editingInvoice: InvoiceRecord? = null,
    val customerName: String = "",
    val customerMobile: String = "",
    val billDate: String = todayDateString(),
    val items: List<BillItemDraft> = listOf(BillItemDraft()),
    val advanceText: String = "",
    val validationErrors: List<String> = emptyList(),
    val statusBannerMessage: String? = null,
    val isSubmitting: Boolean = false,
    val isReadingPhotos: Boolean = false,
    val generatedBill: Pair<InvoiceRecord, List<InvoiceItemRecord>>? = null
) {
    companion object {
        fun todayDateString(): String {
            return SimpleDateFormat("dd-MM-yyyy", Locale.US).format(Date())
        }
    }
}

class UserBillingViewModel(
    private val repository: BillingRepository,
    private val connectivityObserver: ConnectivityObserver,
    private val appPreferences: AppPreferences,
    private val currentUserId: String
) : ViewModel() {

    val isOnline: StateFlow<Boolean> = connectivityObserver.isOnline

    val userProfile: StateFlow<UserProfile?> = repository.observeUserProfile(currentUserId)
        .catch { error ->
            if (error is CancellationException) throw error
            Log.w(TAG, "Profile observe error", error)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = null
        )

    val publicSettings: StateFlow<PublicSettings> = repository.observePublicSettings()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = PublicSettings.DEFAULT
        )

    val myInvoicesState: StateFlow<UiState<List<InvoiceRecord>>> =
        repository.observeUserInvoices(currentUserId)
            .map<List<InvoiceRecord>, UiState<List<InvoiceRecord>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing user invoices", rootError)
                emit(UiState.Error(rootError.message ?: "Bills load karne mein masla aaya."))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )

    private val _isSaving = MutableStateFlow(false)
    val syncStatus: StateFlow<SyncStatus> = combine(isOnline, _isSaving) { online, saving ->
        when {
            !online -> SyncStatus.OFFLINE
            saving -> SyncStatus.SAVING
            else -> SyncStatus.SAVED
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = if (connectivityObserver.checkCurrentConnectivity()) SyncStatus.SAVED else SyncStatus.OFFLINE
    )

    private val _formState = MutableStateFlow(BillFormState())
    val formState: StateFlow<BillFormState> = _formState.asStateFlow()

    private var autosaveJob: Job? = null
    private var hasSyncedDefaultRate = false

    init {
        viewModelScope.launch {
            publicSettings.collect { settings ->
                if (!hasSyncedDefaultRate) {
                    hasSyncedDefaultRate = true
                    _formState.update { state ->
                        val updatedItems = state.items.map { item ->
                            if (item.isEmptyForAutoFill() && item.rateText == "45") {
                                item.copy(rateText = BillingCalculator.formatDecimal(settings.rateForGauge(item.gauge), 0))
                            } else item
                        }
                        state.copy(items = updatedItems)
                    }
                }
            }
        }

        viewModelScope.launch {
            isOnline.collect { online ->
                if (online) {
                    repository.syncPendingInvoices(currentUserId)
                }
            }
        }
    }

    fun updateCustomerName(value: String) {
        _formState.update { it.copy(customerName = value, validationErrors = emptyList()) }
        scheduleAutosave()
    }

    fun updateCustomerMobile(value: String) {
        _formState.update { it.copy(customerMobile = value, validationErrors = emptyList()) }
        scheduleAutosave()
    }

    fun updateBillDate(value: String) {
        _formState.update { it.copy(billDate = value, validationErrors = emptyList()) }
        scheduleAutosave()
    }

    fun updateAdvanceText(value: String) {
        _formState.update { it.copy(advanceText = value, validationErrors = emptyList()) }
        scheduleAutosave()
    }

    fun updateItemField(
        localId: String,
        designNo: String? = null,
        heightText: String? = null,
        lengthText: String? = null,
        gauge: String? = null,
        qtyText: String? = null,
        rateText: String? = null,
        updateRateOnGaugeChange: Boolean = false
    ) {
        val settings = publicSettings.value
        _formState.update { state ->
            val updated = state.items.map { item ->
                if (item.localId == localId) {
                    val nextGauge = gauge ?: item.gauge
                    val nextRate = when {
                        rateText != null -> rateText
                        updateRateOnGaugeChange && gauge != null -> {
                            BillingCalculator.formatDecimal(settings.rateForGauge(nextGauge), 0)
                        }
                        else -> item.rateText
                    }
                    item.copy(
                        designNo = designNo ?: item.designNo,
                        heightText = heightText ?: item.heightText,
                        lengthText = lengthText ?: item.lengthText,
                        gauge = nextGauge,
                        qtyText = qtyText ?: item.qtyText,
                        rateText = nextRate
                    )
                } else item
            }
            state.copy(items = updated, validationErrors = emptyList())
        }
        scheduleAutosave()
    }

    fun addItem() {
        val settings = publicSettings.value
        val defaultGauge = settings.gauges.firstOrNull() ?: "16"
        val defaultRate = BillingCalculator.formatDecimal(settings.rateForGauge(defaultGauge), 0)
        _formState.update { state ->
            state.copy(
                items = state.items + BillItemDraft(gauge = defaultGauge, rateText = defaultRate),
                validationErrors = emptyList()
            )
        }
        scheduleAutosave()
    }

    fun copyItem(localId: String) {
        _formState.update { state ->
            val source = state.items.firstOrNull { it.localId == localId } ?: return@update state
            val copy = source.copy(
                localId = UUID.randomUUID().toString(),
                aiError = null
            )
            val idx = state.items.indexOfFirst { it.localId == localId }
            val nextList = state.items.toMutableList().apply { add(idx + 1, copy) }
            state.copy(items = nextList, validationErrors = emptyList())
        }
        scheduleAutosave()
    }

    fun removeItem(localId: String) {
        _formState.update { state ->
            if (state.items.size <= 1) {
                val settings = publicSettings.value
                state.copy(
                    items = listOf(
                        BillItemDraft(
                            rateText = BillingCalculator.formatDecimal(settings.defaultRate, 0)
                        )
                    )
                )
            } else {
                state.copy(items = state.items.filterNot { it.localId == localId })
            }
        }
        scheduleAutosave()
    }

    fun removeItemPhoto(localId: String) {
        _formState.update { state ->
            state.copy(
                items = state.items.map {
                    if (it.localId == localId) it.copy(photoUri = "", aiNoteVisible = false, aiError = null) else it
                }
            )
        }
        scheduleAutosave()
    }

    fun clearBanner() {
        _formState.update { it.copy(statusBannerMessage = null) }
    }

    fun handlePhotosSelected(
        context: Context,
        uris: List<Uri>,
        targetItemLocalId: String? = null
    ) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            _formState.update { it.copy(isReadingPhotos = true, statusBannerMessage = null) }
            val settings = publicSettings.value
            val online = isOnline.value

            for (uri in uris) {
                val savedUri = try {
                    PhotoLabelReader.persistReadablePhotoCopy(context, uri)
                } catch (_: Exception) {
                    uri.toString()
                }

                val savedParsedUri = Uri.parse(savedUri)
                var aiCloudError: String? = null
                var extractedList: List<ParsedLabelItem> = emptyList()

                if (online) {
                    val aiResult = PhotoLabelReader.readLabelPhoto(
                        context = context,
                        imageUri = savedParsedUri,
                        configuredModelName = settings.aiModelName
                    )
                    aiResult.onSuccess { list ->
                        extractedList = list
                    }.onFailure { err ->
                        aiCloudError = err.message ?: "Cloud AI fail"
                    }
                } else {
                    aiCloudError = "Internet band hai"
                }

                if (extractedList.isEmpty()) {
                    val ocrList = OnDeviceLabelOcr.readLabelPhoto(
                        context = context,
                        imageUri = savedParsedUri
                    ).getOrElse { emptyList() }
                    if (ocrList.isNotEmpty()) {
                        extractedList = ocrList
                    }
                }

                if (extractedList.isNotEmpty()) {
                    val note = if (aiCloudError != null) {
                        "Device OCR se fill hua (Cloud AI: $aiCloudError)"
                    } else null
                    applyExtractedItems(
                        extracted = extractedList,
                        photoUri = savedUri,
                        settings = settings,
                        targetItemLocalId = targetItemLocalId,
                        sourceNote = note
                    )
                } else {
                    val errorMsg = if (aiCloudError != null) {
                        "$aiCloudError — Tasveer mehfooz hai, aap size khud darj kar sakte hain."
                    } else {
                        "Label par koi size nazar nahi aaya. Tasveer mehfooz hai, khud likh lein."
                    }
                    attachPhotoWithoutAi(
                        photoUri = savedUri,
                        targetItemLocalId = targetItemLocalId,
                        errorMsg = errorMsg
                    )
                }
            }

            _formState.update { it.copy(isReadingPhotos = false) }
            scheduleAutosave()
        }
    }

    private fun applyExtractedItems(
        extracted: List<ParsedLabelItem>,
        photoUri: String,
        settings: PublicSettings,
        targetItemLocalId: String?,
        sourceNote: String? = null
    ) {
        _formState.update { state ->
            val currentList = state.items.toMutableList()
            extracted.forEachIndexed { idx, parsed ->
                val gaugeVal = parsed.gauge?.takeIf { it.isNotBlank() } ?: (settings.gauges.firstOrNull() ?: "16")
                val rateVal = BillingCalculator.formatDecimal(settings.rateForGauge(gaugeVal), 0)
                val qtyVal = (parsed.qty ?: 1).coerceAtLeast(1).toString()
                val heightVal = parsed.height?.let { BillingCalculator.formatDecimal(it, 2).removeSuffix(".00") } ?: ""
                val lengthVal = parsed.length?.let { BillingCalculator.formatDecimal(it, 2).removeSuffix(".00") } ?: ""

                // If retaking photo on a specific item, fill that specific item for the first result
                if (idx == 0 && targetItemLocalId != null) {
                    val targetIdx = currentList.indexOfFirst { it.localId == targetItemLocalId }
                    if (targetIdx >= 0) {
                        currentList[targetIdx] = currentList[targetIdx].copy(
                            designNo = parsed.designNo ?: currentList[targetIdx].designNo,
                            heightText = heightVal.ifBlank { currentList[targetIdx].heightText },
                            lengthText = lengthVal.ifBlank { currentList[targetIdx].lengthText },
                            gauge = gaugeVal,
                            qtyText = qtyVal,
                            rateText = rateVal,
                            photoUri = photoUri,
                            aiNoteVisible = true,
                            aiError = sourceNote
                        )
                        return@forEachIndexed
                    }
                }

                // First try an empty item card (never overwrite user-entered items!)
                val emptyIdx = currentList.indexOfFirst { it.isEmptyForAutoFill() }
                if (emptyIdx >= 0) {
                    currentList[emptyIdx] = currentList[emptyIdx].copy(
                        designNo = parsed.designNo.orEmpty(),
                        heightText = heightVal,
                        lengthText = lengthVal,
                        gauge = gaugeVal,
                        qtyText = qtyVal,
                        rateText = rateVal,
                        photoUri = photoUri,
                        aiNoteVisible = true,
                        aiError = sourceNote
                    )
                } else {
                    currentList.add(
                        BillItemDraft(
                            designNo = parsed.designNo.orEmpty(),
                            heightText = heightVal,
                            lengthText = lengthVal,
                            gauge = gaugeVal,
                            qtyText = qtyVal,
                            rateText = rateVal,
                            photoUri = photoUri,
                            aiNoteVisible = true,
                            aiError = sourceNote
                        )
                    )
                }
            }
            state.copy(items = currentList, validationErrors = emptyList())
        }
    }

    private fun attachPhotoWithoutAi(
        photoUri: String,
        targetItemLocalId: String?,
        errorMsg: String
    ) {
        val settings = publicSettings.value
        _formState.update { state ->
            val currentList = state.items.toMutableList()
            if (targetItemLocalId != null) {
                val targetIdx = currentList.indexOfFirst { it.localId == targetItemLocalId }
                if (targetIdx >= 0) {
                    currentList[targetIdx] = currentList[targetIdx].copy(
                        photoUri = photoUri,
                        aiNoteVisible = true,
                        aiError = errorMsg
                    )
                    return@update state.copy(items = currentList)
                }
            }
            val emptyIdx = currentList.indexOfFirst { it.isEmptyForAutoFill() }
            if (emptyIdx >= 0) {
                currentList[emptyIdx] = currentList[emptyIdx].copy(
                    photoUri = photoUri,
                    aiNoteVisible = true,
                    aiError = errorMsg
                )
            } else {
                currentList.add(
                    BillItemDraft(
                        rateText = BillingCalculator.formatDecimal(settings.defaultRate, 0),
                        photoUri = photoUri,
                        aiNoteVisible = true,
                        aiError = errorMsg
                    )
                )
            }
            state.copy(items = currentList)
        }
    }

    private fun scheduleAutosave() {
        val snapshot = _formState.value
        val hasAnyInput = snapshot.customerName.isNotBlank() ||
            snapshot.customerMobile.isNotBlank() ||
            snapshot.items.any { !it.isEmptyForAutoFill() }
        if (!hasAnyInput) return

        autosaveJob?.cancel()
        autosaveJob = viewModelScope.launch {
            delay(900L)
            val current = _formState.value
            val isDraft = current.editingInvoice?.draftFlag ?: true
            val advance = current.advanceText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
            _isSaving.value = true
            val result = repository.saveInvoice(
                existingInvoice = current.editingInvoice,
                invoiceIdOverride = current.activeDraftId,
                customerName = current.customerName.ifBlank { "Draft Customer" },
                customerMobile = current.customerMobile,
                billDate = current.billDate,
                items = current.items,
                advanceAmount = advance,
                isDraft = isDraft,
                isOnline = isOnline.value
            )
            result.onSuccess { (savedInvoice, _) ->
                _formState.update { it.copy(editingInvoice = savedInvoice) }
                appPreferences.setActiveDraftId(savedInvoice.id)
            }
            _isSaving.value = false
        }
    }

    fun generateBill() {
        val state = _formState.value
        when (val validation = BillingCalculator.validateInvoiceForm(
            customerName = state.customerName,
            customerMobile = state.customerMobile,
            items = state.items,
            advanceText = state.advanceText
        )) {
            is ValidationResult.Invalid -> {
                _formState.update { it.copy(validationErrors = validation.errors) }
                return
            }
            ValidationResult.Valid -> Unit
        }

        autosaveJob?.cancel()
        viewModelScope.launch {
            _formState.update { it.copy(isSubmitting = true, validationErrors = emptyList()) }
            _isSaving.value = true
            val advance = state.advanceText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
            val result = repository.saveInvoice(
                existingInvoice = state.editingInvoice,
                invoiceIdOverride = state.activeDraftId,
                customerName = state.customerName,
                customerMobile = state.customerMobile,
                billDate = state.billDate,
                items = state.items,
                advanceAmount = advance,
                isDraft = false,
                isOnline = isOnline.value
            )
            _isSaving.value = false
            result.onSuccess { pair ->
                appPreferences.setActiveDraftId(null)
                _formState.update {
                    it.copy(
                        isSubmitting = false,
                        editingInvoice = pair.first,
                        generatedBill = pair,
                        statusBannerMessage = if (pair.first.pendingNumberFlag) {
                            "Bill offline mehfooz ho gaya. Internet aane par pakka bill number mil jayega."
                        } else null
                    )
                }
            }.onFailure { err ->
                _formState.update {
                    it.copy(
                        isSubmitting = false,
                        validationErrors = listOf(err.message ?: "Bill save nahi ho saka. Dobara koshish karein.")
                    )
                }
            }
        }
    }

    fun startNewBill() {
        autosaveJob?.cancel()
        val settings = publicSettings.value
        val defaultGauge = settings.gauges.firstOrNull() ?: "16"
        val defaultRate = BillingCalculator.formatDecimal(settings.rateForGauge(defaultGauge), 0)
        _formState.value = BillFormState(
            items = listOf(BillItemDraft(gauge = defaultGauge, rateText = defaultRate))
        )
    }

    fun openInvoiceForEdit(invoice: InvoiceRecord, onLoaded: () -> Unit = {}) {
        viewModelScope.launch {
            val itemsRes = repository.getInvoiceItems(invoice.userId, invoice.id)
            val items = itemsRes.getOrNull().orEmpty()
            val drafts = if (items.isEmpty()) {
                listOf(BillItemDraft())
            } else {
                items.map { rec ->
                    BillItemDraft(
                        designNo = rec.designNo,
                        heightText = BillingCalculator.formatDecimal(rec.height, 2).removeSuffix(".00"),
                        lengthText = BillingCalculator.formatDecimal(rec.length, 2).removeSuffix(".00"),
                        gauge = rec.gauge.ifBlank { "16" },
                        qtyText = rec.qty.toString(),
                        rateText = BillingCalculator.formatDecimal(rec.rate, 2).removeSuffix(".00"),
                        photoUri = rec.photoUri
                    )
                }
            }
            _formState.value = BillFormState(
                activeDraftId = invoice.id,
                editingInvoice = invoice,
                customerName = invoice.customerName,
                customerMobile = invoice.customerMobile,
                billDate = invoice.billDate,
                items = drafts,
                advanceText = if (invoice.advanceAmount > 0.0) {
                    BillingCalculator.formatDecimal(invoice.advanceAmount, 2).removeSuffix(".00")
                } else "",
                generatedBill = null
            )
            onLoaded()
        }
    }

    fun openInvoiceForReprint(invoice: InvoiceRecord, onLoaded: () -> Unit = {}) {
        viewModelScope.launch {
            val items = repository.getInvoiceItems(invoice.userId, invoice.id).getOrNull().orEmpty()
            _formState.update { it.copy(generatedBill = invoice to items) }
            onLoaded()
        }
    }

    fun closeGeneratedBill() {
        _formState.update { it.copy(generatedBill = null) }
    }

    fun deleteInvoice(invoice: InvoiceRecord) {
        viewModelScope.launch {
            _isSaving.value = true
            repository.softDeleteInvoice(invoice.userId, invoice.id)
            _isSaving.value = false
        }
    }

    fun requestStaffAccess() {
        viewModelScope.launch {
            repository.requestStaffAccess(currentUserId)
        }
    }

    fun ensureUserProfile(user: FirebaseUser) {
        viewModelScope.launch {
            repository.ensureUserProfile(user)
        }
    }

    fun hasPendingOfflineData(): Boolean {
        val invState = myInvoicesState.value
        val hasPendingInvoice = (invState as? UiState.Success)?.data?.any { it.pendingNumberFlag } == true
        return hasPendingInvoice || _isSaving.value || !isOnline.value
    }

    suspend fun syncAndPrepareLogout(): Boolean {
        if (!isOnline.value) return false
        _isSaving.value = true
        withTimeoutOrNull(4000L) {
            repository.syncPendingInvoices(currentUserId)
            repository.flushPendingWrites()
        }
        appPreferences.clearUserLocalData()
        _isSaving.value = false
        return true
    }

    suspend fun clearLocalDataForce() {
        appPreferences.clearUserLocalData()
    }

    override fun onCleared() {
        super.onCleared()
        connectivityObserver.unregister()
    }

    private companion object {
        const val TAG = "UserBillingVM"
    }
}
