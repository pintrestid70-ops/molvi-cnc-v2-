package com.example.ui.moderator

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.calc.BillingCalculator
import com.example.core.model.PublicSettings
import com.example.ui.theme.Ink
import com.example.ui.theme.Line
import com.example.ui.theme.OrangeAccent
import com.example.ui.theme.Teal
import com.example.ui.theme.parseHexColorOrDefault

@Composable
fun ModeratorAppControlTab(
    currentSettings: PublicSettings,
    canEdit: Boolean,
    onSave: (PublicSettings) -> Unit,
    onReset: () -> Unit,
    modifier: Modifier = Modifier
) {
    var draft by remember { mutableStateOf(currentSettings) }
    var gaugesText by remember { mutableStateOf(currentSettings.gauges.joinToString(", ")) }
    var defaultRateText by remember {
        mutableStateOf(BillingCalculator.formatDecimal(currentSettings.defaultRate, 0))
    }
    var aiModelDropdown by remember { mutableStateOf(false) }

    LaunchedEffect(currentSettings) {
        draft = currentSettings
        gaugesText = currentSettings.gauges.joinToString(", ")
        defaultRateText = BillingCalculator.formatDecimal(currentSettings.defaultRate, 0)
    }

    val previewHeader = parseHexColorOrDefault(draft.headerColorHex, Ink)
    val previewPrimary = parseHexColorOrDefault(draft.primaryColorHex, Teal)
    val previewAccent = parseHexColorOrDefault(draft.accentColorHex, OrangeAccent)

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Live Preview Card
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(previewHeader)
                            .padding(14.dp)
                    ) {
                        Column {
                            Text("LIVE PREVIEW", style = MaterialTheme.typography.labelSmall, color = Color(0xFF9FB0C0))
                            Text(draft.appName, style = MaterialTheme.typography.titleLarge, color = Color.White, fontWeight = FontWeight.Bold)
                            Text(draft.heroTitle, style = MaterialTheme.typography.bodyMedium, color = Color(0xFFD5DCE2))
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(color = previewAccent, shape = RoundedCornerShape(8.dp)) {
                            Text(
                                draft.createBillBtnLabel,
                                color = Color.White,
                                style = MaterialTheme.typography.labelMedium,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                        Surface(color = previewPrimary, shape = RoundedCornerShape(8.dp)) {
                            Text(
                                draft.dashboardBtnLabel,
                                color = Color.White,
                                style = MaterialTheme.typography.labelMedium,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                    }
                }
            }
        }

        // Action Buttons (Save & Reset)
        if (canEdit) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = {
                            val parsedGauges = gaugesText.split(",")
                                .map { it.trim().removeSuffix("g") }
                                .filter { it.isNotBlank() }
                                .ifEmpty { listOf("14", "16", "18", "20", "22", "24") }
                            val parsedRate = defaultRateText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 45.0
                            onSave(
                                draft.copy(
                                    gauges = parsedGauges,
                                    defaultRate = parsedRate
                                )
                            )
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Teal),
                        modifier = Modifier.weight(1.3f).height(48.dp).testTag("app_control_save_button")
                    ) {
                        Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Save (Live)")
                    }
                    OutlinedButton(
                        onClick = onReset,
                        modifier = Modifier.weight(1f).height(48.dp).testTag("app_control_reset_button")
                    ) {
                        Icon(Icons.Default.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Reset Default")
                    }
                }
            }
        } else {
            item {
                Surface(color = Color(0xFFFEF3C7), shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Text(
                        "Viewer role sirf dekh sakta hai. Tabdeeli ke liye Manager ya Owner hona zaroori hai.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF92400E),
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
        }

        // Section 1: Branding & Colors
        item {
            ControlSectionCard(title = "Branding aur Theme Colors") {
                OutlinedTextField(
                    value = draft.appName,
                    onValueChange = { draft = draft.copy(appName = it) },
                    label = { Text("App Name") },
                    enabled = canEdit,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("app_control_app_name")
                )
                OutlinedTextField(
                    value = draft.logoUrl,
                    onValueChange = { draft = draft.copy(logoUrl = it) },
                    label = { Text("Logo Image URL (optional)") },
                    enabled = canEdit,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                ColorPresetRow(
                    label = "Primary Teal",
                    hex = draft.primaryColorHex,
                    presets = listOf("#0F766E", "#0369A1", "#15803D", "#4338CA"),
                    enabled = canEdit,
                    onChange = { draft = draft.copy(primaryColorHex = it) }
                )
                ColorPresetRow(
                    label = "Accent Orange",
                    hex = draft.accentColorHex,
                    presets = listOf("#E8590C", "#D97706", "#DC2626", "#0D9488"),
                    enabled = canEdit,
                    onChange = { draft = draft.copy(accentColorHex = it) }
                )
                ColorPresetRow(
                    label = "Header Ink",
                    hex = draft.headerColorHex,
                    presets = listOf("#14202B", "#1E293B", "#0F172A", "#1F2937"),
                    enabled = canEdit,
                    onChange = { draft = draft.copy(headerColorHex = it) }
                )
            }
        }

        // Section 2: Show / Hide Sections
        item {
            ControlSectionCard(title = "Sections Show / Hide") {
                ToggleRow("Hero Section Dikhayein", draft.heroVisible, canEdit) { draft = draft.copy(heroVisible = it) }
                ToggleRow("Kaise Kaam Karta Hai Dikhayein", draft.howItWorksVisible, canEdit) { draft = draft.copy(howItWorksVisible = it) }
                ToggleRow("Photo Upload (AI) Dikhayein", draft.photoUploadVisible, canEdit) { draft = draft.copy(photoUploadVisible = it) }
                ToggleRow("Footer Dikhayein", draft.footerVisible, canEdit) { draft = draft.copy(footerVisible = it) }
            }
        }

        // Section 3: Titles, Headings, Buttons & Instructions
        item {
            ControlSectionCard(title = "Titles, Headings aur Buttons") {
                OutlinedTextField(value = draft.heroTitle, onValueChange = { draft = draft.copy(heroTitle = it) }, label = { Text("Hero Title") }, enabled = canEdit, modifier = Modifier.fillMaxWidth().testTag("app_control_hero_title"))
                OutlinedTextField(value = draft.heroSubtitle, onValueChange = { draft = draft.copy(heroSubtitle = it) }, label = { Text("Hero Subtitle") }, enabled = canEdit, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = draft.howItWorksTitle, onValueChange = { draft = draft.copy(howItWorksTitle = it) }, label = { Text("Kaise Kaam Karta Hai Heading") }, enabled = canEdit, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = draft.howItWorksStep1, onValueChange = { draft = draft.copy(howItWorksStep1 = it) }, label = { Text("Step 1") }, enabled = canEdit, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = draft.howItWorksStep2, onValueChange = { draft = draft.copy(howItWorksStep2 = it) }, label = { Text("Step 2") }, enabled = canEdit, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = draft.howItWorksStep3, onValueChange = { draft = draft.copy(howItWorksStep3 = it) }, label = { Text("Step 3") }, enabled = canEdit, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = draft.billFormTitle, onValueChange = { draft = draft.copy(billFormTitle = it) }, label = { Text("Bill Form Heading") }, enabled = canEdit, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = draft.step1Title, onValueChange = { draft = draft.copy(step1Title = it) }, label = { Text("Card 1 Title") }, enabled = canEdit, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = draft.step2Title, onValueChange = { draft = draft.copy(step2Title = it) }, label = { Text("Card 2 Title") }, enabled = canEdit, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = draft.step3Title, onValueChange = { draft = draft.copy(step3Title = it) }, label = { Text("Card 3 Title") }, enabled = canEdit, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = draft.createBillBtnLabel, onValueChange = { draft = draft.copy(createBillBtnLabel = it) }, label = { Text("Bill Banayein Button") }, enabled = canEdit, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = draft.dashboardBtnLabel, onValueChange = { draft = draft.copy(dashboardBtnLabel = it) }, label = { Text("Dashboard Button") }, enabled = canEdit, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = draft.newBillBtnLabel, onValueChange = { draft = draft.copy(newBillBtnLabel = it) }, label = { Text("Naya Bill Button") }, enabled = canEdit, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = draft.addItemBtnLabel, onValueChange = { draft = draft.copy(addItemBtnLabel = it) }, label = { Text("Add Item Button") }, enabled = canEdit, modifier = Modifier.fillMaxWidth())
            }
        }

        // Section 4: Currency, Rates & Gauges
        item {
            ControlSectionCard(title = "Currency, Default Rate aur Gauge Rates") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = draft.currency,
                        onValueChange = { draft = draft.copy(currency = it) },
                        label = { Text("Currency") },
                        enabled = canEdit,
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = defaultRateText,
                        onValueChange = { defaultRateText = it },
                        label = { Text("Default Rate") },
                        enabled = canEdit,
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = gaugesText,
                    onValueChange = { gaugesText = it },
                    label = { Text("Gauges List (comma separated)") },
                    enabled = canEdit,
                    modifier = Modifier.fillMaxWidth()
                )
                val gaugeKeys = gaugesText.split(",").map { it.trim().removeSuffix("g") }.filter { it.isNotBlank() }
                gaugeKeys.forEach { g ->
                    val rateStr = draft.gaugeRates[g]?.let { BillingCalculator.formatDecimal(it, 0) } ?: defaultRateText
                    OutlinedTextField(
                        value = rateStr,
                        onValueChange = { typed ->
                            val num = typed.toDoubleOrNull()
                            val nextMap = draft.gaugeRates.toMutableMap()
                            if (num != null && num >= 0.0) {
                                nextMap[g] = num
                            }
                            draft = draft.copy(gaugeRates = nextMap)
                        },
                        label = { Text("Gauge ${g}g Rate (${draft.currency})") },
                        enabled = canEdit,
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        // Section 5: Shop Details, Bill Header/Footer/Terms
        item {
            ControlSectionCard(title = "Shop Maloomat aur Bill Text") {
                OutlinedTextField(value = draft.footerShopName, onValueChange = { draft = draft.copy(footerShopName = it) }, label = { Text("Shop Name") }, enabled = canEdit, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = draft.footerPhone, onValueChange = { draft = draft.copy(footerPhone = it) }, label = { Text("Shop Phone") }, enabled = canEdit, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = draft.footerAddress, onValueChange = { draft = draft.copy(footerAddress = it) }, label = { Text("Shop Address") }, enabled = canEdit, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = draft.billHeader, onValueChange = { draft = draft.copy(billHeader = it) }, label = { Text("Bill Header") }, enabled = canEdit, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = draft.billFooter, onValueChange = { draft = draft.copy(billFooter = it) }, label = { Text("Bill Footer") }, enabled = canEdit, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = draft.billTerms, onValueChange = { draft = draft.copy(billTerms = it) }, label = { Text("Bill Terms & Conditions") }, enabled = canEdit, modifier = Modifier.fillMaxWidth())
            }
        }

        // Section 6: Announcement, Maintenance & AI Model
        item {
            ControlSectionCard(title = "Announcement, Maintenance aur AI Model") {
                OutlinedTextField(
                    value = draft.announcementBanner,
                    onValueChange = { draft = draft.copy(announcementBanner = it) },
                    label = { Text("Announcement Banner (khali = band)") },
                    enabled = canEdit,
                    modifier = Modifier.fillMaxWidth()
                )
                ToggleRow("Maintenance Mode Chalu Karein", draft.maintenanceEnabled, canEdit) {
                    draft = draft.copy(maintenanceEnabled = it)
                }
                if (draft.maintenanceEnabled) {
                    OutlinedTextField(
                        value = draft.maintenanceMessage,
                        onValueChange = { draft = draft.copy(maintenanceMessage = it) },
                        label = { Text("Maintenance Paigham") },
                        enabled = canEdit,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Box {
                    OutlinedButton(
                        onClick = { if (canEdit) aiModelDropdown = true },
                        enabled = canEdit,
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Text("AI Model: ${draft.aiModelName}")
                    }
                    DropdownMenu(
                        expanded = aiModelDropdown,
                        onDismissRequest = { aiModelDropdown = false }
                    ) {
                        listOf("gemini-4-hydrogen", "gemini-3.5-flash-lite", "gemini-3.8-flash").forEach { m ->
                            DropdownMenuItem(
                                text = { Text(m) },
                                onClick = {
                                    draft = draft.copy(aiModelName = m)
                                    aiModelDropdown = false
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ControlSectionCard(
    title: String,
    content: @Composable () -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = Ink, fontWeight = FontWeight.Bold)
            content()
        }
    }
}

@Composable
private fun ToggleRow(
    label: String,
    checked: Boolean,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = Ink, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange, enabled = enabled)
    }
}

@Composable
private fun ColorPresetRow(
    label: String,
    hex: String,
    presets: List<String>,
    enabled: Boolean,
    onChange: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        OutlinedTextField(
            value = hex,
            onValueChange = onChange,
            label = { Text("$label (Hex)") },
            enabled = enabled,
            singleLine = true,
            leadingIcon = {
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(parseHexColorOrDefault(hex, Teal))
                        .border(1.dp, Line, CircleShape)
                )
            },
            modifier = Modifier.fillMaxWidth()
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            presets.forEach { preset ->
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(parseHexColorOrDefault(preset, Teal))
                        .border(
                            width = if (hex.equals(preset, true)) 3.dp else 1.dp,
                            color = if (hex.equals(preset, true)) Ink else Line,
                            shape = CircleShape
                        )
                        .clickable(enabled = enabled) { onChange(preset) }
                )
            }
        }
    }
}
