package com.example

import com.example.domain.model.CurrencyOption
import com.example.domain.model.MoneyFormat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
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
}
