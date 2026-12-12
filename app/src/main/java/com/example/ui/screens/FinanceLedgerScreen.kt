package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Receipt
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.local.FinanceAccountEntity
import com.example.data.local.FinanceTransactionEntity
import com.example.domain.model.AccountType
import com.example.domain.model.BudgetBucket
import com.example.domain.model.CurrencyOption
import com.example.domain.model.FinanceDateHelper
import com.example.domain.model.FinanceTxType
import com.example.domain.model.MoneyFormat
import com.example.ui.components.AccountEditorDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.MonthNavigatorBar
import com.example.ui.components.ReceiptPreviewDialog
import com.example.ui.components.ShadcnBadge
import com.example.ui.components.ShadcnBadgeVariant
import com.example.ui.components.ShadcnCard
import com.example.ui.components.ShadcnFilterPill
import com.example.ui.components.ShadcnOutlineButton
import com.example.ui.theme.LedgerNumberMedium
import com.example.ui.theme.LedgerNumberSmall
import com.example.ui.theme.LocalSemanticColors
import com.example.ui.viewmodel.FinanceLedgerFilterState
import java.io.File

@Composable
fun FinanceLedgerScreen(
  monthKey: String,
  accounts: List<FinanceAccountEntity>,
  transactions: List<FinanceTransactionEntity>,
  filters: FinanceLedgerFilterState,
  currency: CurrencyOption,
  onPreviousMonth: () -> Unit,
  onNextMonth: () -> Unit,
  onSearchChange: (String) -> Unit,
  onSelectTypeFilter: (FinanceTxType?) -> Unit,
  onSelectBucketFilter: (BudgetBucket?) -> Unit,
  onSelectAccountFilter: (Long?) -> Unit,
  onToggleMonthScope: (Boolean) -> Unit,
  onSaveAccount: (accountId: Long?, name: String, type: AccountType, balanceCents: Long) -> Unit,
  onDeleteAccount: (FinanceAccountEntity) -> Unit,
  onEditTransaction: (FinanceTransactionEntity) -> Unit,
  onOpenQuickAdd: () -> Unit,
  onOpenExportDialog: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val scheme = MaterialTheme.colorScheme
  val semantic = LocalSemanticColors.current
  val activeAccounts = remember(accounts) { accounts.filter { !it.archived } }
  val accountMap = remember(accounts) { accounts.associateBy { it.id } }

  var showAccountDialog by remember { mutableStateOf(false) }
  var editingAccount by remember { mutableStateOf<FinanceAccountEntity?>(null) }
  var previewReceiptPath by remember { mutableStateOf<String?>(null) }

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
            Column(modifier = Modifier.weight(1f)) {
              Text("Accounts & Ledger", style = MaterialTheme.typography.headlineMedium)
              Text(
                text = "${transactions.size} entries · Net ${MoneyFormat.formatCents(activeAccounts.sumOf { it.balanceCents }, currency)}",
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
              )
            }
            ShadcnOutlineButton(
              onClick = onOpenExportDialog,
              contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
              modifier = Modifier.testTag("ledger_export_csv_button"),
            ) {
              Icon(Icons.Rounded.Download, contentDescription = "Export CSV", modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(4.dp))
              Text("CSV")
            }
          }

          if (filters.monthScoped) {
            MonthNavigatorBar(
              monthLabel = FinanceDateHelper.formatMonthFullLabel(monthKey),
              onPreviousMonth = onPreviousMonth,
              onNextMonth = onNextMonth,
            )
          }
        }
      }

      // Multi-Account Ledger Strip
      item {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text("Accounts", style = MaterialTheme.typography.titleMedium)
            ShadcnOutlineButton(
              onClick = {
                editingAccount = null
                showAccountDialog = true
              },
              contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
              modifier = Modifier.testTag("add_account_button"),
            ) {
              Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(15.dp))
              Spacer(Modifier.width(4.dp))
              Text("Account")
            }
          }

          LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(activeAccounts, key = { it.id }) { acc ->
              val isSelected = filters.selectedAccountId == acc.id
              val accType = AccountType.fromName(acc.accountType)
              Surface(
                onClick = { onSelectAccountFilter(if (isSelected) null else acc.id) },
                shape = RoundedCornerShape(10.dp),
                color = if (isSelected) scheme.primary else scheme.surfaceContainerLowest,
                border = BorderStroke(1.dp, if (isSelected) scheme.primary else semantic.cardBorder),
                modifier = Modifier.width(168.dp).testTag("ledger_account_card_${acc.id}"),
              ) {
                Column(
                  modifier = Modifier.padding(12.dp),
                  verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Icon(
                      imageVector = accType.icon(),
                      contentDescription = null,
                      tint = if (isSelected) scheme.onPrimary else scheme.onSurfaceVariant,
                      modifier = Modifier.size(18.dp),
                    )
                    Row {
                      IconButton(
                        onClick = {
                          editingAccount = acc
                          showAccountDialog = true
                        },
                        modifier = Modifier.size(28.dp),
                      ) {
                        Icon(
                          imageVector = Icons.Rounded.Edit,
                          contentDescription = "Edit ${acc.name}",
                          tint = if (isSelected) scheme.onPrimary else scheme.onSurfaceVariant,
                          modifier = Modifier.size(15.dp),
                        )
                      }
                      if (activeAccounts.size > 1) {
                        IconButton(
                          onClick = { onDeleteAccount(acc) },
                          modifier = Modifier.size(28.dp),
                        ) {
                          Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Remove ${acc.name}",
                            tint = if (isSelected) scheme.onPrimary else scheme.onSurfaceVariant,
                            modifier = Modifier.size(15.dp),
                          )
                        }
                      }
                    }
                  }
                  Text(
                    text = acc.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = if (isSelected) scheme.onPrimary else scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  Text(
                    text = MoneyFormat.formatCents(acc.balanceCents, currency),
                    style = LedgerNumberMedium,
                    color =
                      when {
                        isSelected -> scheme.onPrimary
                        acc.balanceCents < 0L -> semantic.outOfStock
                        else -> scheme.onSurface
                      },
                    maxLines = 1,
                  )
                }
              }
            }
          }
        }
      }

      // Search & Filters
      item {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(
            value = filters.searchQuery,
            onValueChange = onSearchChange,
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            placeholder = { Text("Search category, account, or notes...") },
            singleLine = true,
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier.fillMaxWidth().testTag("ledger_search_input"),
          )

          Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            ShadcnFilterPill(
              selected = filters.monthScoped,
              label = if (filters.monthScoped) "This Month" else "All Months",
              onClick = { onToggleMonthScope(!filters.monthScoped) },
              modifier = Modifier.testTag("ledger_scope_pill"),
            )
            FinanceTxType.entries.forEach { t ->
              ShadcnFilterPill(
                selected = filters.selectedType == t,
                label = t.label,
                onClick = { onSelectTypeFilter(if (filters.selectedType == t) null else t) },
              )
            }
            BudgetBucket.ruleBuckets.forEach { b ->
              ShadcnFilterPill(
                selected = filters.selectedBucket == b,
                label = b.shortLabel,
                onClick = { onSelectBucketFilter(if (filters.selectedBucket == b) null else b) },
              )
            }
          }
        }
      }

      // Transaction Rows
      if (transactions.isEmpty()) {
        item {
          EmptyStateCard(
            icon = Icons.Rounded.Receipt,
            title = "No matching transactions",
            subtitle = "Tap + to log an income, expense, or transfer entry.",
            actionLabel = "Log Transaction",
            onAction = onOpenQuickAdd,
            actionTestTag = "ledger_empty_add_button",
          )
        }
      } else {
        items(transactions, key = { it.id }) { tx ->
          val type = FinanceTxType.fromName(tx.txType)
          val bucket = BudgetBucket.fromName(tx.bucket)
          val sourceName = accountMap[tx.accountId]?.name ?: "Account"
          val destName = tx.toAccountId?.let { accountMap[it]?.name }

          ShadcnCard(
            contentPadding = 12.dp,
            onClick = { onEditTransaction(tx) },
            modifier = Modifier.testTag("ledger_tx_card_${tx.id}"),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Row(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                if (!tx.receiptPath.isNullOrBlank()) {
                  AsyncImage(
                    model = File(tx.receiptPath),
                    contentDescription = "Receipt thumbnail",
                    contentScale = ContentScale.Crop,
                    modifier =
                      Modifier.size(40.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { previewReceiptPath = tx.receiptPath },
                  )
                } else {
                  Box(
                    modifier =
                      Modifier.size(40.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(semantic.mutedSurface),
                    contentAlignment = Alignment.Center,
                  ) {
                    Icon(
                      imageVector =
                        when (type) {
                          FinanceTxType.TRANSFER -> Icons.Rounded.SwapHoriz
                          FinanceTxType.INCOME -> Icons.Rounded.AccountBalanceWallet
                          FinanceTxType.EXPENSE -> Icons.Rounded.Receipt
                        },
                      contentDescription = null,
                      tint =
                        when (type) {
                          FinanceTxType.INCOME -> semantic.profit
                          FinanceTxType.EXPENSE -> semantic.outOfStock
                          FinanceTxType.TRANSFER -> scheme.primary
                        },
                      modifier = Modifier.size(18.dp),
                    )
                  }
                }

                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                  Text(
                    text = tx.category,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Text(
                      text =
                        if (destName != null) "$sourceName → $destName"
                        else sourceName,
                      style = MaterialTheme.typography.bodySmall,
                      color = scheme.onSurfaceVariant,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                    if (type == FinanceTxType.EXPENSE || bucket == BudgetBucket.SAVINGS) {
                      ShadcnBadge(
                        text = bucket.shortLabel,
                        variant =
                          when (bucket) {
                            BudgetBucket.NEEDS -> ShadcnBadgeVariant.SECONDARY
                            BudgetBucket.WANTS -> ShadcnBadgeVariant.WARNING
                            BudgetBucket.SAVINGS -> ShadcnBadgeVariant.SUCCESS
                            else -> ShadcnBadgeVariant.OUTLINE
                          },
                      )
                    }
                  }
                  if (tx.notes.isNotBlank()) {
                    Text(
                      text = tx.notes,
                      style = MaterialTheme.typography.labelSmall,
                      color = scheme.onSurfaceVariant,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                  }
                }
              }

              Spacer(Modifier.width(8.dp))
              Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                val signedText =
                  when (type) {
                    FinanceTxType.INCOME -> "+${MoneyFormat.formatCents(tx.amountCents, currency)}"
                    FinanceTxType.EXPENSE -> "-${MoneyFormat.formatCents(tx.amountCents, currency)}"
                    FinanceTxType.TRANSFER -> MoneyFormat.formatCents(tx.amountCents, currency)
                  }
                Text(
                  text = signedText,
                  style = LedgerNumberMedium,
                  color =
                    when (type) {
                      FinanceTxType.INCOME -> semantic.profit
                      FinanceTxType.EXPENSE -> semantic.outOfStock
                      FinanceTxType.TRANSFER -> scheme.onSurface
                    },
                )
                Text(
                  text = FinanceDateHelper.formatDateShort(tx.dateMillis),
                  style = LedgerNumberSmall,
                  color = scheme.onSurfaceVariant,
                )
              }
            }
          }
        }
      }

      item { Spacer(Modifier.height(12.dp)) }
    }
  }

  if (showAccountDialog) {
    AccountEditorDialog(
      existingAccount = editingAccount,
      currency = currency,
      onDismiss = { showAccountDialog = false },
      onSave = { name, type, balanceCents ->
        onSaveAccount(editingAccount?.id, name, type, balanceCents)
        showAccountDialog = false
      },
    )
  }

  previewReceiptPath?.let { path ->
    ReceiptPreviewDialog(
      receiptPath = path,
      onDismiss = { previewReceiptPath = null },
    )
  }
}

private fun AccountType.icon(): ImageVector =
  when (this) {
    AccountType.CASH -> Icons.Rounded.AccountBalanceWallet
    AccountType.MOBILE_MONEY -> Icons.Rounded.PhoneAndroid
    AccountType.BANK -> Icons.Rounded.AccountBalance
    AccountType.SAVINGS_VAULT -> Icons.Rounded.Savings
    AccountType.CREDIT_CARD -> Icons.Rounded.CreditCard
  }
