package com.example.ui.user

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.core.calc.BillingCalculator
import com.example.core.export.BillExportHelper
import com.example.core.model.InvoiceItemRecord
import com.example.core.model.InvoiceRecord
import com.example.core.model.PublicSettings
import com.example.ui.theme.Ink
import com.example.ui.theme.Line
import com.example.ui.theme.OrangeAccent
import com.example.ui.theme.SoftTealBg
import com.example.ui.theme.Teal

@Composable
fun GeneratedBillScreen(
    invoice: InvoiceRecord,
    items: List<InvoiceItemRecord>,
    settings: PublicSettings,
    onNewBill: () -> Unit,
    onBackToEdit: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { onBackToEdit() }
    val context = LocalContext.current

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(modifier = Modifier.fillMaxWidth().widthIn(max = 720.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(
                    onClick = onBackToEdit,
                    modifier = Modifier.testTag("bill_back_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Wapas")
                }
                Text(
                    text = "Tayyar Bill",
                    style = MaterialTheme.typography.headlineMedium,
                    color = Ink
                )
                Spacer(modifier = Modifier.width(48.dp))
            }

            Spacer(modifier = Modifier.height(10.dp))

            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    // Header
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Ink)
                            .padding(20.dp)
                    ) {
                        Text(
                            text = settings.appName,
                            style = MaterialTheme.typography.headlineLarge,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = settings.billHeader,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFD5DCE2)
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "${settings.footerPhone}  •  ${settings.footerAddress}",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF9FB0C0)
                        )
                    }

                    Column(modifier = Modifier.padding(18.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("Bill Number", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(
                                    text = invoice.invoiceNumber,
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = Teal,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Surface(
                                color = SoftTealBg,
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = invoice.billDate,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Teal,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }

                        if (invoice.pendingNumberFlag) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Surface(
                                color = Color(0xFFFEF3C7),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "Offline Draft: Internet aane par pakka INV number khud lag jayega.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFF92400E),
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))
                        HorizontalDivider(color = Line)
                        Spacer(modifier = Modifier.height(12.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Customer", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(invoice.customerName, style = MaterialTheme.typography.titleMedium, color = Ink)
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text("Mobile", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(invoice.customerMobile, style = MaterialTheme.typography.bodyMedium, color = Ink)
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        // Table Header
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Color(0xFFEDF1F5), RoundedCornerShape(8.dp))
                                .padding(horizontal = 10.dp, vertical = 8.dp)
                        ) {
                            Text("# / Design", modifier = Modifier.weight(1.2f), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                            Text("Size (G)", modifier = Modifier.weight(1.3f), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                            Text("Q / T.FIT", modifier = Modifier.weight(1.1f), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, textAlign = TextAlign.End)
                            Text("Total", modifier = Modifier.weight(1.1f), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, textAlign = TextAlign.End)
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        items.forEachIndexed { index, item ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1.2f)) {
                                    Text("${index + 1}", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                    if (item.designNo.isNotBlank()) {
                                        Text("D# ${item.designNo}", style = MaterialTheme.typography.bodySmall, color = Teal)
                                    }
                                }
                                Column(modifier = Modifier.weight(1.3f)) {
                                    Text(
                                        "${BillingCalculator.formatDecimal(item.height, 1)} × ${BillingCalculator.formatDecimal(item.length, 1)}",
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                    Text("Gauge ${item.gauge}  •  @${BillingCalculator.formatDecimal(item.rate, 0)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Column(modifier = Modifier.weight(1.1f), horizontalAlignment = Alignment.End) {
                                    Text("Q: ${item.qty}", style = MaterialTheme.typography.bodyMedium)
                                    Text("${BillingCalculator.formatDecimal(item.tFit)} TF", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Text(
                                    text = BillingCalculator.formatMoney(item.total, settings.currency),
                                    modifier = Modifier.weight(1.1f),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    textAlign = TextAlign.End
                                )
                            }
                            HorizontalDivider(color = Color(0xFFF1F5F9))
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        // Totals Box
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, Line, RoundedCornerShape(12.dp))
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SummaryRow("Kul T.FIT", BillingCalculator.formatDecimal(invoice.totalTFit))
                            SummaryRow("Kul Total", BillingCalculator.formatMoney(invoice.totalAmount, settings.currency), bold = true)
                            SummaryRow("Advance", BillingCalculator.formatMoney(invoice.advanceAmount, settings.currency))
                            HorizontalDivider(color = Line)
                            SummaryRow(
                                "Baqaya Balance",
                                BillingCalculator.formatMoney(invoice.balanceAmount, settings.currency),
                                bold = true,
                                valueColor = OrangeAccent
                            )
                        }

                        if (settings.billTerms.isNotBlank()) {
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = "Sharaait: ${settings.billTerms}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = settings.billFooter,
                            style = MaterialTheme.typography.labelMedium,
                            color = Teal
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = {
                        val pdf = BillExportHelper.generateInvoicePdf(context, invoice, items, settings)
                        BillExportHelper.printPdfFile(context, pdf, invoice.invoiceNumber)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Ink),
                    modifier = Modifier.weight(1f).height(50.dp).testTag("print_pdf_button"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Print / PDF")
                }

                Button(
                    onClick = {
                        val pdf = BillExportHelper.generateInvoicePdf(context, invoice, items, settings)
                        BillExportHelper.shareBillOnWhatsApp(context, invoice, items, settings, pdf)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF15803D)),
                    modifier = Modifier.weight(1f).height(50.dp).testTag("share_whatsapp_button"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("WhatsApp")
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        val pdf = BillExportHelper.generateInvoicePdf(context, invoice, items, settings)
                        BillExportHelper.shareFile(context, pdf, "application/pdf", "PDF Share Karein")
                    },
                    modifier = Modifier.weight(1f).height(48.dp).testTag("share_pdf_button"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("PDF Share")
                }

                Button(
                    onClick = onNewBill,
                    colors = ButtonDefaults.buttonColors(containerColor = OrangeAccent),
                    modifier = Modifier.weight(1f).height(48.dp).testTag("new_bill_button"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.AddCircleOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(settings.newBillBtnLabel)
                }
            }
        }
    }
}

@Composable
private fun SummaryRow(
    label: String,
    value: String,
    bold: Boolean = false,
    valueColor: Color = Ink
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = if (bold) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium,
            color = Ink
        )
        Text(
            text = value,
            style = if (bold) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium,
            color = valueColor
        )
    }
}
