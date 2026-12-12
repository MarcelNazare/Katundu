package com.example

import com.example.data.backup.FinanceCsvExporter
import com.example.data.local.FinanceAccountEntity
import com.example.data.local.FinanceTransactionEntity
import com.example.domain.model.AccountType
import com.example.domain.model.BudgetAllocatorEngine
import com.example.domain.model.BudgetBucket
import com.example.domain.model.CategorySpendSlice
import com.example.domain.model.CurrencyOption
import com.example.domain.model.FinanceDateHelper
import com.example.domain.model.FinanceMonthSummary
import com.example.domain.model.FinanceTxType
import com.example.domain.model.MonthlyCashFlowPoint
import com.example.domain.model.RecurrenceFrequency
import java.util.Calendar
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FinanceUnitTest {

  @Test
  fun `50-30-20 allocator preserves exact integer cent totals and tracks remaining balances`() {
    val summary =
      BudgetAllocatorEngine.allocate(
        monthKey = "2026-12",
        monthlyIncomeTargetCents = 10_001L, // odd cent value tests exact remainder assignment
        actualMonthlyIncomeCents = 10_001L,
        needsPercent = 50,
        wantsPercent = 30,
        savingsPercent = 20,
        needsSpentCents = 4_000L,
        wantsSpentCents = 3_500L,
        savingsSpentCents = 1_500L,
      )

    assertEquals(10_001L, summary.totalAllocatedCents)
    assertEquals(5_000L, summary.buckets[0].allocatedCents)
    assertEquals(1_000L, summary.buckets[0].remainingCents)
    assertFalse(summary.buckets[0].isOverBudget)

    assertEquals(3_000L, summary.buckets[1].allocatedCents)
    assertEquals(-500L, summary.buckets[1].remainingCents)
    assertTrue(summary.buckets[1].isOverBudget)

    // Remainder (1 cent) goes to Savings
    assertEquals(2_001L, summary.buckets[2].allocatedCents)
    assertEquals(501L, summary.buckets[2].remainingCents)
  }

  @Test
  fun `rebalanceForChange keeps Needs plus Wants plus Savings equal to 100`() {
    val (n1, w1, s1) =
      BudgetAllocatorEngine.rebalanceForChange(
        changedBucket = BudgetBucket.NEEDS,
        newPercent = 60,
        currentNeeds = 50,
        currentWants = 30,
        currentSavings = 20,
      )
    assertEquals(60, n1)
    assertEquals(100, n1 + w1 + s1)

    val (n2, w2, s2) =
      BudgetAllocatorEngine.rebalanceForChange(
        changedBucket = BudgetBucket.SAVINGS,
        newPercent = 35,
        currentNeeds = n1,
        currentWants = w1,
        currentSavings = s1,
      )
    assertEquals(35, s2)
    assertEquals(100, n2 + w2 + s2)
  }

  @Test
  fun `date helper advances recurring due dates and shifts months accurately`() {
    assertEquals("2026-01", FinanceDateHelper.shiftMonthKey("2025-12", 1))
    assertEquals("2025-11", FinanceDateHelper.shiftMonthKey("2026-01", -2))
    assertEquals(listOf("2025-10", "2025-11", "2025-12"), FinanceDateHelper.recentMonthKeys("2025-12", 3))

    val baseCal =
      Calendar.getInstance().apply {
        set(2026, Calendar.MARCH, 15, 9, 0, 0)
        set(Calendar.MILLISECOND, 0)
      }
    val nextMonthly = FinanceDateHelper.advanceDueDate(baseCal.timeInMillis, RecurrenceFrequency.MONTHLY)
    val nextCal = Calendar.getInstance().apply { timeInMillis = nextMonthly }
    assertEquals(Calendar.APRIL, nextCal.get(Calendar.MONTH))
    assertEquals(15, nextCal.get(Calendar.DAY_OF_MONTH))
  }

  @Test
  fun `csv exporter produces valid escaped transactions and summary spreadsheets`() {
    val tx =
      FinanceTransactionEntity(
        id = 1L,
        syncId = "tx-1",
        amountCents = 12_550L,
        dateMillis = 1_765_000_000_000L,
        txType = FinanceTxType.EXPENSE.name,
        category = "Groceries",
        bucket = BudgetBucket.NEEDS.name,
        accountId = 1L,
        accountSyncId = "acc-1",
        notes = "Bread, milk, and eggs",
        receiptPath = "/data/user/0/app/files/receipts/r1.jpg",
      )
    val txCsv = FinanceCsvExporter.exportTransactionsCsv(listOf(tx), mapOf(1L to "Mobile Money"), CurrencyOption.ZMW)
    assertTrue(txCsv.contains("amount_zmw"))
    assertTrue(txCsv.contains("Mobile Money"))
    assertTrue(txCsv.contains("\"Bread, milk, and eggs\""))
    assertTrue(txCsv.contains(",YES,"))

    val summary =
      FinanceMonthSummary(
        monthKey = "2026-12",
        monthLabel = "December 2026",
        totalIncomeCents = 1_000_000L,
        totalExpenseCents = 400_000L,
        netWorthCents = 600_000L,
        categorySlices = listOf(CategorySpendSlice("Rent & Housing", BudgetBucket.NEEDS, 400_000L, 100.0)),
      )
    val budget =
      BudgetAllocatorEngine.allocate(
        monthKey = "2026-12",
        monthlyIncomeTargetCents = 1_000_000L,
        actualMonthlyIncomeCents = 1_000_000L,
        needsPercent = 50,
        wantsPercent = 30,
        savingsPercent = 20,
        needsSpentCents = 400_000L,
        wantsSpentCents = 0L,
        savingsSpentCents = 0L,
      )
    val acc =
      FinanceAccountEntity(
        id = 1L,
        syncId = "acc-1",
        name = "Cash Wallet",
        accountType = AccountType.CASH.name,
        balanceCents = 600_000L,
      )
    val summaryCsv =
      FinanceCsvExporter.exportMonthlySummaryCsv(
        summary = summary,
        budget = budget,
        accounts = listOf(acc),
        cashFlowSeries = listOf(MonthlyCashFlowPoint("2026-12", "Dec", 1_000_000L, 400_000L)),
        currency = CurrencyOption.ZAR,
      )
    assertTrue(summaryCsv.contains("amount_zar"))
    assertTrue(summaryCsv.contains("Budget_50_30_20"))
    assertTrue(summaryCsv.contains("Cash Wallet"))
    assertTrue(summaryCsv.contains("CashFlow_Trend"))
  }
}
