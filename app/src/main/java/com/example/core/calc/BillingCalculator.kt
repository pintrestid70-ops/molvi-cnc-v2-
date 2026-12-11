package com.example.core.calc

import com.example.core.model.BillItemDraft
import com.example.core.model.PaymentStatus
import java.util.Locale
import kotlin.math.roundToLong

data class ItemCalculation(
    val ft: Double,
    val tFit: Double,
    val total: Double
)

data class InvoiceTotals(
    val totalTFit: Double,
    val totalAmount: Double,
    val advanceAmount: Double,
    val balanceAmount: Double,
    val paymentStatus: PaymentStatus
)

sealed interface ValidationResult {
    data object Valid : ValidationResult
    data class Invalid(val errors: List<String>) : ValidationResult
}

object BillingCalculator {

    /**
     * FT = Height * Length / 144
     * Gauge is NEVER used in calculations.
     */
    fun calculateFt(height: Double, length: Double): Double {
        if (height <= 0.0 || length <= 0.0 || height.isNaN() || length.isNaN()) return 0.0
        return (height * length) / 144.0
    }

    /**
     * T.FIT = FT * Q
     */
    fun calculateTFit(ft: Double, qty: Int): Double {
        if (ft <= 0.0 || qty <= 0 || ft.isNaN()) return 0.0
        return ft * qty
    }

    /**
     * Total = T.FIT * Rate
     */
    fun calculateItemTotal(tFit: Double, rate: Double): Double {
        if (tFit <= 0.0 || rate < 0.0 || tFit.isNaN() || rate.isNaN()) return 0.0
        return tFit * rate
    }

    /**
     * Balance = Total - Advance
     */
    fun calculateBalance(total: Double, advance: Double): Double {
        val safeTotal = if (total.isNaN() || total < 0.0) 0.0 else total
        val safeAdvance = if (advance.isNaN() || advance < 0.0) 0.0 else advance
        return safeTotal - safeAdvance
    }

    fun computeItem(height: Double, length: Double, qty: Int, rate: Double): ItemCalculation {
        val ft = calculateFt(height, length)
        val tFit = calculateTFit(ft, qty)
        val total = calculateItemTotal(tFit, rate)
        return ItemCalculation(ft = ft, tFit = tFit, total = total)
    }

    fun computeDraftItem(item: BillItemDraft): ItemCalculation {
        val h = item.heightText.toDoubleOrNull() ?: 0.0
        val l = item.lengthText.toDoubleOrNull() ?: 0.0
        val q = item.qtyText.toIntOrNull() ?: 0
        val r = item.rateText.toDoubleOrNull() ?: 0.0
        return computeItem(h, l, q, r)
    }

    fun computeInvoiceTotals(items: List<BillItemDraft>, advance: Double): InvoiceTotals {
        var sumTFit = 0.0
        var sumTotal = 0.0
        items.forEach { item ->
            val calc = computeDraftItem(item)
            sumTFit += calc.tFit
            sumTotal += calc.total
        }
        val roundedTotal = round2(sumTotal)
        val safeAdvance = round2(advance.coerceAtLeast(0.0))
        val balance = round2(calculateBalance(roundedTotal, safeAdvance))
        val status = derivePaymentStatus(roundedTotal, safeAdvance)
        return InvoiceTotals(
            totalTFit = sumTFit,
            totalAmount = roundedTotal,
            advanceAmount = safeAdvance,
            balanceAmount = balance,
            paymentStatus = status
        )
    }

    fun derivePaymentStatus(totalAmount: Double, advanceAmount: Double): PaymentStatus {
        return when {
            totalAmount <= 0.0 -> PaymentStatus.UNPAID
            advanceAmount >= totalAmount - 0.01 -> PaymentStatus.PAID
            advanceAmount > 0.0 -> PaymentStatus.PARTIAL
            else -> PaymentStatus.UNPAID
        }
    }

    fun validateInvoiceForm(
        customerName: String,
        customerMobile: String,
        items: List<BillItemDraft>,
        advanceText: String
    ): ValidationResult {
        val errors = mutableListOf<String>()

        if (customerName.trim().length < 2) {
            errors.add("Naam darj karna zaroori hai (kam az kam 2 harf).")
        }
        val digits = customerMobile.filter { it.isDigit() }
        if (digits.length < 7) {
            errors.add("Sahi Mobile number darj karein (kam az kam 7 hindse).")
        }

        if (items.isEmpty()) {
            errors.add("Kam az kam ek item shamil karein.")
        } else {
            items.forEachIndexed { idx, item ->
                val num = idx + 1
                val h = item.heightText.toDoubleOrNull()
                val l = item.lengthText.toDoubleOrNull()
                val q = item.qtyText.toIntOrNull()
                val r = item.rateText.toDoubleOrNull()

                if (h == null || h <= 0.0) {
                    errors.add("Item $num: Sahi Height darj karein (0 se zyada).")
                }
                if (l == null || l <= 0.0) {
                    errors.add("Item $num: Sahi Length darj karein (0 se zyada).")
                }
                if (q == null || q < 1) {
                    errors.add("Item $num: Q (Pc) kam az kam 1 hona chahiye.")
                }
                if (r == null || r < 0.0) {
                    errors.add("Item $num: Rate manfi (negative) nahi ho sakta.")
                }
            }
        }

        val advance = if (advanceText.isBlank()) 0.0 else advanceText.toDoubleOrNull()
        if (advance == null || advance < 0.0) {
            errors.add("Advance manfi (negative) ya ghalat nahi ho sakta.")
        } else {
            val totals = computeInvoiceTotals(items, 0.0)
            if (totals.totalAmount > 0.0 && advance > totals.totalAmount + 0.01) {
                errors.add("Advance kul Total (${formatMoney(totals.totalAmount)}) se zyada nahi ho sakta.")
            } else if (totals.totalAmount <= 0.0 && advance > 0.0) {
                errors.add("Jab Total 0 ho to Advance 0 se zyada nahi ho sakta.")
            }
        }

        return if (errors.isEmpty()) ValidationResult.Valid else ValidationResult.Invalid(errors)
    }

    fun round2(value: Double): Double {
        if (value.isNaN() || value.isInfinite()) return 0.0
        return (value * 100.0).roundToLong() / 100.0
    }

    fun formatDecimal(value: Double, decimals: Int = 2): String {
        val safe = if (value.isNaN() || value.isInfinite()) 0.0 else value
        return String.format(Locale.US, "%.${decimals}f", safe)
    }

    fun formatMoney(amount: Double, currency: String = "Rs."): String {
        val safe = if (amount.isNaN() || amount.isInfinite()) 0.0 else amount
        val rounded = round2(safe)
        val formatted = if (rounded % 1.0 == 0.0) {
            String.format(Locale.US, "%,.0f", rounded)
        } else {
            String.format(Locale.US, "%,.2f", rounded)
        }
        return "$currency $formatted"
    }
}
