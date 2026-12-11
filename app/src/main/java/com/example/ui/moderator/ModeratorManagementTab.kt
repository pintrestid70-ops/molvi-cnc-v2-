package com.example.ui.moderator

import android.widget.Toast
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.calc.BillingCalculator
import com.example.core.export.BillExportHelper
import com.example.core.model.AuditLogEntry
import com.example.core.model.InvoiceRecord
import com.example.core.model.PublicSettings
import com.example.core.model.UserProfile
import com.example.core.model.UserRole
import com.example.core.model.UserStatus
import com.example.ui.theme.Danger
import com.example.ui.theme.Ink
import com.example.ui.theme.OrangeAccent
import com.example.ui.theme.SoftOrangeBg
import com.example.ui.theme.SoftTealBg
import com.example.ui.theme.Teal
import com.example.ui.user.UiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class ManagementSubTab(val label: String) {
    USERS("Users & Staff"),
    REPORTS("Reports"),
    AUDIT("Audit Log"),
    SECURITY("App Lock")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ModeratorManagementTab(
    actor: UserProfile,
    usersState: UiState<List<UserProfile>>,
    invoicesState: UiState<List<InvoiceRecord>>,
    auditLogsState: UiState<List<AuditLogEntry>>,
    settings: PublicSettings,
    biometricEnabled: Boolean,
    onUpdateUserAccess: (UserProfile, UserRole, UserStatus) -> Unit,
    onToggleBiometric: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var subTab by remember { mutableStateOf(ManagementSubTab.USERS) }
    val sdf = remember { SimpleDateFormat("dd-MM-yyyy", Locale.US) }
    var startDateText by remember { mutableStateOf("01-01-2026") }
    var endDateText by remember { mutableStateOf(sdf.format(Date())) }
    var pickingStartDate by remember { mutableStateOf<Boolean?>(null) }

    val isOwner = actor.parsedRole() == UserRole.OWNER

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ManagementSubTab.entries.forEach { tab ->
                FilterChip(
                    selected = subTab == tab,
                    onClick = { subTab = tab },
                    label = { Text(tab.label, style = MaterialTheme.typography.labelMedium) }
                )
            }
        }

        when (subTab) {
            ManagementSubTab.USERS -> {
                when (usersState) {
                    is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = Teal)
                    }
                    is UiState.Error -> Text(usersState.message, color = Danger, modifier = Modifier.padding(16.dp))
                    is UiState.Success -> {
                        LazyColumn(
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(usersState.data, key = { it.uid.ifBlank { it.id } }) { user ->
                                UserAccessCard(
                                    target = user,
                                    isOwner = isOwner,
                                    isSelf = user.uid == actor.uid,
                                    onUpdate = { role, status -> onUpdateUserAccess(user, role, status) }
                                )
                            }
                        }
                    }
                }
            }

            ManagementSubTab.REPORTS -> {
                val allActiveInvoices = (invoicesState as? UiState.Success)?.data
                    ?.filter { !it.deletedFlag && !it.draftFlag }
                    .orEmpty()
                val filteredInvoices = remember(allActiveInvoices, startDateText, endDateText) {
                    val startDate = try { sdf.parse(startDateText) } catch (_: Exception) { null }
                    val endDate = try { sdf.parse(endDateText) } catch (_: Exception) { null }
                    allActiveInvoices.filter { inv ->
                        val invDate = try { sdf.parse(inv.billDate) } catch (_: Exception) { inv.createdAt?.toDate() }
                        if (invDate == null || startDate == null || endDate == null) true
                        else !invDate.before(startDate) && !invDate.after(Date(endDate.time + 86_399_000L))
                    }
                }

                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("Date Range Report Export", style = MaterialTheme.typography.titleLarge, color = Ink)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(
                                        value = startDateText,
                                        onValueChange = { startDateText = it },
                                        label = { Text("Shuru Tareekh") },
                                        trailingIcon = {
                                            IconButton(onClick = { pickingStartDate = true }) {
                                                Icon(Icons.Default.CalendarToday, contentDescription = null)
                                            }
                                        },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                    OutlinedTextField(
                                        value = endDateText,
                                        onValueChange = { endDateText = it },
                                        label = { Text("Aakhri Tareekh") },
                                        trailingIcon = {
                                            IconButton(onClick = { pickingStartDate = false }) {
                                                Icon(Icons.Default.CalendarToday, contentDescription = null)
                                            }
                                        },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                }

                                Surface(color = SoftTealBg, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        Text("Chune hue bills: ${filteredInvoices.size}", style = MaterialTheme.typography.titleSmall, color = Teal)
                                        Text(
                                            "Kul Sales: ${BillingCalculator.formatMoney(filteredInvoices.sumOf { it.totalAmount }, settings.currency)}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = Ink
                                        )
                                    }
                                }

                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Button(
                                        onClick = {
                                            if (filteredInvoices.isEmpty()) {
                                                Toast.makeText(context, "Is muddat mein koi bill nahi.", Toast.LENGTH_SHORT).show()
                                            } else {
                                                val file = BillExportHelper.generateModeratorPdfReport(
                                                    context,
                                                    filteredInvoices,
                                                    "$startDateText - $endDateText",
                                                    settings
                                                )
                                                BillExportHelper.shareFile(context, file, "application/pdf", "PDF Report Share Karein")
                                            }
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = Ink),
                                        modifier = Modifier.weight(1f).height(48.dp).testTag("export_pdf_report_button")
                                    ) {
                                        Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Export PDF")
                                    }
                                    Button(
                                        onClick = {
                                            if (filteredInvoices.isEmpty()) {
                                                Toast.makeText(context, "Is muddat mein koi bill nahi.", Toast.LENGTH_SHORT).show()
                                            } else {
                                                val file = BillExportHelper.generateModeratorCsvReport(
                                                    context,
                                                    filteredInvoices,
                                                    settings.currency
                                                )
                                                BillExportHelper.shareFile(context, file, "text/csv", "Excel CSV Share Karein")
                                            }
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = Teal),
                                        modifier = Modifier.weight(1f).height(48.dp).testTag("export_csv_report_button")
                                    ) {
                                        Icon(Icons.Default.TableChart, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Excel / CSV")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            ManagementSubTab.AUDIT -> {
                when (auditLogsState) {
                    is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = Teal)
                    }
                    is UiState.Error -> Text(auditLogsState.message, color = Danger, modifier = Modifier.padding(16.dp))
                    is UiState.Success -> {
                        if (auditLogsState.data.isEmpty()) {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Text("Abhi koi audit record nahi hai.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        } else {
                            LazyColumn(
                                contentPadding = PaddingValues(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(auditLogsState.data, key = { it.id }) { log ->
                                    val timeStr = log.createdAt?.toDate()?.let {
                                        SimpleDateFormat("dd-MM-yyyy HH:mm", Locale.US).format(it)
                                    } ?: "Abhi"
                                    Card(
                                        shape = RoundedCornerShape(12.dp),
                                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                                    ) {
                                        Column(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Text(log.action, style = MaterialTheme.typography.labelMedium, color = Teal, fontWeight = FontWeight.Bold)
                                                Text(timeStr, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Text(log.summary, style = MaterialTheme.typography.bodyMedium, color = Ink)
                                            Text("${log.actorEmail} (${log.actorRole})", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            ManagementSubTab.SECURITY -> {
                LazyColumn(contentPadding = PaddingValues(16.dp)) {
                    item {
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(18.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Fingerprint, contentDescription = null, tint = Teal, modifier = Modifier.size(28.dp))
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column {
                                        Text("Fingerprint App Lock", style = MaterialTheme.typography.titleMedium, color = Ink)
                                        Text(
                                            "Moderator Portal kholne par fingerprint ya device PIN poochega.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Switch(
                                    checked = biometricEnabled,
                                    onCheckedChange = onToggleBiometric
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (pickingStartDate != null) {
        val state = rememberDatePickerState()
        DatePickerDialog(
            onDismissRequest = { pickingStartDate = null },
            confirmButton = {
                TextButton(onClick = {
                    val millis = state.selectedDateMillis
                    if (millis != null) {
                        val formatted = sdf.format(Date(millis))
                        if (pickingStartDate == true) startDateText = formatted else endDateText = formatted
                    }
                    pickingStartDate = null
                }) { Text("Chunein") }
            },
            dismissButton = { TextButton(onClick = { pickingStartDate = null }) { Text("Cancel") } }
        ) {
            DatePicker(state = state)
        }
    }
}

@Composable
private fun UserAccessCard(
    target: UserProfile,
    isOwner: Boolean,
    isSelf: Boolean,
    onUpdate: (UserRole, UserStatus) -> Unit
) {
    val role = target.parsedRole()
    val status = target.parsedStatus()
    var roleMenuExpanded by remember { mutableStateOf(false) }

    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(target.displayName.ifBlank { target.email }, style = MaterialTheme.typography.titleMedium, color = Ink)
                    Text(target.email, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Surface(
                    color = when (status) {
                        UserStatus.ACTIVE -> Color(0xFFDCFCE7)
                        UserStatus.PENDING -> SoftOrangeBg
                        UserStatus.BLOCKED -> Color(0xFFFEE2E2)
                    },
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = "${role.label} • ${status.label}",
                        style = MaterialTheme.typography.labelSmall,
                        color = when (status) {
                            UserStatus.ACTIVE -> Color(0xFF15803D)
                            UserStatus.PENDING -> OrangeAccent
                            UserStatus.BLOCKED -> Danger
                        },
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            if (isOwner && !isSelf) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        OutlinedButton(
                            onClick = { roleMenuExpanded = true },
                            modifier = Modifier.fillMaxWidth().height(44.dp)
                        ) {
                            Text("Role: ${role.label}", style = MaterialTheme.typography.labelMedium)
                        }
                        DropdownMenu(expanded = roleMenuExpanded, onDismissRequest = { roleMenuExpanded = false }) {
                            listOf(UserRole.USER, UserRole.VIEWER, UserRole.MANAGER, UserRole.OWNER).forEach { r ->
                                DropdownMenuItem(
                                    text = { Text(r.label) },
                                    onClick = {
                                        roleMenuExpanded = false
                                        onUpdate(r, UserStatus.ACTIVE)
                                    }
                                )
                            }
                        }
                    }

                    if (status == UserStatus.PENDING) {
                        Button(
                            onClick = { onUpdate(if (role == UserRole.USER) UserRole.MANAGER else role, UserStatus.ACTIVE) },
                            colors = ButtonDefaults.buttonColors(containerColor = Teal),
                            modifier = Modifier.height(44.dp)
                        ) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Approve")
                        }
                    }

                    OutlinedButton(
                        onClick = {
                            val nextStatus = if (status == UserStatus.BLOCKED) UserStatus.ACTIVE else UserStatus.BLOCKED
                            onUpdate(role, nextStatus)
                        },
                        modifier = Modifier.height(44.dp)
                    ) {
                        Icon(Icons.Default.Block, contentDescription = null, tint = Danger, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(if (status == UserStatus.BLOCKED) "Unblock" else "Block", color = Danger)
                    }
                }
            }
        }
    }
}
