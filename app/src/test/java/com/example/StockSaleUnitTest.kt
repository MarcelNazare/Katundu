package com.example

import com.example.domain.model.CurrencyOption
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
}
