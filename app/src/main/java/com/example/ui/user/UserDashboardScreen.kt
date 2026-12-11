package com.example.ui.user

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.calc.BillingCalculator
import com.example.core.model.InvoiceRecord
import com.example.core.model.OrderStatus
import com.example.core.model.PaymentStatus
import com.example.core.model.PublicSettings
import com.example.ui.theme.Danger
import com.example.ui.theme.Ink
import com.example.ui.theme.OrangeAccent
import com.example.ui.theme.SoftOrangeBg
import com.example.ui.theme.SoftTealBg
import com.example.ui.theme.Teal
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private enum class DateFilterOption(val label: String) {
    ALL("Sab Bills"),
    TODAY("Aaj"),
    WEEK("Is Hafte"),
    DRAFTS("Drafts")
}

@Composable
fun UserDashboardScreen(
    invoicesState: UiState<List<InvoiceRecord>>,
    settings: PublicSettings,
    onBack: () -> Unit,
    onEditInvoice: (InvoiceRecord) -> Unit,
    onReprintInvoice: (InvoiceRecord) -> Unit,
    onDeleteInvoice: (InvoiceRecord) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { onBack() }

    var searchQuery by remember { mutableStateOf("") }
    var dateFilter by remember { mutableStateOf(DateFilterOption.ALL) }
    var pendingDeleteInvoice by remember { mutableStateOf<InvoiceRecord?>(null) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 800.dp)
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("dashboard_back_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Wapas")
                }
                Text(
                    text = settings.dashboardBtnLabel,
                    style = MaterialTheme.typography.headlineMedium,
                    color = Ink
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Bill no, naam ya mobile search karein...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("dashboard_search_input")
            )

            Spacer(modifier = Modifier.height(8.dp))

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(DateFilterOption.entries) { opt ->
                    FilterChip(
                        selected = dateFilter == opt,
                        onClick = { dateFilter = opt },
                        label = { Text(opt.label) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            when (invoicesState) {
                is UiState.Loading -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = Teal)
                    }
                }
                is UiState.Error -> {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = invoicesState.message,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
                is UiState.Success -> {
                    val sdf = remember { SimpleDateFormat("dd-MM-yyyy", Locale.US) }
                    val todayStr = remember { sdf.format(Date()) }
                    val weekAgo = remember {
                        Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -6) }.time
                    }

                    val filtered = remember(invoicesState.data, searchQuery, dateFilter) {
                        invoicesState.data.filter { inv ->
                            val matchesSearch = searchQuery.isBlank() ||
                                inv.invoiceNumber.contains(searchQuery, ignoreCase = true) ||
                                inv.customerName.contains(searchQuery, ignoreCase = true) ||
                                inv.customerMobile.contains(searchQuery, ignoreCase = true)

                            val matchesDate = when (dateFilter) {
                                DateFilterOption.ALL -> true
                                DateFilterOption.TODAY -> inv.billDate == todayStr
                                DateFilterOption.WEEK -> {
                                    val d = inv.createdAt?.toDate() ?: try { sdf.parse(inv.billDate) } catch (_: Exception) { null }
                                    d != null && !d.before(weekAgo)
                                }
                                DateFilterOption.DRAFTS -> inv.draftFlag || inv.pendingNumberFlag
                            }
                            matchesSearch && matchesDate
                        }
                    }

                    if (filtered.isEmpty()) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(
                                    imageVector = Icons.Default.ReceiptLong,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(54.dp)
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    text = "Abhi koi bill maujood nahi hai",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Ink
                                )
                                Text(
                                    text = "Naya bill banane ke liye home screen par jayein.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    } else {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            contentPadding = PaddingValues(bottom = 24.dp)
                        ) {
                            items(filtered, key = { it.id }) { invoice ->
                                UserInvoiceCard(
                                    invoice = invoice,
                                    settings = settings,
                                    onEdit = { onEditInvoice(invoice) },
                                    onReprint = { onReprintInvoice(invoice) },
                                    onDeleteClick = { pendingDeleteInvoice = invoice }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    pendingDeleteInvoice?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDeleteInvoice = null },
            title = { Text("Bill Delete Karein?") },
            text = { Text("Kya aap waqai ${target.invoiceNumber} (${target.customerName}) ko delete karna chahte hain?") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteInvoice(target)
                        pendingDeleteInvoice = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Danger),
                    modifier = Modifier.testTag("confirm_delete_invoice_button")
                ) {
                    Text("Haan, Delete Karein")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteInvoice = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun UserInvoiceCard(
    invoice: InvoiceRecord,
    settings: PublicSettings,
    onEdit: () -> Unit,
    onReprint: () -> Unit,
    onDeleteClick: () -> Unit
) {
    val paymentStatus = invoice.parsedPaymentStatus()
    val orderStatus = invoice.parsedOrderStatus()

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = invoice.invoiceNumber.ifBlank { "DRAFT" },
                        style = MaterialTheme.typography.titleLarge,
                        color = Teal,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${invoice.customerName}  •  ${invoice.customerMobile}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Ink
                    )
                }
                Text(
                    text = invoice.billDate,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(color = SoftTealBg, shape = RoundedCornerShape(6.dp)) {
                    Text(
                        text = "Order: ${orderStatus.romanLabel}",
                        style = MaterialTheme.typography.labelSmall,
                        color = Teal,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
                val payBg = when (paymentStatus) {
                    PaymentStatus.PAID -> Color(0xFFDCFCE7)
                    PaymentStatus.PARTIAL -> Color(0xFFFEF3C7)
                    PaymentStatus.UNPAID -> SoftOrangeBg
                }
                val payFg = when (paymentStatus) {
                    PaymentStatus.PAID -> Color(0xFF15803D)
                    PaymentStatus.PARTIAL -> Color(0xFFB45309)
                    PaymentStatus.UNPAID -> OrangeAccent
                }
                Surface(color = payBg, shape = RoundedCornerShape(6.dp)) {
                    Text(
                        text = paymentStatus.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = payFg,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
                if (invoice.draftFlag || invoice.pendingNumberFlag) {
                    Surface(color = Color(0xFFE2E8F0), shape = RoundedCornerShape(6.dp)) {
                        Text(
                            text = if (invoice.draftFlag) "Draft" else "Sync Pending",
                            style = MaterialTheme.typography.labelSmall,
                            color = Ink,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Items: ${invoice.itemCount}  |  T.FIT: ${BillingCalculator.formatDecimal(invoice.totalTFit)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "Total: ${BillingCalculator.formatMoney(invoice.totalAmount, settings.currency)}",
                        style = MaterialTheme.typography.titleSmall,
                        color = Ink
                    )
                    Text(
                        text = "Balance: ${BillingCalculator.formatMoney(invoice.balanceAmount, settings.currency)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = OrangeAccent,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onEdit,
                    modifier = Modifier.weight(1f).height(48.dp)
                ) {
                    Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Edit")
                }
                Button(
                    onClick = onReprint,
                    colors = ButtonDefaults.buttonColors(containerColor = Teal),
                    modifier = Modifier.weight(1f).height(48.dp)
                ) {
                    Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Reprint")
                }
                IconButton(
                    onClick = onDeleteClick,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(Icons.Default.Delete, contentDescription = "Delete Bill", tint = Danger)
                }
            }
        }
    }
}
