package com.example.ui.user

import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.core.calc.BillingCalculator
import com.example.core.model.BillItemDraft
import com.example.core.model.PublicSettings
import com.example.ui.theme.Danger
import com.example.ui.theme.Ink
import com.example.ui.theme.Line
import com.example.ui.theme.OrangeAccent
import com.example.ui.theme.SoftOrangeBg
import com.example.ui.theme.SoftTealBg
import com.example.ui.theme.Teal

@Composable
fun ItemDraftCard(
    index: Int,
    item: BillItemDraft,
    settings: PublicSettings,
    canRemove: Boolean,
    onUpdateField: (
        designNo: String?,
        heightText: String?,
        lengthText: String?,
        gauge: String?,
        qtyText: String?,
        rateText: String?,
        updateRateOnGauge: Boolean
    ) -> Unit,
    onCopy: () -> Unit,
    onRemove: () -> Unit,
    onZoomPhoto: () -> Unit,
    modifier: Modifier = Modifier
) {
    val calc = remember(item.heightText, item.lengthText, item.qtyText, item.rateText) {
        BillingCalculator.computeDraftItem(item)
    }
    var gaugeExpanded by remember { mutableStateOf(false) }

    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFFFAFBFD)),
        border = BorderStroke(1.dp, Line),
        modifier = modifier
            .fillMaxWidth()
            .testTag("item_card_${index + 1}")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Item ${index + 1}",
                    style = MaterialTheme.typography.titleMedium,
                    color = Ink,
                    fontWeight = FontWeight.Bold
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(
                        onClick = onCopy,
                        modifier = Modifier.height(40.dp).testTag("copy_item_${index + 1}"),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Icon(Icons.Default.ContentCopy, contentDescription = "Copy", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Copy", style = MaterialTheme.typography.labelMedium)
                    }
                    if (canRemove) {
                        OutlinedButton(
                            onClick = onRemove,
                            modifier = Modifier.height(40.dp).testTag("remove_item_${index + 1}"),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Icon(Icons.Default.DeleteOutline, contentDescription = "Remove", tint = Danger, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Hatayein", color = Danger, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }

            if (item.photoUri.isNotBlank()) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(onClick = onZoomPhoto)
                            .testTag("item_photo_thumb_${index + 1}")
                    ) {
                        AsyncImage(
                            model = Uri.parse(item.photoUri),
                            contentDescription = "Item ${index + 1} label photo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.matchParentSize()
                        )
                        Surface(
                            color = Color.Black.copy(alpha = 0.55f),
                            shape = RoundedCornerShape(6.dp),
                            modifier = Modifier.align(Alignment.BottomEnd).padding(3.dp)
                        ) {
                            Icon(
                                Icons.Default.ZoomIn,
                                contentDescription = "Zoom",
                                tint = Color.White,
                                modifier = Modifier.size(14.dp).padding(2.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(10.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        if (item.aiNoteVisible) {
                            Surface(color = SoftOrangeBg, shape = RoundedCornerShape(6.dp)) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Default.Info, contentDescription = null, tint = OrangeAccent, modifier = Modifier.size(14.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "Size check kar lein",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = OrangeAccent,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                        if (!item.aiError.isNullOrBlank()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            val isOcrInfo = item.aiError.startsWith("Device OCR")
                            Text(
                                text = item.aiError,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (isOcrInfo) MaterialTheme.colorScheme.onSurfaceVariant else Danger
                            )
                        } else {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Photo par tap kar ke zoom, retake ya remove karein.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Height & Length
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = item.heightText,
                    onValueChange = { onUpdateField(null, it, null, null, null, null, false) },
                    label = { Text("Height *") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f).testTag("item_height_${index + 1}")
                )
                OutlinedTextField(
                    value = item.lengthText,
                    onValueChange = { onUpdateField(null, null, it, null, null, null, false) },
                    label = { Text("Length *") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f).testTag("item_length_${index + 1}")
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Gauge (Dropdown + Free Typing) & Q (Pc)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    OutlinedTextField(
                        value = item.gauge,
                        onValueChange = { onUpdateField(null, null, null, it, null, null, false) },
                        label = { Text("Gauge") },
                        singleLine = true,
                        trailingIcon = {
                            IconButton(onClick = { gaugeExpanded = true }) {
                                Icon(Icons.Default.ArrowDropDown, contentDescription = "Gauge list")
                            }
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth().testTag("item_gauge_${index + 1}")
                    )
                    DropdownMenu(
                        expanded = gaugeExpanded,
                        onDismissRequest = { gaugeExpanded = false }
                    ) {
                        settings.gauges.forEach { g ->
                            DropdownMenuItem(
                                text = {
                                    Text("${g}g (${settings.currency} ${BillingCalculator.formatDecimal(settings.rateForGauge(g), 0)})")
                                },
                                onClick = {
                                    gaugeExpanded = false
                                    onUpdateField(null, null, null, g, null, null, true)
                                }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = item.qtyText,
                    onValueChange = { onUpdateField(null, null, null, null, it, null, false) },
                    label = { Text("Q (Pc) *") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(0.9f).testTag("item_qty_${index + 1}")
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Rate & Design No
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = item.rateText,
                    onValueChange = { onUpdateField(null, null, null, null, null, it, false) },
                    label = { Text("Rate (${settings.currency}) *") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f).testTag("item_rate_${index + 1}")
                )
                OutlinedTextField(
                    value = item.designNo,
                    onValueChange = { onUpdateField(it, null, null, null, null, null, false) },
                    label = { Text("Design No (optional)") },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f).testTag("item_design_${index + 1}")
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Live FT, T.FIT, Total Bar
            Surface(
                color = SoftTealBg,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("FT", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
                        Text(
                            text = BillingCalculator.formatDecimal(calc.ft),
                            style = MaterialTheme.typography.titleSmall,
                            color = Ink
                        )
                    }
                    Column {
                        Text("T.FIT", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
                        Text(
                            text = BillingCalculator.formatDecimal(calc.tFit),
                            style = MaterialTheme.typography.titleSmall,
                            color = Ink
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("Total", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
                        Text(
                            text = BillingCalculator.formatMoney(calc.total, settings.currency),
                            style = MaterialTheme.typography.titleMedium,
                            color = Teal,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}
