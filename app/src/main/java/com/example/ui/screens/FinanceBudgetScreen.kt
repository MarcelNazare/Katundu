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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.domain.model.BudgetAllocationSummary
import com.example.domain.model.BudgetAllocatorEngine
import com.example.domain.model.BudgetBucket
import com.example.domain.model.CurrencyOption
import com.example.domain.model.FinanceDateHelper
import com.example.domain.model.MoneyFormat
import com.example.ui.components.BucketHealthProgressRow
import com.example.ui.components.MonthNavigatorBar
import com.example.ui.components.ShadcnBadge
import com.example.ui.components.ShadcnBadgeVariant
import com.example.ui.components.ShadcnCard
import com.example.ui.components.ShadcnOutlineButton
import com.example.ui.components.ShadcnPrimaryButton
import com.example.ui.theme.LedgerNumberLarge
import com.example.ui.theme.LedgerNumberMedium
import com.example.ui.theme.LedgerNumberSmall
import com.example.ui.theme.LocalSemanticColors
import kotlin.math.roundToInt

@Composable
fun FinanceBudgetScreen(
  allocation: BudgetAllocationSummary,
  currency: CurrencyOption,
  onPreviousMonth: () -> Unit,
  onNextMonth: () -> Unit,
  onSaveBudget: (incomeCents: Long, needsPct: Int, wantsPct: Int, savingsPct: Int) -> Unit,
  modifier: Modifier = Modifier,
) {
  val scheme = MaterialTheme.colorScheme
  val semantic = LocalSemanticColors.current

  var incomeInput by remember(allocation.monthKey) {
    mutableStateOf(
      if (allocation.monthlyIncomeTargetCents > 0L) MoneyFormat.formatCentsPlain(allocation.monthlyIncomeTargetCents)
      else ""
    )
  }
  var needsPct by remember(allocation.monthKey) { mutableIntStateOf(allocation.needsPercent) }
  var wantsPct by remember(allocation.monthKey) { mutableIntStateOf(allocation.wantsPercent) }
  var savingsPct by remember(allocation.monthKey) { mutableIntStateOf(allocation.savingsPercent) }

  LaunchedEffect(
    allocation.monthKey,
    allocation.monthlyIncomeTargetCents,
    allocation.needsPercent,
    allocation.wantsPercent,
    allocation.savingsPercent,
  ) {
    if (incomeInput.isEmpty() && allocation.monthlyIncomeTargetCents > 0L) {
      incomeInput = MoneyFormat.formatCentsPlain(allocation.monthlyIncomeTargetCents)
    }
    needsPct = allocation.needsPercent
    wantsPct = allocation.wantsPercent
    savingsPct = allocation.savingsPercent
  }

  val previewIncomeCents = MoneyFormat.parseCentsOrNull(incomeInput) ?: allocation.monthlyIncomeTargetCents
  val previewAllocation =
    remember(previewIncomeCents, needsPct, wantsPct, savingsPct, allocation) {
      val needsSpent = allocation.buckets.firstOrNull { it.bucket == BudgetBucket.NEEDS }?.spentCents ?: 0L
      val wantsSpent = allocation.buckets.firstOrNull { it.bucket == BudgetBucket.WANTS }?.spentCents ?: 0L
      val savingsSpent = allocation.buckets.firstOrNull { it.bucket == BudgetBucket.SAVINGS }?.spentCents ?: 0L
      BudgetAllocatorEngine.allocate(
        monthKey = allocation.monthKey,
        monthlyIncomeTargetCents = previewIncomeCents,
        actualMonthlyIncomeCents = allocation.actualMonthlyIncomeCents,
        needsPercent = needsPct,
        wantsPercent = wantsPct,
        savingsPercent = savingsPct,
        needsSpentCents = needsSpent,
        wantsSpentCents = wantsSpent,
        savingsSpentCents = savingsSpent,
      )
    }

  Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    LazyColumn(
      modifier = Modifier.fillMaxSize().widthIn(max = 720.dp),
      contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 88.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      item {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text("50/30/20 Budget Rule", style = MaterialTheme.typography.headlineMedium)
            Text(
              text = "Allocate net monthly income across Needs, Wants & Savings",
              style = MaterialTheme.typography.bodySmall,
              color = scheme.onSurfaceVariant,
            )
          }

          MonthNavigatorBar(
            monthLabel = FinanceDateHelper.formatMonthFullLabel(allocation.monthKey),
            onPreviousMonth = onPreviousMonth,
            onNextMonth = onNextMonth,
          )
        }
      }

      // Income & Split Configuration Card
      item {
        ShadcnCard {
          Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text("Monthly Net Income", style = MaterialTheme.typography.titleMedium)
              if (allocation.actualMonthlyIncomeCents > 0L) {
                TextButton(
                  onClick = {
                    incomeInput = MoneyFormat.formatCentsPlain(allocation.actualMonthlyIncomeCents)
                  },
                  modifier = Modifier.testTag("use_logged_income_button"),
                ) {
                  Icon(Icons.Rounded.AutoFixHigh, contentDescription = null, modifier = Modifier.size(15.dp))
                  Spacer(Modifier.width(4.dp))
                  Text("Use Logged (${MoneyFormat.formatCents(allocation.actualMonthlyIncomeCents, currency)})")
                }
              }
            }

            OutlinedTextField(
              value = incomeInput,
              onValueChange = { incomeInput = it },
              label = { Text("Net Monthly Income (${currency.symbol})") },
              placeholder = { Text("15000.00") },
              singleLine = true,
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
              shape = MaterialTheme.shapes.medium,
              modifier = Modifier.fillMaxWidth().testTag("budget_income_input"),
            )

            HorizontalDivider(color = semantic.cardBorder)

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column {
                Text("Rule Split Percentages", style = MaterialTheme.typography.titleMedium)
                Text(
                  text = "Total always balances to 100%",
                  style = MaterialTheme.typography.bodySmall,
                  color = scheme.onSurfaceVariant,
                )
              }
              ShadcnOutlineButton(
                onClick = {
                  needsPct = 50
                  wantsPct = 30
                  savingsPct = 20
                },
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                modifier = Modifier.testTag("reset_50_30_20_button"),
              ) {
                Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(4.dp))
                Text("50/30/20")
              }
            }

            BucketSliderRow(
              label = "Needs (Housing, Food, Bills)",
              percent = needsPct,
              allocatedText = MoneyFormat.formatCents(previewAllocation.buckets[0].allocatedCents, currency),
              onPercentChange = { next ->
                val rebalanced =
                  BudgetAllocatorEngine.rebalanceForChange(
                    changedBucket = BudgetBucket.NEEDS,
                    newPercent = next,
                    currentNeeds = needsPct,
                    currentWants = wantsPct,
                    currentSavings = savingsPct,
                  )
                needsPct = rebalanced.first
                wantsPct = rebalanced.second
                savingsPct = rebalanced.third
              },
              testTag = "slider_needs",
            )

            BucketSliderRow(
              label = "Wants (Dining, Shopping, Leisure)",
              percent = wantsPct,
              allocatedText = MoneyFormat.formatCents(previewAllocation.buckets[1].allocatedCents, currency),
              onPercentChange = { next ->
                val rebalanced =
                  BudgetAllocatorEngine.rebalanceForChange(
                    changedBucket = BudgetBucket.WANTS,
                    newPercent = next,
                    currentNeeds = needsPct,
                    currentWants = wantsPct,
                    currentSavings = savingsPct,
                  )
                needsPct = rebalanced.first
                wantsPct = rebalanced.second
                savingsPct = rebalanced.third
              },
              testTag = "slider_wants",
            )

            BucketSliderRow(
              label = "Savings & Debt Payoff",
              percent = savingsPct,
              allocatedText = MoneyFormat.formatCents(previewAllocation.buckets[2].allocatedCents, currency),
              onPercentChange = { next ->
                val rebalanced =
                  BudgetAllocatorEngine.rebalanceForChange(
                    changedBucket = BudgetBucket.SAVINGS,
                    newPercent = next,
                    currentNeeds = needsPct,
                    currentWants = wantsPct,
                    currentSavings = savingsPct,
                  )
                needsPct = rebalanced.first
                wantsPct = rebalanced.second
                savingsPct = rebalanced.third
              },
              testTag = "slider_savings",
            )

            ShadcnPrimaryButton(
              onClick = {
                val parsed = MoneyFormat.parseCentsOrNull(incomeInput) ?: 0L
                onSaveBudget(parsed, needsPct, wantsPct, savingsPct)
              },
              modifier = Modifier.fillMaxWidth().testTag("save_budget_button"),
            ) {
              Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(6.dp))
              Text("Save Monthly Budget")
            }
          }
        }
      }

      // Real-time Remaining Balances per Bucket
      item {
        Text(
          text = "Real-Time Bucket Balances",
          style = MaterialTheme.typography.titleMedium,
          modifier = Modifier.padding(top = 4.dp),
        )
      }

      items(previewAllocation.buckets, key = { it.bucket.name }) { status ->
        ShadcnCard {
          Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            BucketHealthProgressRow(status = status, currency = currency)
            Surface(
              shape = RoundedCornerShape(8.dp),
              color = semantic.mutedSurface,
              border = BorderStroke(1.dp, semantic.cardBorder),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth().padding(10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Column {
                  Text("Remaining Balance", style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant)
                  Text(
                    text = MoneyFormat.formatCents(status.remainingCents, currency),
                    style = LedgerNumberLarge,
                    color = if (status.isOverBudget) semantic.outOfStock else semantic.profit,
                  )
                }
                ShadcnBadge(
                  text =
                    if (status.isOverBudget) "Over Target"
                    else if (status.allocatedCents == 0L) "No Target"
                    else "${(status.utilizationRatio * 100f).roundToInt()}% Used",
                  variant =
                    when {
                      status.isOverBudget -> ShadcnBadgeVariant.DESTRUCTIVE
                      status.utilizationRatio >= 0.85f -> ShadcnBadgeVariant.WARNING
                      else -> ShadcnBadgeVariant.SUCCESS
                    },
                )
              }
            }
          }
        }
      }

      item { Spacer(Modifier.height(12.dp)) }
    }
  }
}

@Composable
private fun BucketSliderRow(
  label: String,
  percent: Int,
  allocatedText: String,
  onPercentChange: (Int) -> Unit,
  testTag: String,
) {
  val scheme = MaterialTheme.colorScheme
  Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
      Text(
        text = "$percent% · $allocatedText",
        style = LedgerNumberMedium,
        color = scheme.onSurface,
      )
    }
    Slider(
      value = percent.toFloat(),
      onValueChange = { onPercentChange(it.roundToInt()) },
      valueRange = 0f..100f,
      colors =
        SliderDefaults.colors(
          thumbColor = scheme.primary,
          activeTrackColor = scheme.primary,
        ),
      modifier = Modifier.fillMaxWidth().testTag(testTag),
    )
  }
}
