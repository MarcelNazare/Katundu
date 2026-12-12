package com.example.domain.model

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

enum class FinanceTxType(val label: String) {
  EXPENSE("Expense"),
  INCOME("Income"),
  TRANSFER("Transfer");

  companion object {
    fun fromName(raw: String): FinanceTxType =
      entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: EXPENSE
  }
}

enum class BudgetBucket(val label: String, val shortLabel: String) {
  NEEDS("Needs", "Needs"),
  WANTS("Wants", "Wants"),
  SAVINGS("Savings & Debt", "Savings"),
  INCOME("Income", "Income"),
  TRANSFER("Transfer", "Transfer");

  companion object {
    val ruleBuckets = listOf(NEEDS, WANTS, SAVINGS)

    fun fromName(raw: String): BudgetBucket =
      entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: NEEDS
  }
}

enum class AccountType(val label: String) {
  CASH("Cash Wallet"),
  MOBILE_MONEY("Mobile Money"),
  BANK("Bank Account"),
  SAVINGS_VAULT("Savings Vault"),
  CREDIT_CARD("Credit Card");

  companion object {
    fun fromName(raw: String): AccountType =
      entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: CASH
  }
}

enum class RecurrenceFrequency(val label: String) {
  WEEKLY("Weekly"),
  BIWEEKLY("Bi-Weekly"),
  MONTHLY("Monthly"),
  YEARLY("Yearly");

  companion object {
    fun fromName(raw: String): RecurrenceFrequency =
      entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: MONTHLY
  }
}

data class FinanceCategoryOption(
  val name: String,
  val defaultBucket: BudgetBucket,
)

object FinanceCategories {
  val expenseCategories =
    listOf(
      FinanceCategoryOption("Rent & Housing", BudgetBucket.NEEDS),
      FinanceCategoryOption("Groceries", BudgetBucket.NEEDS),
      FinanceCategoryOption("Utilities & Bills", BudgetBucket.NEEDS),
      FinanceCategoryOption("Transport & Fuel", BudgetBucket.NEEDS),
      FinanceCategoryOption("Healthcare", BudgetBucket.NEEDS),
      FinanceCategoryOption("Education", BudgetBucket.NEEDS),
      FinanceCategoryOption("Dining Out", BudgetBucket.WANTS),
      FinanceCategoryOption("Shopping", BudgetBucket.WANTS),
      FinanceCategoryOption("Subscriptions", BudgetBucket.WANTS),
      FinanceCategoryOption("Entertainment", BudgetBucket.WANTS),
      FinanceCategoryOption("Travel", BudgetBucket.WANTS),
      FinanceCategoryOption("Emergency Fund", BudgetBucket.SAVINGS),
      FinanceCategoryOption("Investments", BudgetBucket.SAVINGS),
      FinanceCategoryOption("Debt Payoff", BudgetBucket.SAVINGS),
      FinanceCategoryOption("Other", BudgetBucket.WANTS),
    )

  val incomeCategories =
    listOf(
      "Salary",
      "Business & Sales",
      "Freelance",
      "Bonus",
      "Refund",
      "Other Income",
    )

  val transferCategories =
    listOf(
      "Savings Deposit",
      "Account Transfer",
      "Debt Repayment",
      "Cash Withdrawal",
    )

  fun defaultBucketFor(txType: FinanceTxType, category: String): BudgetBucket =
    when (txType) {
      FinanceTxType.INCOME -> BudgetBucket.INCOME
      FinanceTxType.TRANSFER ->
        if (category.contains("Saving", ignoreCase = true) || category.contains("Debt", ignoreCase = true)) {
          BudgetBucket.SAVINGS
        } else {
          BudgetBucket.TRANSFER
        }
      FinanceTxType.EXPENSE ->
        expenseCategories.firstOrNull { it.name.equals(category, ignoreCase = true) }?.defaultBucket
          ?: BudgetBucket.WANTS
    }
}

data class BucketAllocationStatus(
  val bucket: BudgetBucket,
  val targetPercent: Int,
  val allocatedCents: Long,
  val spentCents: Long,
) {
  val remainingCents: Long
    get() = allocatedCents - spentCents

  val utilizationRatio: Float
    get() =
      when {
        allocatedCents > 0L -> (spentCents.toFloat() / allocatedCents.toFloat()).coerceAtLeast(0f)
        spentCents > 0L -> 1f
        else -> 0f
      }

  val isOverBudget: Boolean
    get() = spentCents > allocatedCents && (allocatedCents > 0L || spentCents > 0L)
}

data class BudgetAllocationSummary(
  val monthKey: String,
  val monthlyIncomeTargetCents: Long,
  val actualMonthlyIncomeCents: Long,
  val needsPercent: Int,
  val wantsPercent: Int,
  val savingsPercent: Int,
  val buckets: List<BucketAllocationStatus>,
) {
  val totalAllocatedCents: Long
    get() = buckets.sumOf { it.allocatedCents }

  val totalBucketSpentCents: Long
    get() = buckets.sumOf { it.spentCents }

  val totalRemainingCents: Long
    get() = totalAllocatedCents - totalBucketSpentCents
}

data class CategorySpendSlice(
  val label: String,
  val bucket: BudgetBucket,
  val amountCents: Long,
  val sharePercent: Double,
)

data class MonthlyCashFlowPoint(
  val monthKey: String,
  val label: String,
  val incomeCents: Long,
  val expenseCents: Long,
) {
  val netCashFlowCents: Long
    get() = incomeCents - expenseCents
}

data class FinanceMonthSummary(
  val monthKey: String,
  val monthLabel: String,
  val totalIncomeCents: Long = 0L,
  val totalExpenseCents: Long = 0L,
  val savingsTransferCents: Long = 0L,
  val netWorthCents: Long = 0L,
  val transactionCount: Int = 0,
  val bucketSlices: List<CategorySpendSlice> = emptyList(),
  val categorySlices: List<CategorySpendSlice> = emptyList(),
) {
  val netCashFlowCents: Long
    get() = totalIncomeCents - totalExpenseCents

  val savingsRatePercent: Double
    get() =
      if (totalIncomeCents > 0L) {
        ((totalIncomeCents - totalExpenseCents).toDouble() / totalIncomeCents.toDouble()) * 100.0
      } else {
        0.0
      }
}

object BudgetAllocatorEngine {
  fun allocate(
    monthKey: String,
    monthlyIncomeTargetCents: Long,
    actualMonthlyIncomeCents: Long,
    needsPercent: Int,
    wantsPercent: Int,
    savingsPercent: Int,
    needsSpentCents: Long,
    wantsSpentCents: Long,
    savingsSpentCents: Long,
  ): BudgetAllocationSummary {
    val safeIncome = monthlyIncomeTargetCents.coerceAtLeast(0L)
    val normalized = normalizePercentages(needsPercent, wantsPercent, savingsPercent)

    val needsAlloc = (safeIncome * normalized.first) / 100L
    val wantsAlloc = (safeIncome * normalized.second) / 100L
    // Remainder assigned to savings so exact integer cents always sum cleanly to safeIncome
    val savingsAlloc = (safeIncome - needsAlloc - wantsAlloc).coerceAtLeast(0L)

    return BudgetAllocationSummary(
      monthKey = monthKey,
      monthlyIncomeTargetCents = safeIncome,
      actualMonthlyIncomeCents = actualMonthlyIncomeCents,
      needsPercent = normalized.first,
      wantsPercent = normalized.second,
      savingsPercent = normalized.third,
      buckets =
        listOf(
          BucketAllocationStatus(BudgetBucket.NEEDS, normalized.first, needsAlloc, needsSpentCents.coerceAtLeast(0L)),
          BucketAllocationStatus(BudgetBucket.WANTS, normalized.second, wantsAlloc, wantsSpentCents.coerceAtLeast(0L)),
          BucketAllocationStatus(BudgetBucket.SAVINGS, normalized.third, savingsAlloc, savingsSpentCents.coerceAtLeast(0L)),
        ),
    )
  }

  fun normalizePercentages(needs: Int, wants: Int, savings: Int): Triple<Int, Int, Int> {
    val n = needs.coerceIn(0, 100)
    val w = wants.coerceIn(0, 100)
    val s = savings.coerceIn(0, 100)
    val sum = n + w + s
    if (sum == 100) return Triple(n, w, s)
    if (sum <= 0) return Triple(50, 30, 20)
    val scaledNeeds = ((n.toDouble() / sum) * 100.0).roundToInt().coerceIn(0, 100)
    val scaledWants = ((w.toDouble() / sum) * 100.0).roundToInt().coerceIn(0, 100 - scaledNeeds)
    val scaledSavings = (100 - scaledNeeds - scaledWants).coerceAtLeast(0)
    return Triple(scaledNeeds, scaledWants, scaledSavings)
  }

  /**
   * Adjusts one bucket percentage while rebalancing the other two buckets proportionally so
   * Needs + Wants + Savings always equals 100%.
   */
  fun rebalanceForChange(
    changedBucket: BudgetBucket,
    newPercent: Int,
    currentNeeds: Int,
    currentWants: Int,
    currentSavings: Int,
  ): Triple<Int, Int, Int> {
    val target = newPercent.coerceIn(0, 100)
    val remainder = 100 - target
    return when (changedBucket) {
      BudgetBucket.NEEDS -> {
        val otherSum = currentWants + currentSavings
        val nextWants =
          if (otherSum > 0) ((currentWants.toDouble() / otherSum) * remainder).roundToInt().coerceIn(0, remainder)
          else remainder / 2
        val nextSavings = remainder - nextWants
        Triple(target, nextWants, nextSavings)
      }
      BudgetBucket.WANTS -> {
        val otherSum = currentNeeds + currentSavings
        val nextNeeds =
          if (otherSum > 0) ((currentNeeds.toDouble() / otherSum) * remainder).roundToInt().coerceIn(0, remainder)
          else (remainder * 5) / 7
        val nextSavings = remainder - nextNeeds
        Triple(nextNeeds, target, nextSavings)
      }
      else -> {
        val otherSum = currentNeeds + currentWants
        val nextNeeds =
          if (otherSum > 0) ((currentNeeds.toDouble() / otherSum) * remainder).roundToInt().coerceIn(0, remainder)
          else (remainder * 5) / 8
        val nextWants = remainder - nextNeeds
        Triple(nextNeeds, nextWants, target)
      }
    }
  }
}

object FinanceDateHelper {
  fun monthKeyFromMillis(epochMillis: Long): String {
    val cal = Calendar.getInstance().apply { timeInMillis = epochMillis }
    val year = cal.get(Calendar.YEAR)
    val month = cal.get(Calendar.MONTH) + 1
    return String.format(Locale.US, "%04d-%02d", year, month)
  }

  fun currentMonthKey(): String = monthKeyFromMillis(System.currentTimeMillis())

  fun shiftMonthKey(monthKey: String, deltaMonths: Int): String {
    val (year, month) = parseMonthKey(monthKey)
    val cal =
      Calendar.getInstance().apply {
        set(Calendar.YEAR, year)
        set(Calendar.MONTH, month - 1)
        set(Calendar.DAY_OF_MONTH, 1)
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
        add(Calendar.MONTH, deltaMonths)
      }
    return monthKeyFromMillis(cal.timeInMillis)
  }

  fun monthRangeMillis(monthKey: String): Pair<Long, Long> {
    val (year, month) = parseMonthKey(monthKey)
    val cal =
      Calendar.getInstance().apply {
        set(Calendar.YEAR, year)
        set(Calendar.MONTH, month - 1)
        set(Calendar.DAY_OF_MONTH, 1)
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
      }
    val start = cal.timeInMillis
    cal.add(Calendar.MONTH, 1)
    return start to cal.timeInMillis
  }

  fun formatMonthFullLabel(monthKey: String): String {
    val (start, _) = monthRangeMillis(monthKey)
    return SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(Date(start))
  }

  fun formatMonthShortLabel(monthKey: String): String {
    val (start, _) = monthRangeMillis(monthKey)
    return SimpleDateFormat("MMM", Locale.getDefault()).format(Date(start))
  }

  fun formatDateShort(epochMillis: Long): String =
    SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(Date(epochMillis))

  fun recentMonthKeys(anchorMonthKey: String, count: Int = 6): List<String> =
    (-(count - 1)..0).map { shiftMonthKey(anchorMonthKey, it) }

  fun startOfDayMillis(epochMillis: Long): Long {
    val cal =
      Calendar.getInstance().apply {
        timeInMillis = epochMillis
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
      }
    return cal.timeInMillis
  }

  fun endOfDayMillis(epochMillis: Long): Long {
    val cal =
      Calendar.getInstance().apply {
        timeInMillis = startOfDayMillis(epochMillis)
        set(Calendar.HOUR_OF_DAY, 23)
        set(Calendar.MINUTE, 59)
        set(Calendar.SECOND, 59)
        set(Calendar.MILLISECOND, 999)
      }
    return cal.timeInMillis
  }

  fun advanceDueDate(dueMillis: Long, frequency: RecurrenceFrequency): Long {
    val cal = Calendar.getInstance().apply { timeInMillis = dueMillis }
    when (frequency) {
      RecurrenceFrequency.WEEKLY -> cal.add(Calendar.WEEK_OF_YEAR, 1)
      RecurrenceFrequency.BIWEEKLY -> cal.add(Calendar.WEEK_OF_YEAR, 2)
      RecurrenceFrequency.MONTHLY -> cal.add(Calendar.MONTH, 1)
      RecurrenceFrequency.YEARLY -> cal.add(Calendar.YEAR, 1)
    }
    return cal.timeInMillis
  }

  private fun parseMonthKey(monthKey: String): Pair<Int, Int> {
    val parts = monthKey.split("-")
    val year = parts.getOrNull(0)?.toIntOrNull() ?: 2026
    val month = (parts.getOrNull(1)?.toIntOrNull() ?: 1).coerceIn(1, 12)
    return year to month
  }
}
