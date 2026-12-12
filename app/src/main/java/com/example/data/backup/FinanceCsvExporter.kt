package com.example.data.backup

import com.example.data.local.FinanceAccountEntity
import com.example.data.local.FinanceTransactionEntity
import com.example.domain.model.AccountType
import com.example.domain.model.BudgetAllocationSummary
import com.example.domain.model.CurrencyOption
import com.example.domain.model.FinanceDateHelper
import com.example.domain.model.FinanceMonthSummary
import com.example.domain.model.MoneyFormat
import com.example.domain.model.MonthlyCashFlowPoint

object FinanceCsvExporter {
  fun exportTransactionsCsv(
    transactions: List<FinanceTransactionEntity>,
    accountNamesById: Map<Long, String>,
    currency: CurrencyOption,
  ): String {
    val sb = StringBuilder()
    sb.appendLine(
      "date,type,category,bucket,account,to_account,amount_${currency.code.lowercase()},amount_cents,has_receipt,notes"
    )
    for (tx in transactions) {
      val accountName = accountNamesById[tx.accountId] ?: "Account #${tx.accountId}"
      val toAccountName = tx.toAccountId?.let { accountNamesById[it] ?: "Account #$it" }.orEmpty()
      sb.appendLine(
        listOf(
          csvEscape(FinanceDateHelper.formatDateShort(tx.dateMillis)),
          csvEscape(tx.txType),
          csvEscape(tx.category),
          csvEscape(tx.bucket),
          csvEscape(accountName),
          csvEscape(toAccountName),
          csvEscape(MoneyFormat.formatCentsPlain(tx.amountCents)),
          tx.amountCents.toString(),
          if (!tx.receiptPath.isNullOrBlank()) "YES" else "NO",
          csvEscape(tx.notes),
        ).joinToString(",")
      )
    }
    return sb.toString()
  }

  fun exportMonthlySummaryCsv(
    summary: FinanceMonthSummary,
    budget: BudgetAllocationSummary,
    accounts: List<FinanceAccountEntity>,
    cashFlowSeries: List<MonthlyCashFlowPoint>,
    currency: CurrencyOption,
  ): String {
    val sb = StringBuilder()
    sb.appendLine("section,item,detail,amount_${currency.code.lowercase()},amount_cents")

    sb.appendLine(
      listOf(
        "Overview",
        csvEscape(summary.monthLabel),
        "Total Income",
        MoneyFormat.formatCentsPlain(summary.totalIncomeCents),
        summary.totalIncomeCents.toString(),
      ).joinToString(",")
    )
    sb.appendLine(
      listOf(
        "Overview",
        csvEscape(summary.monthLabel),
        "Total Expenses",
        MoneyFormat.formatCentsPlain(summary.totalExpenseCents),
        summary.totalExpenseCents.toString(),
      ).joinToString(",")
    )
    sb.appendLine(
      listOf(
        "Overview",
        csvEscape(summary.monthLabel),
        "Net Cash Flow",
        MoneyFormat.formatCentsPlain(summary.netCashFlowCents),
        summary.netCashFlowCents.toString(),
      ).joinToString(",")
    )
    sb.appendLine(
      listOf(
        "Overview",
        csvEscape(summary.monthLabel),
        "Net Worth Across Accounts",
        MoneyFormat.formatCentsPlain(summary.netWorthCents),
        summary.netWorthCents.toString(),
      ).joinToString(",")
    )

    for (bucket in budget.buckets) {
      sb.appendLine(
        listOf(
          "Budget_50_30_20",
          csvEscape("${bucket.bucket.label} (${bucket.targetPercent}%)"),
          "Allocated",
          MoneyFormat.formatCentsPlain(bucket.allocatedCents),
          bucket.allocatedCents.toString(),
        ).joinToString(",")
      )
      sb.appendLine(
        listOf(
          "Budget_50_30_20",
          csvEscape("${bucket.bucket.label} (${bucket.targetPercent}%)"),
          "Spent",
          MoneyFormat.formatCentsPlain(bucket.spentCents),
          bucket.spentCents.toString(),
        ).joinToString(",")
      )
      sb.appendLine(
        listOf(
          "Budget_50_30_20",
          csvEscape("${bucket.bucket.label} (${bucket.targetPercent}%)"),
          "Remaining",
          MoneyFormat.formatCentsPlain(bucket.remainingCents),
          bucket.remainingCents.toString(),
        ).joinToString(",")
      )
    }

    for (slice in summary.categorySlices) {
      sb.appendLine(
        listOf(
          "Category_Breakdown",
          csvEscape(slice.label),
          csvEscape("${slice.bucket.shortLabel} (${MoneyFormat.formatPercent(slice.sharePercent)})"),
          MoneyFormat.formatCentsPlain(slice.amountCents),
          slice.amountCents.toString(),
        ).joinToString(",")
      )
    }

    for (acc in accounts) {
      sb.appendLine(
        listOf(
          "Accounts",
          csvEscape(acc.name),
          csvEscape(AccountType.fromName(acc.accountType).label),
          MoneyFormat.formatCentsPlain(acc.balanceCents),
          acc.balanceCents.toString(),
        ).joinToString(",")
      )
    }

    for (point in cashFlowSeries) {
      sb.appendLine(
        listOf(
          "CashFlow_Trend",
          csvEscape(point.monthKey),
          "Income / Expense / Net: ${MoneyFormat.formatCentsPlain(point.incomeCents)} / ${MoneyFormat.formatCentsPlain(point.expenseCents)}",
          MoneyFormat.formatCentsPlain(point.netCashFlowCents),
          point.netCashFlowCents.toString(),
        ).joinToString(",")
      )
    }

    return sb.toString()
  }

  private fun csvEscape(value: String): String {
    val needsQuotes = value.contains(',') || value.contains('"') || value.contains('\n') || value.contains('\r')
    return if (needsQuotes) "\"${value.replace("\"", "\"\"")}\"" else value
  }
}
