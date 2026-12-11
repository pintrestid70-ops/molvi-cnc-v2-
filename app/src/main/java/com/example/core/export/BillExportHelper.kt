package com.example.core.export

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import androidx.core.content.FileProvider
import com.example.core.calc.BillingCalculator
import com.example.core.model.InvoiceItemRecord
import com.example.core.model.InvoiceRecord
import com.example.core.model.PublicSettings
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

object BillExportHelper {

    fun generateInvoicePdf(
        context: Context,
        invoice: InvoiceRecord,
        items: List<InvoiceItemRecord>,
        settings: PublicSettings
    ): File {
        val outDir = File(context.cacheDir, "bills").apply { mkdirs() }
        val safeName = invoice.invoiceNumber.ifBlank { invoice.id }.replace(Regex("[^a-zA-Z0-9_-]"), "_")
        val pdfFile = File(outDir, "${safeName}.pdf")

        val doc = PdfDocument()
        val pageWidth = 595
        val pageHeight = 842
        var pageNumber = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
        var canvas: Canvas = page.canvas

        val inkPaint = Paint().apply {
            color = Color.parseColor("#14202B")
            textSize = 18f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val headerBgPaint = Paint().apply {
            color = Color.parseColor("#14202B")
        }
        val tealPaint = Paint().apply {
            color = Color.parseColor("#0F766E")
            textSize = 12f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val whiteTitlePaint = Paint().apply {
            color = Color.WHITE
            textSize = 20f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val whiteSubPaint = Paint().apply {
            color = Color.parseColor("#D5DCE2")
            textSize = 10.5f
            isAntiAlias = true
        }
        val bodyPaint = Paint().apply {
            color = Color.parseColor("#14202B")
            textSize = 11f
            isAntiAlias = true
        }
        val boldBodyPaint = Paint().apply {
            color = Color.parseColor("#14202B")
            textSize = 11f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val linePaint = Paint().apply {
            color = Color.parseColor("#D5DCE2")
            strokeWidth = 1f
        }

        // Top header bar
        canvas.drawRect(0f, 0f, pageWidth.toFloat(), 96f, headerBgPaint)
        canvas.drawText(settings.appName.ifBlank { "MOLVI CNC" }, 32f, 38f, whiteTitlePaint)
        canvas.drawText(settings.billHeader, 32f, 58f, whiteSubPaint)
        canvas.drawText("${settings.footerPhone}  |  ${settings.footerAddress}", 32f, 76f, whiteSubPaint)

        var y = 124f
        canvas.drawText("BILL NO: ${invoice.invoiceNumber}", 32f, y, inkPaint)
        canvas.drawText("Tareekh: ${invoice.billDate}", 410f, y, boldBodyPaint)
        y += 22f
        canvas.drawText("Customer: ${invoice.customerName}", 32f, y, boldBodyPaint)
        canvas.drawText("Mobile: ${invoice.customerMobile}", 320f, y, bodyPaint)
        y += 16f
        canvas.drawLine(32f, y, pageWidth - 32f, y, linePaint)
        y += 20f

        // Table header
        fun drawTableHeader(c: Canvas, topY: Float): Float {
            c.drawText("#", 32f, topY, tealPaint)
            c.drawText("Design", 56f, topY, tealPaint)
            c.drawText("H x L", 136f, topY, tealPaint)
            c.drawText("Gauge", 215f, topY, tealPaint)
            c.drawText("Q", 268f, topY, tealPaint)
            c.drawText("FT", 308f, topY, tealPaint)
            c.drawText("T.FIT", 365f, topY, tealPaint)
            c.drawText("Rate", 430f, topY, tealPaint)
            c.drawText("Total", 495f, topY, tealPaint)
            c.drawLine(32f, topY + 6f, pageWidth - 32f, topY + 6f, linePaint)
            return topY + 22f
        }

        y = drawTableHeader(canvas, y)

        items.forEachIndexed { idx, item ->
            if (y > pageHeight - 140) {
                doc.finishPage(page)
                pageNumber++
                page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
                canvas = page.canvas
                y = drawTableHeader(canvas, 48f)
            }
            canvas.drawText("${idx + 1}", 32f, y, bodyPaint)
            canvas.drawText(item.designNo.ifBlank { "-" }.take(12), 56f, y, bodyPaint)
            canvas.drawText("${BillingCalculator.formatDecimal(item.height, 1)}x${BillingCalculator.formatDecimal(item.length, 1)}", 136f, y, bodyPaint)
            canvas.drawText(item.gauge.ifBlank { "-" }, 215f, y, bodyPaint)
            canvas.drawText("${item.qty}", 268f, y, bodyPaint)
            canvas.drawText(BillingCalculator.formatDecimal(item.ft), 308f, y, bodyPaint)
            canvas.drawText(BillingCalculator.formatDecimal(item.tFit), 365f, y, bodyPaint)
            canvas.drawText(BillingCalculator.formatDecimal(item.rate, 0), 430f, y, bodyPaint)
            canvas.drawText(BillingCalculator.formatMoney(item.total, settings.currency), 495f, y, boldBodyPaint)
            y += 18f
        }

        y += 10f
        canvas.drawLine(32f, y, pageWidth - 32f, y, linePaint)
        y += 22f

        canvas.drawText("Kul T.FIT: ${BillingCalculator.formatDecimal(invoice.totalTFit)}", 32f, y, boldBodyPaint)
        canvas.drawText("Kul Total: ${BillingCalculator.formatMoney(invoice.totalAmount, settings.currency)}", 360f, y, boldBodyPaint)
        y += 18f
        canvas.drawText("Advance: ${BillingCalculator.formatMoney(invoice.advanceAmount, settings.currency)}", 360f, y, bodyPaint)
        y += 18f
        canvas.drawText("Baqaya Balance: ${BillingCalculator.formatMoney(invoice.balanceAmount, settings.currency)}", 360f, y, inkPaint)

        y += 32f
        if (settings.billTerms.isNotBlank()) {
            canvas.drawText("Sharaait: ${settings.billTerms}", 32f, y, bodyPaint)
            y += 18f
        }
        canvas.drawText(settings.billFooter, 32f, y, tealPaint)

        doc.finishPage(page)
        FileOutputStream(pdfFile).use { out -> doc.writeTo(out) }
        doc.close()
        return pdfFile
    }

    fun printPdfFile(context: Context, pdfFile: File, jobName: String) {
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
        val adapter = object : PrintDocumentAdapter() {
            override fun onLayout(
                oldAttributes: PrintAttributes?,
                newAttributes: PrintAttributes?,
                cancellationSignal: CancellationSignal?,
                callback: LayoutResultCallback?,
                extras: Bundle?
            ) {
                if (cancellationSignal?.isCanceled == true) {
                    callback?.onLayoutCancelled()
                    return
                }
                val info = PrintDocumentInfo.Builder(pdfFile.name)
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .build()
                callback?.onLayoutFinished(info, true)
            }

            override fun onWrite(
                pages: Array<out PageRange>?,
                destination: ParcelFileDescriptor?,
                cancellationSignal: CancellationSignal?,
                callback: WriteResultCallback?
            ) {
                try {
                    FileInputStream(pdfFile).use { input ->
                        FileOutputStream(destination?.fileDescriptor).use { output ->
                            input.copyTo(output)
                        }
                    }
                    callback?.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                } catch (e: Exception) {
                    callback?.onWriteFailed(e.message)
                }
            }
        }
        printManager.print(jobName, adapter, PrintAttributes.Builder().build())
    }

    fun shareBillOnWhatsApp(
        context: Context,
        invoice: InvoiceRecord,
        items: List<InvoiceItemRecord>,
        settings: PublicSettings,
        pdfFile: File? = null
    ) {
        val summary = buildString {
            appendLine("*${settings.appName}*")
            appendLine("Bill No: *${invoice.invoiceNumber}*")
            appendLine("Tareekh: ${invoice.billDate}")
            appendLine("Customer: ${invoice.customerName} (${invoice.customerMobile})")
            appendLine("--------------------")
            items.forEachIndexed { idx, item ->
                val designPart = if (item.designNo.isNotBlank()) " [D#${item.designNo}]" else ""
                appendLine(
                    "${idx + 1}. ${BillingCalculator.formatDecimal(item.height, 1)}x${BillingCalculator.formatDecimal(item.length, 1)}" +
                        " (${item.gauge}g) x${item.qty}$designPart = ${BillingCalculator.formatMoney(item.total, settings.currency)}"
                )
            }
            appendLine("--------------------")
            appendLine("Total T.FIT: ${BillingCalculator.formatDecimal(invoice.totalTFit)}")
            appendLine("Total: *${BillingCalculator.formatMoney(invoice.totalAmount, settings.currency)}*")
            appendLine("Advance: ${BillingCalculator.formatMoney(invoice.advanceAmount, settings.currency)}")
            appendLine("Balance: *${BillingCalculator.formatMoney(invoice.balanceAmount, settings.currency)}*")
            appendLine(settings.billFooter)
        }

        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            if (pdfFile != null && pdfFile.exists()) {
                val uri: Uri = FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    pdfFile
                )
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } else {
                type = "text/plain"
            }
            putExtra(Intent.EXTRA_TEXT, summary)
            setPackage("com.whatsapp")
        }

        try {
            context.startActivity(shareIntent)
        } catch (_: Exception) {
            // Fallback to system share chooser if WhatsApp is not installed
            shareIntent.setPackage(null)
            context.startActivity(Intent.createChooser(shareIntent, "Bill Share Karein"))
        }
    }

    fun generateModeratorCsvReport(
        context: Context,
        invoices: List<InvoiceRecord>,
        currency: String
    ): File {
        val outDir = File(context.cacheDir, "reports").apply { mkdirs() }
        val file = File(outDir, "molvi_cnc_report_${System.currentTimeMillis()}.csv")
        val sb = StringBuilder()
        sb.append("\uFEFF") // UTF-8 BOM for Excel
        sb.appendLine("BillNo,Date,Customer,Mobile,Items,TotalTFIT,TotalAmount($currency),Advance,Balance,PaymentStatus,OrderStatus")
        invoices.forEach { inv ->
            fun esc(s: String): String = "\"${s.replace("\"", "\"\"")}\""
            sb.appendLine(
                listOf(
                    esc(inv.invoiceNumber),
                    esc(inv.billDate),
                    esc(inv.customerName),
                    esc(inv.customerMobile),
                    inv.itemCount.toString(),
                    BillingCalculator.formatDecimal(inv.totalTFit),
                    BillingCalculator.formatDecimal(inv.totalAmount),
                    BillingCalculator.formatDecimal(inv.advanceAmount),
                    BillingCalculator.formatDecimal(inv.balanceAmount),
                    esc(inv.paymentStatus),
                    esc(inv.orderStatus)
                ).joinToString(",")
            )
        }
        file.writeText(sb.toString(), Charsets.UTF_8)
        return file
    }

    fun generateModeratorPdfReport(
        context: Context,
        invoices: List<InvoiceRecord>,
        dateRangeLabel: String,
        settings: PublicSettings
    ): File {
        val outDir = File(context.cacheDir, "reports").apply { mkdirs() }
        val file = File(outDir, "molvi_cnc_report_${System.currentTimeMillis()}.pdf")

        val doc = PdfDocument()
        val pageWidth = 595
        val pageHeight = 842
        var pageNum = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
        var canvas = page.canvas

        val titlePaint = Paint().apply {
            color = Color.parseColor("#14202B")
            textSize = 18f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val subPaint = Paint().apply {
            color = Color.parseColor("#0F766E")
            textSize = 11.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val rowPaint = Paint().apply {
            color = Color.parseColor("#14202B")
            textSize = 10f
            isAntiAlias = true
        }
        val linePaint = Paint().apply {
            color = Color.parseColor("#D5DCE2")
            strokeWidth = 1f
        }

        canvas.drawText("${settings.appName} — Sales Report", 32f, 44f, titlePaint)
        canvas.drawText("Muddat: $dateRangeLabel   |   Kul Bills: ${invoices.size}", 32f, 64f, subPaint)

        val totalSales = invoices.sumOf { it.totalAmount }
        val totalAdv = invoices.sumOf { it.advanceAmount }
        val totalBal = invoices.sumOf { it.balanceAmount }
        val totalTFit = invoices.sumOf { it.totalTFit }
        canvas.drawText(
            "Total: ${BillingCalculator.formatMoney(totalSales, settings.currency)}  |  " +
                "Advance: ${BillingCalculator.formatMoney(totalAdv, settings.currency)}  |  " +
                "Balance: ${BillingCalculator.formatMoney(totalBal, settings.currency)}  |  " +
                "T.FIT: ${BillingCalculator.formatDecimal(totalTFit)}",
            32f,
            84f,
            rowPaint
        )
        canvas.drawLine(32f, 94f, pageWidth - 32f, 94f, linePaint)

        var y = 114f
        invoices.forEach { inv ->
            if (y > pageHeight - 48) {
                doc.finishPage(page)
                pageNum++
                page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
                canvas = page.canvas
                y = 48f
            }
            val line = "${inv.invoiceNumber}  |  ${inv.billDate}  |  ${inv.customerName.take(18)}  |  " +
                "${BillingCalculator.formatMoney(inv.totalAmount, settings.currency)}  |  " +
                "Bal: ${BillingCalculator.formatMoney(inv.balanceAmount, settings.currency)}  |  ${inv.orderStatus}"
            canvas.drawText(line, 32f, y, rowPaint)
            y += 16f
        }

        doc.finishPage(page)
        FileOutputStream(file).use { out -> doc.writeTo(out) }
        doc.close()
        return file
    }

    fun shareFile(context: Context, file: File, mimeType: String, chooserTitle: String) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, chooserTitle))
    }
}
