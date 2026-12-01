package com.example.domain.model

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

object MoneyFormat {
  private val hundred = BigDecimal(100)

  fun formatCents(cents: Long, currency: CurrencyOption, showPositiveSign: Boolean = false): String {
    val isNegative = cents < 0
    val absCents = abs(cents)
    val major = absCents / 100
    val minor = absCents % 100
    val numberFmt = NumberFormat.getIntegerInstance(Locale.US)
    val majorFormatted = numberFmt.format(major)
    val minorFormatted = minor.toString().padStart(2, '0')
    val prefix =
      when {
        isNegative -> "-"
        showPositiveSign && cents > 0 -> "+"
        else -> ""
      }
    return "$prefix${currency.symbol} $majorFormatted.$minorFormatted"
  }

  fun formatCentsPlain(cents: Long): String {
    val isNegative = cents < 0
    val absCents = abs(cents)
    val major = absCents / 100
    val minor = absCents % 100
    val prefix = if (isNegative) "-" else ""
    return "$prefix$major.${minor.toString().padStart(2, '0')}"
  }

  fun parseCentsOrNull(input: String): Long? {
    val cleaned = input.trim().replace(",", "")
    if (cleaned.isEmpty()) return null
    return try {
      val bd = BigDecimal(cleaned)
      if (bd < BigDecimal.ZERO) return null
      bd.multiply(hundred).setScale(0, RoundingMode.HALF_UP).longValueExact()
    } catch (_: Exception) {
      null
    }
  }

  fun parseSignedCentsOrNull(input: String): Long? {
    val cleaned = input.trim().replace(",", "")
    if (cleaned.isEmpty()) return null
    return try {
      val bd = BigDecimal(cleaned)
      bd.multiply(hundred).setScale(0, RoundingMode.HALF_UP).longValueExact()
    } catch (_: Exception) {
      null
    }
  }

  fun calculateMarginPercent(revenueCents: Long, costCents: Long): Double {
    if (revenueCents <= 0L) return 0.0
    val profit = revenueCents - costCents
    return (profit.toDouble() / revenueCents.toDouble()) * 100.0
  }

  fun formatPercent(value: Double): String =
    String.format(Locale.US, "%.1f%%", value)

  fun formatTaxRateBps(bps: Int): String {
    val pct = bps / 100.0
    return if (bps % 100 == 0) "${bps / 100}%" else String.format(Locale.US, "%.1f%%", pct)
  }

  fun parseTaxRateBpsOrNull(input: String): Int? {
    val cleaned = input.trim().replace("%", "").replace(",", "")
    if (cleaned.isEmpty()) return null
    return try {
      val bd = BigDecimal(cleaned)
      if (bd < BigDecimal.ZERO || bd > BigDecimal(100)) return null
      bd.multiply(hundred).setScale(0, RoundingMode.HALF_UP).intValueExact()
    } catch (_: Exception) {
      null
    }
  }

  fun calculateDisplayTax(
    amountCents: Long,
    taxRateBps: Int,
    inclusive: Boolean,
  ): TaxDisplayInfo {
    if (amountCents <= 0L || taxRateBps <= 0) {
      return TaxDisplayInfo(
        netCents = amountCents,
        taxCents = 0L,
        grossCents = amountCents,
        ratePercentLabel = formatTaxRateBps(taxRateBps),
        isInclusive = inclusive,
      )
    }
    val amountBd = BigDecimal(amountCents)
    val rateBd = BigDecimal(taxRateBps)
    val tenThousand = BigDecimal(10_000)

    return if (inclusive) {
      // tax = amount * bps / (10000 + bps)
      val taxCents =
        amountBd
          .multiply(rateBd)
          .divide(tenThousand.add(rateBd), 0, RoundingMode.HALF_UP)
          .longValueExact()
      TaxDisplayInfo(
        netCents = amountCents - taxCents,
        taxCents = taxCents,
        grossCents = amountCents,
        ratePercentLabel = formatTaxRateBps(taxRateBps),
        isInclusive = true,
      )
    } else {
      val taxCents =
        amountBd
          .multiply(rateBd)
          .divide(tenThousand, 0, RoundingMode.HALF_UP)
          .longValueExact()
      TaxDisplayInfo(
        netCents = amountCents,
        taxCents = taxCents,
        grossCents = amountCents + taxCents,
        ratePercentLabel = formatTaxRateBps(taxRateBps),
        isInclusive = false,
      )
    }
  }

  fun formatTimestamp(epochMillis: Long): String {
    val fmt = SimpleDateFormat("MMM d, yyyy · HH:mm", Locale.getDefault())
    return fmt.format(Date(epochMillis))
  }

  fun formatShortDate(epochMillis: Long): String {
    val fmt = SimpleDateFormat("MMM d", Locale.getDefault())
    return fmt.format(Date(epochMillis))
  }

  fun formatMonthLabel(epochMillis: Long): String {
    val fmt = SimpleDateFormat("MMM yy", Locale.getDefault())
    return fmt.format(Date(epochMillis))
  }
}
