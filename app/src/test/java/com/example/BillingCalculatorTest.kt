package com.example

import com.example.core.calc.BillingCalculator
import com.example.core.calc.ValidationResult
import com.example.core.model.BillItemDraft
import com.example.core.model.PaymentStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BillingCalculatorTest {

  @Test
  fun ft_calculation_matchesHeightTimesLengthDividedBy144() {
    val ft = BillingCalculator.calculateFt(height = 12.0, length = 24.0)
    assertEquals(2.0, ft, 0.0001)

    // 13 x 38 / 144 = 3.430555...
    val labelFt = BillingCalculator.calculateFt(height = 13.0, length = 38.0)
    assertEquals(494.0 / 144.0, labelFt, 0.0001)
  }

  @Test
  fun tFit_and_total_and_balance_areAccurate() {
    val calc = BillingCalculator.computeItem(
      height = 12.0,
      length = 24.0,
      qty = 5,
      rate = 50.0
    )
    assertEquals(2.0, calc.ft, 0.0001)
    assertEquals(10.0, calc.tFit, 0.0001)
    assertEquals(500.0, calc.total, 0.0001)

    val balance = BillingCalculator.calculateBalance(total = calc.total, advance = 150.0)
    assertEquals(350.0, balance, 0.0001)
  }

  @Test
  fun gauge_neverChangesCalculations() {
    val draft16g = BillItemDraft(heightText = "13", lengthText = "38", gauge = "16", qtyText = "2", rateText = "45")
    val draft22g = draft16g.copy(gauge = "22")
    val draftCustom = draft16g.copy(gauge = "10 SWG")

    val c1 = BillingCalculator.computeDraftItem(draft16g)
    val c2 = BillingCalculator.computeDraftItem(draft22g)
    val c3 = BillingCalculator.computeDraftItem(draftCustom)

    assertEquals(c1.ft, c2.ft, 0.00001)
    assertEquals(c1.tFit, c2.tFit, 0.00001)
    assertEquals(c1.total, c2.total, 0.00001)
    assertEquals(c1.total, c3.total, 0.00001)
  }

  @Test
  fun negativeNumbers_and_advanceAboveTotal_areRejected() {
    val validItem = BillItemDraft(heightText = "12", lengthText = "12", gauge = "16", qtyText = "1", rateText = "100")

    // Advance above total (total = 100, advance = 150)
    val overAdvance = BillingCalculator.validateInvoiceForm(
      customerName = "Ali",
      customerMobile = "03001234567",
      items = listOf(validItem),
      advanceText = "150"
    )
    assertTrue(overAdvance is ValidationResult.Invalid)

    // Negative advance
    val negAdvance = BillingCalculator.validateInvoiceForm(
      customerName = "Ali",
      customerMobile = "03001234567",
      items = listOf(validItem),
      advanceText = "-10"
    )
    assertTrue(negAdvance is ValidationResult.Invalid)

    // Negative rate or height
    val negItem = BillingCalculator.validateInvoiceForm(
      customerName = "Ali",
      customerMobile = "03001234567",
      items = listOf(validItem.copy(heightText = "-5", rateText = "-20")),
      advanceText = "0"
    )
    assertTrue(negItem is ValidationResult.Invalid)
  }

  @Test
  fun missingRequiredCustomerFields_areRejected_and_validFormPasses() {
    val item = BillItemDraft(heightText = "24", lengthText = "12", gauge = "16", qtyText = "3", rateText = "45")
    val missingName = BillingCalculator.validateInvoiceForm(
      customerName = "",
      customerMobile = "03001234567",
      items = listOf(item),
      advanceText = "50"
    )
    assertTrue(missingName is ValidationResult.Invalid)

    val badMobile = BillingCalculator.validateInvoiceForm(
      customerName = "Bilal",
      customerMobile = "123",
      items = listOf(item),
      advanceText = "50"
    )
    assertTrue(badMobile is ValidationResult.Invalid)

    val valid = BillingCalculator.validateInvoiceForm(
      customerName = "Bilal Steel",
      customerMobile = "03001234567",
      items = listOf(item),
      advanceText = "100"
    )
    assertTrue(valid is ValidationResult.Valid)

    val totals = BillingCalculator.computeInvoiceTotals(listOf(item), 100.0)
    assertEquals(6.0, totals.totalTFit, 0.001)
    assertEquals(270.0, totals.totalAmount, 0.01)
    assertEquals(170.0, totals.balanceAmount, 0.01)
    assertEquals(PaymentStatus.PARTIAL, totals.paymentStatus)
  }
}
