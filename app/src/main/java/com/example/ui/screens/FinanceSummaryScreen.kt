package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.PieChart
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.model.BudgetAllocationSummary
import com.example.domain.model.CurrencyOption
import com.example.domain.model.FinanceMonthSummary
import com.example.domain.model.MoneyFormat
import com.example.domain.model.MonthlyCashFlowPoint
import com.example.ui.components.BucketHealthProgressRow
import com.example.ui.components.CategoryDonutChart
import com.example.ui.components.CompactCloudStatusPill
import com.example.ui.components.MonthNavigatorBar
import com.example.ui.components.MonthlyCashFlowChart
import com.example.ui.components.ShadcnBadge
import com.example.ui.components.ShadcnBadgeVariant
import com.example.ui.components.ShadcnCard
import com.example.ui.components.ShadcnOutlineButton
import com.example.ui.components.ShadcnPrimaryButton
import com.example.ui.components.ShadcnTabs
import com.example.ui.theme.LedgerNumberMedium
import com.example.ui.theme.LocalSemanticColors

private enum class DonutBreakdownMode(val label: String) {
  BUCKETS("50/30/20"),
  CATEGORIES("Categories"),
}

@Composable
fun FinanceSummaryScreen(
  summary: FinanceMonthSummary,
  budgetAllocation: BudgetAllocationSummary,
  cashFlowSeries: List<MonthlyCashFlowPoint>,
  currency: CurrencyOption,
  isSignedIn: Boolean,
  isSyncing: Boolean,
  onPreviousMonth: () -> Unit,
  onNextMonth: () -> Unit,
  onOpenQuickAdd: () -> Unit,
  onLoadSampleData: () -> Unit,
  onNavigateToBudget: () -> Unit,
  onOpenExportDialog: () -> Unit,
  onOpenCloudSync: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val scheme = MaterialTheme.colorScheme
  val semantic = LocalSemanticColors.current
  var donutMode by remember { mutableStateOf(DonutBreakdownMode.BUCKETS) }

  Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    LazyColumn(
      modifier = Modifier.fillMaxSize().widthIn(max = 720.dp),
      contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 88.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      item {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
              Text("Personal Finance", style = MaterialTheme.typography.headlineMedium)
              Text(
                text = "Cash flow, 50/30/20 allocation & account balances",
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
              )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
              CompactCloudStatusPill(
                signedIn = isSignedIn,
                isSyncing = isSyncing,
                onClick = onOpenCloudSync,
                modifier = Modifier.testTag("finance_cloud_status_pill"),
              )
              ShadcnOutlineButton(
                onClick = onOpenExportDialog,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                modifier = Modifier.testTag("finance_export_button"),
              ) {
                Icon(Icons.Rounded.Download, contentDescription = "Export CSV", modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("CSV")
              }
            }
          }

          MonthNavigatorBar(
            monthLabel = summary.monthLabel,
            onPreviousMonth = onPreviousMonth,
            onNextMonth = onNextMonth,
          )
        }
      }

      if (summary.transactionCount == 0 && budgetAllocation.monthlyIncomeTargetCents == 0L) {
        item {
          ShadcnCard(modifier = Modifier.testTag("finance_onboarding_card")) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
              Text("Start tracking your money", style = MaterialTheme.typography.titleMedium)
              Text(
                text = "Log daily expenses, split income using the 50/30/20 rule, track multiple accounts, or explore with realistic sample data.",
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
              )
              Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ShadcnPrimaryButton(
                  onClick = onOpenQuickAdd,
                  modifier = Modifier.weight(1f).testTag("finance_onboarding_add_button"),
                ) {
                  Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                  Spacer(Modifier.width(6.dp))
                  Text("Log Entry")
                }
                ShadcnOutlineButton(
                  onClick = onLoadSampleData,
                  modifier = Modifier.weight(1f).testTag("finance_load_sample_button"),
                ) {
                  Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                  Spacer(Modifier.width(6.dp))
                  Text("Sample Data")
                }
              }
            }
          }
        }
      }

      // Hero Cash Flow & Net Worth Card
      item {
        ShadcnCard {
          Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = "NET CASH FLOW (${summary.monthLabel.uppercase()})",
                style = MaterialTheme.typography.labelMedium,
                color = scheme.onSurfaceVariant,
              )
              ShadcnBadge(
                text = "Saved ${MoneyFormat.formatPercent(summary.savingsRatePercent)}",
                variant =
                  if (summary.netCashFlowCents >= 0L) ShadcnBadgeVariant.SUCCESS
                  else ShadcnBadgeVariant.DESTRUCTIVE,
              )
            }

            Text(
              text = MoneyFormat.formatCents(summary.netCashFlowCents, currency, showPositiveSign = true),
              style = MaterialTheme.typography.displaySmall,
              color = if (summary.netCashFlowCents >= 0L) semantic.profit else semantic.outOfStock,
              modifier = Modifier.testTag("finance_net_cash_flow"),
            )

            Surface(
              shape = RoundedCornerShape(8.dp),
              color = semantic.mutedSurface,
              border = BorderStroke(1.dp, semantic.cardBorder),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                  Text("Income", style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant)
                  Text(
                    text = MoneyFormat.formatCents(summary.totalIncomeCents, currency),
                    style = LedgerNumberMedium,
                    color = semantic.profit,
                    maxLines = 1,
                  )
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                  Text("Expenses", style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant)
                  Text(
                    text = MoneyFormat.formatCents(summary.totalExpenseCents, currency),
                    style = LedgerNumberMedium,
                    color = semantic.outOfStock,
                    maxLines = 1,
                  )
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                  Text("Net Worth", style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant)
                  Text(
                    text = MoneyFormat.formatCents(summary.netWorthCents, currency),
                    style = LedgerNumberMedium,
                    color = scheme.onSurface,
                    maxLines = 1,
                  )
                }
              }
            }
          }
        }
      }

      // 50/30/20 Budget Health Progress Card
      item {
        ShadcnCard {
          Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column {
                Text("Budget Health (50/30/20)", style = MaterialTheme.typography.titleMedium)
                Text(
                  text =
                    if (budgetAllocation.monthlyIncomeTargetCents > 0L) {
                      "Target income: ${MoneyFormat.formatCents(budgetAllocation.monthlyIncomeTargetCents, currency)}"
                    } else {
                      "Set monthly net income to track bucket limits"
                    },
                  style = MaterialTheme.typography.bodySmall,
                  color = scheme.onSurfaceVariant,
                )
              }
              TextButton(
                onClick = onNavigateToBudget,
                modifier = Modifier.testTag("finance_adjust_budget_button"),
              ) {
                Icon(Icons.Rounded.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Configure")
              }
            }

            HorizontalDivider(color = semantic.cardBorder)

            budgetAllocation.buckets.forEachIndexed { idx, status ->
              BucketHealthProgressRow(status = status, currency = currency)
              if (idx < budgetAllocation.buckets.lastIndex) {
                HorizontalDivider(color = semantic.cardBorder.copy(alpha = 0.6f))
              }
            }
          }
        }
      }

      // Category / Bucket Breakdown Donut Chart
      item {
        ShadcnCard {
          Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Icon(Icons.Rounded.PieChart, contentDescription = null, modifier = Modifier.size(18.dp))
                Text("Spending Breakdown", style = MaterialTheme.typography.titleMedium)
              }
              Box(modifier = Modifier.width(176.dp)) {
                ShadcnTabs(
                  options = DonutBreakdownMode.entries,
                  selected = donutMode,
                  onSelect = { donutMode = it },
                  labelOf = { it.label },
                  tagPrefix = "donut_mode",
                )
              }
            }

            val slices =
              if (donutMode == DonutBreakdownMode.BUCKETS) summary.bucketSlices
              else summary.categorySlices

            CategoryDonutChart(
              slices = slices,
              currency = currency,
              emptyLabel = "Log expenses in ${summary.monthLabel} to view breakdown",
            )
          }
        }
      }

      // 6-Month Cash Flow Bar & Net Line Chart
      item {
        ShadcnCard {
          Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Icon(Icons.Rounded.BarChart, contentDescription = null, modifier = Modifier.size(18.dp))
              Text("Monthly Cash Flow (6 Months)", style = MaterialTheme.typography.titleMedium)
            }
            MonthlyCashFlowChart(points = cashFlowSeries, currency = currency)
          }
        }
      }

      item { Spacer(Modifier.height(12.dp)) }
    }
  }
}
