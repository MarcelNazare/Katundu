package com.example

import com.example.data.backup.ReceiptInvoiceGenerator
import com.example.data.local.SaleEntity
import com.example.data.local.SaleLineItemEntity
import com.example.data.local.SaleWithLineItems
import com.example.data.remote.AppUpdateChecker
import com.example.domain.model.AppSettings
import com.example.domain.model.CurrencyOption
import com.example.domain.model.DocumentKind
import com.example.domain.model.MoneyFormat
import com.example.domain.model.PriceRoundingRule
import com.example.domain.model.PricingCalculator
import com.example.domain.model.PricingCalculatorInput
import com.example.domain.model.PricingMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StockSaleUnitTest {

  @Test
  fun `exact cent parsing and formatting avoids floating point drift`() {
    assertEquals(1999L, MoneyFormat.parseCentsOrNull("19.99"))
    assertEquals(10050L, MoneyFormat.parseCentsOrNull("100.5"))
    assertEquals(250000L, MoneyFormat.parseCentsOrNull("2,500.00"))
    assertNull(MoneyFormat.parseCentsOrNull("-5.00"))
    assertNull(MoneyFormat.parseCentsOrNull("abc"))

    assertEquals("K 2,500.00", MoneyFormat.formatCents(250000L, CurrencyOption.ZMW))
    assertEquals("-$ 12.05", MoneyFormat.formatCents(-1205L, CurrencyOption.USD))
    assertEquals("+€ 45.00", MoneyFormat.formatCents(4500L, CurrencyOption.EUR, showPositiveSign = true))
  }

  @Test
  fun `display tax breakdown calculates inclusive and exclusive accurately`() {
    val inclusive = MoneyFormat.calculateDisplayTax(amountCents = 11600L, taxRateBps = 1600, inclusive = true)
    assertEquals(10000L, inclusive.netCents)
    assertEquals(1600L, inclusive.taxCents)
    assertEquals(11600L, inclusive.grossCents)

    val exclusive = MoneyFormat.calculateDisplayTax(amountCents = 10000L, taxRateBps = 1600, inclusive = false)
    assertEquals(10000L, exclusive.netCents)
    assertEquals(1600L, exclusive.taxCents)
    assertEquals(11600L, exclusive.grossCents)
  }

  @Test
  fun `pricing calculator solves target margin, markup, rounding, and break-even accurately`() {
    // 50.00 cost, 50% margin -> 100.00 selling price, 50.00 profit
    val marginResult =
      PricingCalculator.calculate(
        PricingCalculatorInput(
          mode = PricingMode.TARGET_MARGIN,
          unitCostCents = 5000L,
          targetPercentBps = 5000,
          batchUnits = 10,
          batchOverheadCents = 12000L,
        )
      )
    assertTrue(marginResult.isFeasible)
    assertEquals(10000L, marginResult.recommendedSellPriceCents)
    assertEquals(5000L, marginResult.profitPerUnitCents)
    assertEquals(50.0, marginResult.grossMarginPercent, 0.01)
    assertEquals(100.0, marginResult.markupPercent, 0.01)
    assertEquals(3, marginResult.breakEvenUnits) // ceil(12000 / 5000) = 3

    // 40.00 cost + 10.00 packaging = 50.00 landed, 60% markup -> 80.00 selling price
    val markupResult =
      PricingCalculator.calculate(
        PricingCalculatorInput(
          mode = PricingMode.TARGET_MARKUP,
          unitCostCents = 4000L,
          extraUnitCostCents = 1000L,
          targetPercentBps = 6000,
        )
      )
    assertEquals(8000L, markupResult.recommendedSellPriceCents)
    assertEquals(3000L, markupResult.profitPerUnitCents)
    assertEquals(37.5, markupResult.grossMarginPercent, 0.01)

    // Rounding .99 & infeasible margin guard
    assertEquals(7999L, PricingCalculator.applyRounding(8010L, PriceRoundingRule.POINT_99))
    assertEquals(8000L, PricingCalculator.applyRounding(7920L, PriceRoundingRule.NEAREST_FIVE))

    val infeasible =
      PricingCalculator.calculate(
        PricingCalculatorInput(
          mode = PricingMode.TARGET_MARGIN,
          unitCostCents = 5000L,
          targetPercentBps = 9500,
          paymentFeeBps = 1000,
        )
      )
    assertFalse(infeasible.isFeasible)
  }

  @Test
  fun `receipt invoice generator formats document numbers, filenames, and share text accurately`() {
    assertEquals("RCP-20261213-0042", ReceiptInvoiceGenerator.documentNumber("S-20261213-0042", DocumentKind.RECEIPT))
    assertEquals("INV-20261213-0042", ReceiptInvoiceGenerator.documentNumber("S-20261213-0042", DocumentKind.INVOICE))
    assertEquals("Katundu_Invoice_INV-20261213-0042.pdf", ReceiptInvoiceGenerator.suggestedPdfFilename("S-20261213-0042", DocumentKind.INVOICE))

    val saleWithLines =
      SaleWithLineItems(
        sale =
          SaleEntity(
            id = 7L,
            saleNumber = "S-20261213-0042",
            paymentMethod = "cash",
            subtotalCents = 25000L,
            discountCents = 2000L,
            totalCents = 23000L,
            totalCostCents = 14000L,
            note = "Delivered at counter",
            customerName = "Chanda Mwansa",
            customerContact = "+260 97 000 1122",
            cashTenderedCents = 25000L,
            createdAt = 1_765_600_000_000L,
          ),
        lineItems =
          listOf(
            SaleLineItemEntity(
              id = 1L,
              saleId = 7L,
              itemId = 2L,
              itemNameSnapshot = "Arabica Coffee 250g",
              itemSkuSnapshot = "COF-250",
              quantity = 2,
              unitSellPriceCents = 12500L,
              unitCostCentsAtSale = 7000L,
              lineTotalCents = 25000L,
              lineCostCents = 14000L,
            )
          ),
      )

    val settings =
      AppSettings(
        currency = CurrencyOption.ZMW,
        showTaxBreakdown = true,
        taxRateBps = 1600,
        taxInclusive = true,
        businessName = "Lusaka Roasters",
        businessPhone = "+260 211 123456",
        businessAddress = "Cairo Rd, Lusaka",
        businessTaxId = "TPIN-100293",
        receiptFooter = "Keep this receipt for warranty.",
      )

    val invoiceText = ReceiptInvoiceGenerator.buildShareText(saleWithLines, settings, DocumentKind.INVOICE)
    assertTrue(invoiceText.contains("LUSAKA ROASTERS"))
    assertTrue(invoiceText.contains("INVOICE: INV-20261213-0042"))
    assertTrue(invoiceText.contains("BILL TO:\nChanda Mwansa"))
    assertTrue(invoiceText.contains("Tax ID / TPIN: TPIN-100293"))
    assertTrue(invoiceText.contains("Discount: -K 20.00"))
    assertTrue(invoiceText.contains("TOTAL: K 230.00"))
    assertTrue(invoiceText.contains("Cash Tendered: K 250.00"))
    assertTrue(invoiceText.contains("Change Due: K 20.00"))
    assertTrue(invoiceText.contains("Keep this receipt for warranty."))

    val receiptText = ReceiptInvoiceGenerator.buildShareText(saleWithLines, settings, DocumentKind.RECEIPT)
    assertTrue(receiptText.contains("RECEIPT: RCP-20261213-0042"))
    assertTrue(receiptText.contains("CUSTOMER:\nChanda Mwansa"))
  }

  @Test
  fun `app update checker compares semantic versions and formats APK sizes accurately`() {
    assertTrue(AppUpdateChecker.isNewerVersion("1.0", "v1.0.1"))
    assertTrue(AppUpdateChecker.isNewerVersion("1.0.0", "v1.1.0"))
    assertTrue(AppUpdateChecker.isNewerVersion("1.2.0-rc.1", "v1.2.0"))
    assertFalse(AppUpdateChecker.isNewerVersion("1.2.0", "v1.2.0"))
    assertFalse(AppUpdateChecker.isNewerVersion("1.2.0", "v1.2.0-rc.2"))
    assertFalse(AppUpdateChecker.isNewerVersion("1.3.0", "v1.2.9"))

    assertEquals("12.5 MB", AppUpdateChecker.formatApkSize((12.5 * 1024 * 1024).toLong()))
    assertEquals("", AppUpdateChecker.formatApkSize(0L))
  }
}
