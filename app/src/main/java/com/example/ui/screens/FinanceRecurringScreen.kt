package com.example.ui.screens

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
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
import com.example.data.local.FinanceAccountEntity
import com.example.data.local.RecurringTransactionEntity
import com.example.domain.model.BudgetBucket
import com.example.domain.model.CurrencyOption
import com.example.domain.model.FinanceDateHelper
import com.example.domain.model.FinanceTxType
import com.example.domain.model.MoneyFormat
import com.example.domain.model.RecurrenceFrequency
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.RecurringRuleDialog
import com.example.ui.components.ShadcnBadge
import com.example.ui.components.ShadcnBadgeVariant
import com.example.ui.components.ShadcnCard
import com.example.ui.components.ShadcnOutlineButton
import com.example.ui.components.ShadcnPrimaryButton
import com.example.ui.theme.LedgerNumberMedium
import com.example.ui.theme.LocalSemanticColors

@Composable
fun FinanceRecurringScreen(
  rules: List<RecurringTransactionEntity>,
  accounts: List<FinanceAccountEntity>,
  currency: CurrencyOption,
  onProcessDueNow: () -> Unit,
  onSaveRule: (
    ruleId: Long?,
    title: String,
    amountCents: Long,
    txType: FinanceTxType,
    category: String,
    bucket: BudgetBucket,
    accountId: Long,
    toAccountId: Long?,
    frequency: RecurrenceFrequency,
    nextDueDateMillis: Long,
    notes: String,
  ) -> Unit,
  onToggleActive: (RecurringTransactionEntity, Boolean) -> Unit,
  onDeleteRule: (RecurringTransactionEntity) -> Unit,
  modifier: Modifier = Modifier,
) {
  val scheme = MaterialTheme.colorScheme
  val semantic = LocalSemanticColors.current
  val accountMap = remember(accounts) { accounts.associateBy { it.id } }

  var showRuleDialog by remember { mutableStateOf(false) }
  var editingRule by remember { mutableStateOf<RecurringTransactionEntity?>(null) }

  Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    LazyColumn(
      modifier = Modifier.fillMaxSize().widthIn(max = 720.dp),
      contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 88.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      item {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text("Recurring Schedules", style = MaterialTheme.typography.headlineMedium)
            Text(
              text = "Rent, salary, and subscriptions auto-post to your ledger when due",
              style = MaterialTheme.typography.bodySmall,
              color = scheme.onSurfaceVariant,
            )
          }

          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ShadcnPrimaryButton(
              onClick = {
                editingRule = null
                showRuleDialog = true
              },
              modifier = Modifier.weight(1f).testTag("add_recurring_button"),
            ) {
              Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(6.dp))
              Text("New Schedule")
            }
            ShadcnOutlineButton(
              onClick = onProcessDueNow,
              modifier = Modifier.weight(1f).testTag("process_recurring_now_button"),
            ) {
              Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(6.dp))
              Text("Check Due")
            }
          }
        }
      }

      if (rules.isEmpty()) {
        item {
          EmptyStateCard(
            icon = Icons.Rounded.Repeat,
            title = "No recurring schedules yet",
            subtitle = "Automate monthly rent, bills, subscriptions, or salary credits so you never forget an entry.",
            actionLabel = "Add Schedule",
            onAction = {
              editingRule = null
              showRuleDialog = true
            },
            actionTestTag = "empty_add_recurring_button",
          )
        }
      } else {
        items(rules, key = { it.id }) { rule ->
          val type = FinanceTxType.fromName(rule.txType)
          val freq = RecurrenceFrequency.fromName(rule.frequency)
          val accName = accountMap[rule.accountId]?.name ?: "Account"

          ShadcnCard(modifier = Modifier.testTag("recurring_card_${rule.id}")) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                  Text(rule.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                  Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    ShadcnBadge(
                      text = freq.label,
                      variant = if (rule.active) ShadcnBadgeVariant.DEFAULT else ShadcnBadgeVariant.SECONDARY,
                    )
                    Text(
                      text = "$accName · ${rule.category}",
                      style = MaterialTheme.typography.bodySmall,
                      color = scheme.onSurfaceVariant,
                    )
                  }
                }
                Text(
                  text =
                    when (type) {
                      FinanceTxType.INCOME -> "+${MoneyFormat.formatCents(rule.amountCents, currency)}"
                      FinanceTxType.EXPENSE -> "-${MoneyFormat.formatCents(rule.amountCents, currency)}"
                      FinanceTxType.TRANSFER -> MoneyFormat.formatCents(rule.amountCents, currency)
                    },
                  style = LedgerNumberMedium,
                  color =
                    when (type) {
                      FinanceTxType.INCOME -> semantic.profit
                      FinanceTxType.EXPENSE -> semantic.outOfStock
                      FinanceTxType.TRANSFER -> scheme.onSurface
                    },
                )
              }

              HorizontalDivider(color = semantic.cardBorder)

              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Column {
                  Text(
                    text = "Next due: ${FinanceDateHelper.formatDateShort(rule.nextDueDateMillis)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurface,
                  )
                  rule.lastGeneratedMillis?.let { last ->
                    Text(
                      text = "Last posted: ${FinanceDateHelper.formatDateShort(last)}",
                      style = MaterialTheme.typography.labelSmall,
                      color = scheme.onSurfaceVariant,
                    )
                  }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                  IconButton(
                    onClick = {
                      editingRule = rule
                      showRuleDialog = true
                    },
                  ) {
                    Icon(Icons.Rounded.Edit, contentDescription = "Edit ${rule.title}", modifier = Modifier.size(18.dp))
                  }
                  IconButton(
                    onClick = { onDeleteRule(rule) },
                    modifier = Modifier.testTag("delete_recurring_${rule.id}"),
                  ) {
                    Icon(
                      Icons.Rounded.DeleteOutline,
                      contentDescription = "Delete ${rule.title}",
                      tint = scheme.error,
                      modifier = Modifier.size(18.dp),
                    )
                  }
                  Switch(
                    checked = rule.active,
                    onCheckedChange = { onToggleActive(rule, it) },
                    modifier = Modifier.testTag("toggle_recurring_${rule.id}"),
                  )
                }
              }
            }
          }
        }
      }

      item { Spacer(Modifier.height(12.dp)) }
    }
  }

  if (showRuleDialog) {
    RecurringRuleDialog(
      accounts = accounts,
      currency = currency,
      existingRule = editingRule,
      onDismiss = { showRuleDialog = false },
      onSave = { title, amt, type, cat, bucket, accId, toAccId, freq, due, notes ->
        onSaveRule(editingRule?.id, title, amt, type, cat, bucket, accId, toAccId, freq, due, notes)
        showRuleDialog = false
      },
    )
  }
}
