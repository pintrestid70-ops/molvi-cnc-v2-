package com.example.ui.moderator

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.example.core.calc.BillingCalculator
import com.example.core.model.AuditLogEntry
import com.example.core.model.CustomerSummary
import com.example.core.model.InvoiceRecord
import com.example.core.model.OrderStatus
import com.example.core.model.PaymentStatus
import com.example.core.model.PublicSettings
import com.example.core.model.UserProfile
import com.example.core.model.UserRole
import com.example.core.model.UserStatus
import com.example.ui.theme.Danger
import com.example.ui.theme.Ink
import com.example.ui.theme.OrangeAccent
import com.example.ui.theme.SoftOrangeBg
import com.example.ui.theme.SoftTealBg
import com.example.ui.theme.Steel
import com.example.ui.theme.Teal
import com.example.ui.user.UiState

private enum class ModeratorTab(val label: String, val icon: ImageVector) {
    DASHBOARD("Dashboard", Icons.Default.Analytics),
    BILLS("Tamam Bills", Icons.Default.ReceiptLong),
    CUSTOMERS("Customers", Icons.Default.Group),
    APP_CONTROL("App Control", Icons.Default.Tune),
    MORE("Intizam", Icons.Default.AdminPanelSettings)
}

@Composable
fun ModeratorPortalScreen(
    actor: UserProfile,
    viewModel: ModeratorViewModel,
    allInvoicesState: UiState<List<InvoiceRecord>>,
    allUsersState: UiState<List<UserProfile>>,
    auditLogsState: UiState<List<AuditLogEntry>>,
    settings: PublicSettings,
    biometricEnabled: Boolean,
    actionMessage: String?,
    onBackToUserApp: () -> Unit,
    onEditInvoiceInUserForm: (InvoiceRecord) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { onBackToUserApp() }

    val context = LocalContext.current
    var isUnlocked by remember(biometricEnabled) { mutableStateOf(!biometricEnabled) }
    var selectedTab by remember { mutableStateOf(ModeratorTab.DASHBOARD) }
    val canEdit = actor.parsedRole().canEditData()
    val isOwner = actor.parsedRole() == UserRole.OWNER

    LaunchedEffect(actionMessage) {
        if (!actionMessage.isNullOrBlank()) {
            Toast.makeText(context, actionMessage, Toast.LENGTH_SHORT).show()
            viewModel.clearMessage()
        }
    }

    fun triggerBiometricUnlock() {
        val activity = context as? FragmentActivity
        if (activity == null) {
            isUnlocked = true
            return
        }
        val biometricManager = BiometricManager.from(activity)
        val canAuth = biometricManager.canAuthenticate(
            BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.DEVICE_CREDENTIAL
        )
        if (canAuth != BiometricManager.BIOMETRIC_SUCCESS) {
            isUnlocked = true
            return
        }
        val executor = ContextCompat.getMainExecutor(activity)
        val prompt = BiometricPrompt(
            activity,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    isUnlocked = true
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    Toast.makeText(context, errString, Toast.LENGTH_SHORT).show()
                }
            }
        )
        val promptInfo = BiometricPrompt.PromptInfo.Builder()
            .setTitle("MOLVI CNC Moderator Lock")
            .setSubtitle("Aage barhne ke liye fingerprint ya PIN lagayein")
            .setAllowedAuthenticators(
                BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.DEVICE_CREDENTIAL
            )
            .build()
        prompt.authenticate(promptInfo)
    }

    LaunchedEffect(biometricEnabled) {
        if (biometricEnabled && !isUnlocked) {
            triggerBiometricUnlock()
        }
    }

    if (!isUnlocked) {
        Box(
            modifier = modifier.fillMaxSize().background(Ink).safeDrawingPadding().padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Card(shape = RoundedCornerShape(20.dp)) {
                Column(
                    modifier = Modifier.padding(28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(Icons.Default.Fingerprint, contentDescription = null, tint = Teal, modifier = Modifier.size(56.dp))
                    Text("Moderator Lock", style = MaterialTheme.typography.headlineMedium, color = Ink)
                    Text(
                        "Fingerprint ya Device PIN se unlock karein.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(
                        onClick = { triggerBiometricUnlock() },
                        colors = ButtonDefaults.buttonColors(containerColor = Teal),
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Text("Unlock Karein")
                    }
                    TextButton(onClick = onBackToUserApp) {
                        Text("User App Par Wapas Jayein")
                    }
                }
            }
        }
        return
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            topBar = {
                Surface(color = Ink, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .safeDrawingPadding()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = onBackToUserApp,
                                modifier = Modifier.testTag("moderator_back_to_user")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "User App", tint = Color.White)
                            }
                            Column {
                                Text(
                                    text = "MOLVI CNC Moderator",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${actor.email} • ${actor.parsedRole().label}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = OrangeAccent
                                )
                            }
                        }
                    }
                }
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(modifier = Modifier.navigationBarsPadding()) {
                        ModeratorTab.entries.forEach { tab ->
                            NavigationBarItem(
                                selected = selectedTab == tab,
                                onClick = { selectedTab = tab },
                                icon = { Icon(tab.icon, contentDescription = tab.label) },
                                label = { Text(tab.label, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                if (useRail) {
                    NavigationRail(modifier = Modifier.fillMaxHeight()) {
                        ModeratorTab.entries.forEach { tab ->
                            NavigationRailItem(
                                selected = selectedTab == tab,
                                onClick = { selectedTab = tab },
                                icon = { Icon(tab.icon, contentDescription = tab.label) },
                                label = { Text(tab.label) }
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    when (selectedTab) {
                        ModeratorTab.DASHBOARD -> ModeratorDashboardTab(
                            invoicesState = allInvoicesState,
                            auditLogsState = auditLogsState,
                            settings = settings,
                            viewModel = viewModel
                        )
                        ModeratorTab.BILLS -> ModeratorBillsTab(
                            invoicesState = allInvoicesState,
                            settings = settings,
                            canEdit = canEdit,
                            isOwner = isOwner,
                            onEditInForm = onEditInvoiceInUserForm,
                            onOrderStatusChange = { inv, st -> viewModel.updateOrderStatus(inv, st, actor) },
                            onRecordPayment = { inv, adv -> viewModel.recordPayment(inv, adv, actor) },
                            onRecycleToggle = { inv, del -> viewModel.setRecycleBinState(inv, del, actor) },
                            onPermanentDelete = { inv -> viewModel.permanentlyDelete(inv, actor) }
                        )
                        ModeratorTab.CUSTOMERS -> ModeratorCustomersTab(
                            invoicesState = allInvoicesState,
                            settings = settings,
                            viewModel = viewModel
                        )
                        ModeratorTab.APP_CONTROL -> ModeratorAppControlTab(
                            currentSettings = settings,
                            canEdit = canEdit,
                            onSave = { updated -> viewModel.saveAppControl(updated, actor, isReset = false) },
                            onReset = { viewModel.saveAppControl(PublicSettings.DEFAULT, actor, isReset = true) }
                        )
                        ModeratorTab.MORE -> ModeratorManagementTab(
                            actor = actor,
                            usersState = allUsersState,
                            invoicesState = allInvoicesState,
                            auditLogsState = auditLogsState,
                            settings = settings,
                            biometricEnabled = biometricEnabled,
                            onUpdateUserAccess = { u, r, s -> viewModel.updateUserAccess(u, r, s, actor) },
                            onToggleBiometric = { viewModel.setBiometricLock(it) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ModeratorDashboardTab(
    invoicesState: UiState<List<InvoiceRecord>>,
    auditLogsState: UiState<List<AuditLogEntry>>,
    settings: PublicSettings,
    viewModel: ModeratorViewModel
) {
    when (invoicesState) {
        is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = Teal)
        }
        is UiState.Error -> Text(invoicesState.message, color = Danger, modifier = Modifier.padding(16.dp))
        is UiState.Success -> {
            val stats = remember(invoicesState.data) { viewModel.computeStats(invoicesState.data) }
            val logs = (auditLogsState as? UiState.Success)?.data.orEmpty().take(6)

            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        KpiCard("Aaj ki Sale", BillingCalculator.formatMoney(stats.todaySales, settings.currency), Teal, Modifier.weight(1f))
                        KpiCard("Hafte ki Sale", BillingCalculator.formatMoney(stats.weekSales, settings.currency), Ink, Modifier.weight(1f))
                    }
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        KpiCard("Mahine ki Sale", BillingCalculator.formatMoney(stats.monthSales, settings.currency), Ink, Modifier.weight(1f))
                        KpiCard("Kul Bills", "${stats.totalBillCount}", Steel, Modifier.weight(1f))
                    }
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        KpiCard("Advance Wasool", BillingCalculator.formatMoney(stats.advanceReceived, settings.currency), Color(0xFF15803D), Modifier.weight(1f))
                        KpiCard("Baqaya Balance", BillingCalculator.formatMoney(stats.pendingBalance, settings.currency), OrangeAccent, Modifier.weight(1f))
                    }
                }
                item {
                    KpiCard(
                        "Kul Cutting T.FIT",
                        BillingCalculator.formatDecimal(stats.totalTFit),
                        Teal,
                        Modifier.fillMaxWidth()
                    )
                }

                // 7-day sales bar chart
                item {
                    Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Pichle 7 Din ki Sales", style = MaterialTheme.typography.titleMedium, color = Ink)
                            val points = stats.last7DaysSales
                            val maxVal = (points.maxOfOrNull { it.second } ?: 1.0).coerceAtLeast(1.0)
                            Canvas(modifier = Modifier.fillMaxWidth().height(130.dp)) {
                                val count = points.size.coerceAtLeast(1)
                                val slotW = size.width / count
                                val barW = slotW * 0.52f
                                points.forEachIndexed { idx, (_, amount) ->
                                    val ratio = (amount / maxVal).toFloat().coerceIn(0.05f, 1f)
                                    val barH = size.height * ratio
                                    val x = idx * slotW + (slotW - barW) / 2f
                                    drawRoundRect(
                                        color = if (idx == count - 1) OrangeAccent else Teal,
                                        topLeft = Offset(x, size.height - barH),
                                        size = Size(barW, barH),
                                        cornerRadius = CornerRadius(8f, 8f)
                                    )
                                }
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
                                points.forEach { (label, _) ->
                                    Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }

                // Payment status breakdown
                item {
                    Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Payment Status Breakdown", style = MaterialTheme.typography.titleMedium, color = Ink)
                            Text(
                                "Paid: ${stats.paidCount}  •  Partial: ${stats.partialCount}  •  Unpaid: ${stats.unpaidCount}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Steel
                            )
                        }
                    }
                }

                if (logs.isNotEmpty()) {
                    item {
                        Text("Haaliya Activity", style = MaterialTheme.typography.titleMedium, color = Ink)
                    }
                    items(logs, key = { it.id }) { log ->
                        Surface(color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text("${log.action} — ${log.summary}", style = MaterialTheme.typography.bodyMedium, color = Ink)
                                Text(log.actorEmail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun KpiCard(title: String, value: String, accent: Color, modifier: Modifier = Modifier) {
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(title, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(modifier = Modifier.height(4.dp))
            Text(value, style = MaterialTheme.typography.titleLarge, color = accent, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun ModeratorBillsTab(
    invoicesState: UiState<List<InvoiceRecord>>,
    settings: PublicSettings,
    canEdit: Boolean,
    isOwner: Boolean,
    onEditInForm: (InvoiceRecord) -> Unit,
    onOrderStatusChange: (InvoiceRecord, OrderStatus) -> Unit,
    onRecordPayment: (InvoiceRecord, Double) -> Unit,
    onRecycleToggle: (InvoiceRecord, Boolean) -> Unit,
    onPermanentDelete: (InvoiceRecord) -> Unit
) {
    var search by remember { mutableStateOf("") }
    var showRecycleBin by remember { mutableStateOf(false) }
    var orderFilter by remember { mutableStateOf<OrderStatus?>(null) }
    var paymentFilter by remember { mutableStateOf<PaymentStatus?>(null) }
    var paymentTarget by remember { mutableStateOf<InvoiceRecord?>(null) }
    var paymentInput by remember { mutableStateOf("") }

    Column(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = { Text("Bill no, customer ya mobile search...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = showRecycleBin,
                        onClick = { showRecycleBin = !showRecycleBin },
                        label = { Text("Recycle Bin") }
                    )
                }
                items(OrderStatus.entries) { st ->
                    FilterChip(
                        selected = orderFilter == st,
                        onClick = { orderFilter = if (orderFilter == st) null else st },
                        label = { Text(st.romanLabel) }
                    )
                }
                items(PaymentStatus.entries) { ps ->
                    FilterChip(
                        selected = paymentFilter == ps,
                        onClick = { paymentFilter = if (paymentFilter == ps) null else ps },
                        label = { Text(ps.label) }
                    )
                }
            }
        }

        when (invoicesState) {
            is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = Teal)
            }
            is UiState.Error -> Text(invoicesState.message, color = Danger, modifier = Modifier.padding(16.dp))
            is UiState.Success -> {
                val filtered = remember(invoicesState.data, search, showRecycleBin, orderFilter, paymentFilter) {
                    invoicesState.data.filter { inv ->
                        val matchesBin = inv.deletedFlag == showRecycleBin
                        val matchesSearch = search.isBlank() ||
                            inv.invoiceNumber.contains(search, true) ||
                            inv.customerName.contains(search, true) ||
                            inv.customerMobile.contains(search, true)
                        val matchesOrder = orderFilter == null || inv.parsedOrderStatus() == orderFilter
                        val matchesPay = paymentFilter == null || inv.parsedPaymentStatus() == paymentFilter
                        matchesBin && matchesSearch && matchesOrder && matchesPay
                    }
                }

                if (filtered.isEmpty()) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            if (showRecycleBin) "Recycle Bin khali hai." else "Koi bill nahi mila.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(filtered, key = { "${it.userId}_${it.id}" }) { inv ->
                            var orderDropdown by remember { mutableStateOf(false) }
                            Card(
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                            ) {
                                Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Column {
                                            Text(inv.invoiceNumber, style = MaterialTheme.typography.titleMedium, color = Teal, fontWeight = FontWeight.Bold)
                                            Text("${inv.customerName} (${inv.customerMobile})", style = MaterialTheme.typography.bodyMedium, color = Ink)
                                            Text("User: ${inv.ownerEmail}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        Column(horizontalAlignment = Alignment.End) {
                                            Text(BillingCalculator.formatMoney(inv.totalAmount, settings.currency), style = MaterialTheme.typography.titleMedium, color = Ink, fontWeight = FontWeight.Bold)
                                            Text("Bal: ${BillingCalculator.formatMoney(inv.balanceAmount, settings.currency)}", style = MaterialTheme.typography.bodySmall, color = OrangeAccent)
                                        }
                                    }

                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Surface(color = SoftTealBg, shape = RoundedCornerShape(6.dp)) {
                                            Text("Order: ${inv.parsedOrderStatus().romanLabel}", style = MaterialTheme.typography.labelSmall, color = Teal, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                                        }
                                        Surface(color = SoftOrangeBg, shape = RoundedCornerShape(6.dp)) {
                                            Text("Pay: ${inv.parsedPaymentStatus().label}", style = MaterialTheme.typography.labelSmall, color = OrangeAccent, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                                        }
                                    }

                                    if (canEdit) {
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            if (!inv.deletedFlag) {
                                                Box(modifier = Modifier.weight(1f)) {
                                                    OutlinedButton(onClick = { orderDropdown = true }, modifier = Modifier.fillMaxWidth().height(44.dp)) {
                                                        Text(inv.parsedOrderStatus().romanLabel, style = MaterialTheme.typography.labelSmall)
                                                    }
                                                    DropdownMenu(expanded = orderDropdown, onDismissRequest = { orderDropdown = false }) {
                                                        OrderStatus.entries.forEach { st ->
                                                            DropdownMenuItem(
                                                                text = { Text(st.romanLabel) },
                                                                onClick = {
                                                                    orderDropdown = false
                                                                    onOrderStatusChange(inv, st)
                                                                }
                                                            )
                                                        }
                                                    }
                                                }
                                                OutlinedButton(
                                                    onClick = {
                                                        paymentTarget = inv
                                                        paymentInput = BillingCalculator.formatDecimal(inv.advanceAmount, 0)
                                                    },
                                                    modifier = Modifier.weight(1f).height(44.dp)
                                                ) {
                                                    Icon(Icons.Default.Payments, contentDescription = null, modifier = Modifier.size(16.dp))
                                                    Spacer(Modifier.width(4.dp))
                                                    Text("Payment", style = MaterialTheme.typography.labelSmall)
                                                }
                                                IconButton(onClick = { onEditInForm(inv) }) {
                                                    Icon(Icons.Default.Edit, contentDescription = "Edit Bill")
                                                }
                                                IconButton(onClick = { onRecycleToggle(inv, true) }) {
                                                    Icon(Icons.Default.Delete, contentDescription = "Recycle Bin", tint = Danger)
                                                }
                                            } else {
                                                Button(
                                                    onClick = { onRecycleToggle(inv, false) },
                                                    colors = ButtonDefaults.buttonColors(containerColor = Teal),
                                                    modifier = Modifier.weight(1f).height(44.dp)
                                                ) {
                                                    Icon(Icons.Default.Restore, contentDescription = null, modifier = Modifier.size(16.dp))
                                                    Spacer(Modifier.width(4.dp))
                                                    Text("Restore")
                                                }
                                                if (isOwner) {
                                                    OutlinedButton(
                                                        onClick = { onPermanentDelete(inv) },
                                                        modifier = Modifier.weight(1f).height(44.dp)
                                                    ) {
                                                        Icon(Icons.Default.DeleteForever, contentDescription = null, tint = Danger, modifier = Modifier.size(16.dp))
                                                        Spacer(Modifier.width(4.dp))
                                                        Text("Pakka Delete", color = Danger, style = MaterialTheme.typography.labelSmall)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    paymentTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { paymentTarget = null },
            title = { Text("Payment Record Karein (${target.invoiceNumber})") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Kul Bill: ${BillingCalculator.formatMoney(target.totalAmount, settings.currency)}")
                    OutlinedTextField(
                        value = paymentInput,
                        onValueChange = { paymentInput = it },
                        label = { Text("Kul Wasool Shuda Advance") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true
                    )
                    Button(
                        onClick = { paymentInput = BillingCalculator.formatDecimal(target.totalAmount, 2) },
                        colors = ButtonDefaults.buttonColors(containerColor = Teal)
                    ) {
                        Text("Full Paid Mark Karein")
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    val adv = paymentInput.toDoubleOrNull()?.coerceAtLeast(0.0) ?: target.advanceAmount
                    onRecordPayment(target, adv)
                    paymentTarget = null
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { paymentTarget = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun ModeratorCustomersTab(
    invoicesState: UiState<List<InvoiceRecord>>,
    settings: PublicSettings,
    viewModel: ModeratorViewModel
) {
    var selectedCustomer by remember { mutableStateOf<CustomerSummary?>(null) }

    when (invoicesState) {
        is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = Teal)
        }
        is UiState.Error -> Text(invoicesState.message, color = Danger, modifier = Modifier.padding(16.dp))
        is UiState.Success -> {
            val customers = remember(invoicesState.data) { viewModel.buildCustomerSummaries(invoicesState.data) }
            if (customers.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("Abhi koi customer record nahi hai.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            } else {
                LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(customers, key = { "${it.customerName}_${it.customerMobile}" }) { c ->
                        Card(
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            modifier = Modifier.fillMaxWidth().clickable { selectedCustomer = c }
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(c.customerName, style = MaterialTheme.typography.titleMedium, color = Ink)
                                    Text("${c.customerMobile}  •  ${c.billCount} Bills", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        "Baqaya: ${BillingCalculator.formatMoney(c.outstandingBalance, settings.currency)}",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = if (c.outstandingBalance > 0.0) OrangeAccent else Color(0xFF15803D),
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        "Kul: ${BillingCalculator.formatMoney(c.totalAmount, settings.currency)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    selectedCustomer?.let { c ->
        AlertDialog(
            onDismissRequest = { selectedCustomer = null },
            title = { Text("${c.customerName} (${c.customerMobile})") },
            text = {
                LazyColumn(modifier = Modifier.height(260.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(c.invoices) { inv ->
                        Surface(color = SoftTealBg, shape = RoundedCornerShape(8.dp), modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text("${inv.invoiceNumber} • ${inv.billDate}", style = MaterialTheme.typography.titleSmall, color = Ink)
                                Text(
                                    "Total: ${BillingCalculator.formatMoney(inv.totalAmount, settings.currency)} | Balance: ${BillingCalculator.formatMoney(inv.balanceAmount, settings.currency)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Steel
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { selectedCustomer = null }) { Text("Band Karein") }
            }
        )
    }
}
