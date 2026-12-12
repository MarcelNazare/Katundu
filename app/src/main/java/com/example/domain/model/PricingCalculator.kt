package com.example.domain.model

import java.math.BigDecimal
import java.math.RoundingMode

enum class PricingMode(val label: String) {
  TARGET_MARGIN("Target Margin"),
  TARGET_MARKUP("Target Markup"),
  FROM_PRICE("From Price"),
}

enum class PriceRoundingRule(val label: String) {
  EXACT("Exact"),
  WHOLE_ZERO(".00"),
  POINT_99(".99"),
  POINT_95(".95"),
  NEAREST_FIVE("Nearest 5"),
}

data class PricingCalculatorInput(
  val mode: PricingMode = PricingMode.TARGET_MARGIN,
  val unitCostCents: Long = 5000L,
  val extraUnitCostCents: Long = 0L,
  val targetPercentBps: Int = 3500, // 35.0%
  val manualSellPriceCents: Long = 8000L,
  val paymentFeeBps: Int = 0,
  val fixedFeeCents: Long = 0L,
  val includeTax: Boolean = false,
  val taxRateBps: Int = 1600,
  val taxInclusive: Boolean = true,
  val roundingRule: PriceRoundingRule = PriceRoundingRule.EXACT,
  val batchUnits: Int = 10,
  val batchOverheadCents: Long = 0L,
)

data class PricingCalculatorResult(
  val recommendedSellPriceCents: Long,
  val customerTotalPriceCents: Long,
  val netRevenueExTaxCents: Long,
  val baseCostPerUnitCents: Long,
  val paymentFeePerUnitCents: Long,
  val taxPerUnitCents: Long,
  val profitPerUnitCents: Long,
  val grossMarginPercent: Double,
  val markupPercent: Double,
  val isFeasible: Boolean,
  val infeasibilityReason: String? = null,
  val breakEvenUnits: Int?,
  val batchRevenueCents: Long,
  val batchTotalCostCents: Long,
  val batchNetProfitCents: Long,
)

object PricingCalculator {
  private val tenThousand = BigDecimal(10_000)

  fun calculate(input: PricingCalculatorInput): PricingCalculatorResult {
    val baseCost = (input.unitCostCents.coerceAtLeast(0L)) + (input.extraUnitCostCents.coerceAtLeast(0L))
    val feeRate = BigDecimal(input.paymentFeeBps.coerceIn(0, 9999)).divide(tenThousand, 8, RoundingMode.HALF_UP)
    val fixedFee = input.fixedFeeCents.coerceAtLeast(0L)
    val taxRate =
      if (input.includeTax && input.taxRateBps > 0) {
        BigDecimal(input.taxRateBps.coerceIn(0, 10_000)).divide(tenThousand, 8, RoundingMode.HALF_UP)
      } else {
        BigDecimal.ZERO
      }

    var isFeasible = true
    var infeasibilityReason: String? = null

    val rawSellPriceCents: Long =
      when (input.mode) {
        PricingMode.FROM_PRICE -> input.manualSellPriceCents.coerceAtLeast(0L)
        PricingMode.TARGET_MARGIN -> {
          val m = BigDecimal(input.targetPercentBps.coerceAtLeast(0)).divide(tenThousand, 8, RoundingMode.HALF_UP)
          val effectiveTaxMultiplier =
            if (input.includeTax && !input.taxInclusive) {
              // Price entered/listed is ex-tax; customer pays P * (1 + taxRate)
              BigDecimal.ONE.add(taxRate)
            } else {
              BigDecimal.ONE
            }

          // Net revenue per 1 unit of listed price P:
          // - if !includeTax: netRevFactor = 1, grossFactor = 1
          // - if includeTax && taxInclusive: netRevFactor = 1 / (1 + taxRate), grossFactor = 1
          // - if includeTax && !taxInclusive: netRevFactor = 1, grossFactor = (1 + taxRate)
          val netRevFactor =
            if (input.includeTax && input.taxInclusive && taxRate > BigDecimal.ZERO) {
              BigDecimal.ONE.divide(BigDecimal.ONE.add(taxRate), 8, RoundingMode.HALF_UP)
            } else {
              BigDecimal.ONE
            }

          // Profit = P * netRevFactor - baseCost - (P * effectiveTaxMultiplier * feeRate + fixedFee)
          // Profit = m * P * netRevFactor
          // P * (netRevFactor * (1 - m) - effectiveTaxMultiplier * feeRate) = baseCost + fixedFee
          val denominator =
            netRevFactor
              .multiply(BigDecimal.ONE.subtract(m))
              .subtract(effectiveTaxMultiplier.multiply(feeRate))

          if (denominator <= BigDecimal("0.0001")) {
            isFeasible = false
            infeasibilityReason = "Target margin + fees exceed 100% of net revenue."
            baseCost
          } else {
            BigDecimal(baseCost + fixedFee)
              .divide(denominator, 0, RoundingMode.HALF_UP)
              .longValueExact()
              .coerceAtLeast(0L)
          }
        }
        PricingMode.TARGET_MARKUP -> {
          val k = BigDecimal(input.targetPercentBps.coerceAtLeast(0)).divide(tenThousand, 8, RoundingMode.HALF_UP)
          val targetProfit = BigDecimal(baseCost).multiply(k)
          val requiredAfterFee = BigDecimal(baseCost + fixedFee).add(targetProfit)

          val effectiveTaxMultiplier =
            if (input.includeTax && !input.taxInclusive) BigDecimal.ONE.add(taxRate) else BigDecimal.ONE
          val netRevFactor =
            if (input.includeTax && input.taxInclusive && taxRate > BigDecimal.ZERO) {
              BigDecimal.ONE.divide(BigDecimal.ONE.add(taxRate), 8, RoundingMode.HALF_UP)
            } else {
              BigDecimal.ONE
            }

          val denominator = netRevFactor.subtract(effectiveTaxMultiplier.multiply(feeRate))
          if (denominator <= BigDecimal("0.0001")) {
            isFeasible = false
            infeasibilityReason = "Fee rate is too high to sustain this markup."
            baseCost
          } else {
            requiredAfterFee
              .divide(denominator, 0, RoundingMode.HALF_UP)
              .longValueExact()
              .coerceAtLeast(0L)
          }
        }
      }

    val finalSellPriceCents =
      if (input.mode == PricingMode.FROM_PRICE) rawSellPriceCents
      else applyRounding(rawSellPriceCents, input.roundingRule)

    // Recompute all downstream figures from finalSellPriceCents so everything reconciles exactly.
    val customerTotalPriceCents: Long
    val netRevenueExTaxCents: Long
    val taxPerUnitCents: Long

    if (input.includeTax && input.taxRateBps > 0) {
      val taxInfo =
        MoneyFormat.calculateDisplayTax(
          amountCents = finalSellPriceCents,
          taxRateBps = input.taxRateBps,
          inclusive = input.taxInclusive,
        )
      customerTotalPriceCents = taxInfo.grossCents
      netRevenueExTaxCents = taxInfo.netCents
      taxPerUnitCents = taxInfo.taxCents
    } else {
      customerTotalPriceCents = finalSellPriceCents
      netRevenueExTaxCents = finalSellPriceCents
      taxPerUnitCents = 0L
    }

    val paymentFeePerUnitCents =
      if (customerTotalPriceCents > 0L && (input.paymentFeeBps > 0 || fixedFee > 0L)) {
        BigDecimal(customerTotalPriceCents)
          .multiply(feeRate)
          .setScale(0, RoundingMode.HALF_UP)
          .longValueExact() + fixedFee
      } else {
        0L
      }

    val profitPerUnitCents = netRevenueExTaxCents - baseCost - paymentFeePerUnitCents
    val grossMarginPercent =
      if (netRevenueExTaxCents > 0L) {
        (profitPerUnitCents.toDouble() / netRevenueExTaxCents.toDouble()) * 100.0
      } else {
        0.0
      }
    val markupPercent =
      if (baseCost > 0L) {
        (profitPerUnitCents.toDouble() / baseCost.toDouble()) * 100.0
      } else {
        0.0
      }

    val units = input.batchUnits.coerceAtLeast(1)
    val overhead = input.batchOverheadCents.coerceAtLeast(0L)
    val breakEvenUnits: Int? =
      when {
        overhead == 0L -> if (profitPerUnitCents > 0L) 0 else null
        profitPerUnitCents <= 0L -> null
        else -> ((overhead + profitPerUnitCents - 1L) / profitPerUnitCents).toInt()
      }

    val batchRevenueCents = netRevenueExTaxCents * units
    val batchTotalCostCents = (baseCost + paymentFeePerUnitCents) * units + overhead
    val batchNetProfitCents = batchRevenueCents - batchTotalCostCents

    return PricingCalculatorResult(
      recommendedSellPriceCents = finalSellPriceCents,
      customerTotalPriceCents = customerTotalPriceCents,
      netRevenueExTaxCents = netRevenueExTaxCents,
      baseCostPerUnitCents = baseCost,
      paymentFeePerUnitCents = paymentFeePerUnitCents,
      taxPerUnitCents = taxPerUnitCents,
      profitPerUnitCents = profitPerUnitCents,
      grossMarginPercent = grossMarginPercent,
      markupPercent = markupPercent,
      isFeasible = isFeasible,
      infeasibilityReason = infeasibilityReason,
      breakEvenUnits = breakEvenUnits,
      batchRevenueCents = batchRevenueCents,
      batchTotalCostCents = batchTotalCostCents,
      batchNetProfitCents = batchNetProfitCents,
    )
  }

  fun applyRounding(cents: Long, rule: PriceRoundingRule): Long {
    if (cents <= 0L) return 0L
    return when (rule) {
      PriceRoundingRule.EXACT -> cents
      PriceRoundingRule.WHOLE_ZERO -> {
        val remainder = cents % 100L
        if (remainder >= 50L) cents + (100L - remainder) else cents - remainder
      }
      PriceRoundingRule.POINT_99 -> closestWithEnding(cents, 99L)
      PriceRoundingRule.POINT_95 -> closestWithEnding(cents, 95L)
      PriceRoundingRule.NEAREST_FIVE -> {
        val step = 500L
        val remainder = cents % step
        val rounded = if (remainder >= 250L) cents + (step - remainder) else cents - remainder
        rounded.coerceAtLeast(step)
      }
    }
  }

  private fun closestWithEnding(cents: Long, ending: Long): Long {
    val major = cents / 100L
    val candidates = buildList {
      if (major > 0L) add((major - 1L) * 100L + ending)
      add(major * 100L + ending)
      add((major + 1L) * 100L + ending)
    }
    return candidates.minBy { kotlin.math.abs(it - cents) }
  }
}
