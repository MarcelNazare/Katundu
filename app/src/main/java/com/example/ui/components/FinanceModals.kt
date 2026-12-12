package com.example.ui.components

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.backup.ReceiptPhotoStorage
import com.example.data.local.FinanceAccountEntity
import com.example.data.local.FinanceTransactionEntity
import com.example.data.local.RecurringTransactionEntity
import com.example.domain.model.AccountType
import com.example.domain.model.BudgetBucket
import com.example.domain.model.CurrencyOption
import com.example.domain.model.FinanceCategories
import com.example.domain.model.FinanceDateHelper
import com.example.domain.model.FinanceTxType
import com.example.domain.model.MoneyFormat
import com.example.domain.model.RecurrenceFrequency
import com.example.ui.theme.LocalSemanticColors
import java.io.File
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun QuickAddTransactionDialog(
  accounts: List<FinanceAccountEntity>,
  currency: CurrencyOption,
  existingTx: FinanceTransactionEntity? = null,
  onDismiss: () -> Unit,
  onSave: (
    amountCents: Long,
    dateMillis: Long,
    txType: FinanceTxType,
    category: String,
    bucket: BudgetBucket,
    accountId: Long,
    toAccountId: Long?,
    notes: String,
    receiptPath: String?,
    repeatFrequency: RecurrenceFrequency?,
  ) -> Unit,
  onDelete: (() -> Unit)? = null,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val activeAccounts = remember(accounts) { accounts.filter { !it.archived } }
  val scheme = MaterialTheme.colorScheme
  val semantic = LocalSemanticColors.current

  var txType by remember(existingTx) {
    mutableStateOf(existingTx?.let { FinanceTxType.fromName(it.txType) } ?: FinanceTxType.EXPENSE)
  }
  var amountInput by remember(existingTx) {
    mutableStateOf(existingTx?.let { MoneyFormat.formatCentsPlain(it.amountCents) } ?: "")
  }
  var dateMillis by remember(existingTx) {
    mutableLongStateOf(existingTx?.dateMillis ?: System.currentTimeMillis())
  }
  var category by remember(existingTx) {
    mutableStateOf(existingTx?.category ?: "Groceries")
  }
  var bucket by remember(existingTx) {
    mutableStateOf(existingTx?.let { BudgetBucket.fromName(it.bucket) } ?: BudgetBucket.NEEDS)
  }
  var selectedAccountId by remember(existingTx, activeAccounts) {
    mutableLongStateOf(existingTx?.accountId ?: activeAccounts.firstOrNull()?.id ?: 0L)
  }
  var selectedToAccountId by remember(existingTx, activeAccounts) {
    mutableLongStateOf(
      existingTx?.toAccountId
        ?: activeAccounts.firstOrNull { it.id != (existingTx?.accountId ?: activeAccounts.firstOrNull()?.id) }?.id
        ?: 0L
    )
  }
  var notes by remember(existingTx) { mutableStateOf(existingTx?.notes ?: "") }
  var receiptPath by remember(existingTx) { mutableStateOf(existingTx?.receiptPath) }
  var enableRepeat by remember { mutableStateOf(false) }
  var repeatFrequency by remember { mutableStateOf(RecurrenceFrequency.MONTHLY) }
  var showDatePicker by remember { mutableStateOf(false) }
  var errorText by remember { mutableStateOf<String?>(null) }

  // Zero-permission Android Photo Picker
  val photoPickerLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
      if (uri != null) {
        scope.launch {
          val stored = ReceiptPhotoStorage.copyUriToAppStorage(context, uri)
          if (stored != null) {
            receiptPath = stored
          } else {
            errorText = "Unable to attach selected photo."
          }
        }
      }
    }

  AlertDialog(
    onDismissRequest = onDismiss,
    shape = RoundedCornerShape(12.dp),
    containerColor = scheme.surfaceContainerLowest,
    title = {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = if (existingTx == null) "Log Transaction" else "Edit Transaction",
          style = MaterialTheme.typography.titleLarge,
        )
        if (onDelete != null) {
          IconButton(
            onClick = onDelete,
            modifier = Modifier.testTag("delete_tx_button"),
          ) {
            Icon(
              imageVector = Icons.Rounded.DeleteOutline,
              contentDescription = "Delete transaction",
              tint = scheme.error,
            )
          }
        }
      }
    },
    text = {
      Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        ShadcnTabs(
          options = FinanceTxType.entries,
          selected = txType,
          onSelect = { nextType ->
            txType = nextType
            val defaultCat =
              when (nextType) {
                FinanceTxType.EXPENSE -> FinanceCategories.expenseCategories.first().name
                FinanceTxType.INCOME -> FinanceCategories.incomeCategories.first()
                FinanceTxType.TRANSFER -> FinanceCategories.transferCategories.first()
              }
            if (existingTx == null || FinanceTxType.fromName(existingTx.txType) != nextType) {
              category = defaultCat
              bucket = FinanceCategories.defaultBucketFor(nextType, defaultCat)
            }
          },
          labelOf = { it.label },
          tagPrefix = "tx_type",
        )

        OutlinedTextField(
          value = amountInput,
          onValueChange = {
            amountInput = it
            errorText = null
          },
          label = { Text("Amount (${currency.symbol})") },
          placeholder = { Text("0.00") },
          singleLine = true,
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
          shape = MaterialTheme.shapes.medium,
          modifier = Modifier.fillMaxWidth().testTag("tx_amount_input"),
        )

        // Date row
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          ShadcnOutlineButton(
            onClick = { showDatePicker = true },
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            modifier = Modifier.weight(1f).testTag("tx_date_picker_button"),
          ) {
            Icon(Icons.Rounded.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(FinanceDateHelper.formatDateShort(dateMillis))
          }
          ShadcnFilterPill(
            selected = FinanceDateHelper.startOfDayMillis(dateMillis) == FinanceDateHelper.startOfDayMillis(System.currentTimeMillis()),
            label = "Today",
            onClick = { dateMillis = System.currentTimeMillis() },
          )
        }

        // Category presets + text field
        val presetList =
          when (txType) {
            FinanceTxType.EXPENSE -> FinanceCategories.expenseCategories.map { it.name }
            FinanceTxType.INCOME -> FinanceCategories.incomeCategories
            FinanceTxType.TRANSFER -> FinanceCategories.transferCategories
          }
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Text("Category", style = MaterialTheme.typography.labelLarge)
          Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            presetList.forEach { preset ->
              ShadcnFilterPill(
                selected = category.equals(preset, ignoreCase = true),
                label = preset,
                onClick = {
                  category = preset
                  bucket = FinanceCategories.defaultBucketFor(txType, preset)
                },
              )
            }
          }
          OutlinedTextField(
            value = category,
            onValueChange = { category = it },
            label = { Text("Category Name") },
            singleLine = true,
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier.fillMaxWidth().testTag("tx_category_input"),
          )
        }

        // 50/30/20 Bucket mapping (for Expense or Transfer-to-Savings)
        if (txType == FinanceTxType.EXPENSE) {
          Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Budget Bucket (50/30/20)", style = MaterialTheme.typography.labelLarge)
            ShadcnTabs(
              options = BudgetBucket.ruleBuckets,
              selected = if (bucket in BudgetBucket.ruleBuckets) bucket else BudgetBucket.WANTS,
              onSelect = { bucket = it },
              labelOf = { it.shortLabel },
              tagPrefix = "tx_bucket",
            )
          }
        } else if (txType == FinanceTxType.TRANSFER) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text("Count toward 20% Savings goal", style = MaterialTheme.typography.bodyMedium)
            Switch(
              checked = bucket == BudgetBucket.SAVINGS,
              onCheckedChange = { isSav ->
                bucket = if (isSav) BudgetBucket.SAVINGS else BudgetBucket.TRANSFER
              },
            )
          }
        }

        // Account selectors
        if (activeAccounts.isEmpty()) {
          Text(
            text = "Create an account first in the Ledger tab.",
            style = MaterialTheme.typography.bodySmall,
            color = scheme.error,
          )
        } else {
          Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
              text = if (txType == FinanceTxType.TRANSFER) "From Account" else "Account",
              style = MaterialTheme.typography.labelLarge,
            )
            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(6.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              activeAccounts.forEach { acc ->
                ShadcnFilterPill(
                  selected = acc.id == selectedAccountId,
                  label = "${acc.name} (${MoneyFormat.formatCents(acc.balanceCents, currency)})",
                  onClick = { selectedAccountId = acc.id },
                  modifier = Modifier.testTag("tx_account_${acc.id}"),
                )
              }
            }
          }

          if (txType == FinanceTxType.TRANSFER) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
              Text("To Account", style = MaterialTheme.typography.labelLarge)
              FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                activeAccounts
                  .filter { it.id != selectedAccountId }
                  .forEach { acc ->
                    ShadcnFilterPill(
                      selected = acc.id == selectedToAccountId,
                      label = acc.name,
                      onClick = { selectedToAccountId = acc.id },
                      modifier = Modifier.testTag("tx_to_account_${acc.id}"),
                    )
                  }
              }
            }
          }
        }

        OutlinedTextField(
          value = notes,
          onValueChange = { notes = it.take(300) },
          label = { Text("Notes (optional)") },
          singleLine = false,
          maxLines = 2,
          shape = MaterialTheme.shapes.medium,
          modifier = Modifier.fillMaxWidth().testTag("tx_notes_input"),
        )

        // Receipt Photo Attachment (Zero-Permission Photo Picker)
        Surface(
          shape = RoundedCornerShape(8.dp),
          color = semantic.mutedSurface,
          border = BorderStroke(1.dp, semantic.cardBorder),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            if (receiptPath != null) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f),
              ) {
                AsyncImage(
                  model = File(receiptPath!!),
                  contentDescription = "Attached receipt photo",
                  contentScale = ContentScale.Crop,
                  modifier = Modifier.size(44.dp).clip(RoundedCornerShape(6.dp)),
                )
                Text("Receipt attached", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
              }
              IconButton(
                onClick = { receiptPath = null },
                modifier = Modifier.testTag("tx_remove_receipt_button"),
              ) {
                Icon(Icons.Rounded.Close, contentDescription = "Remove receipt")
              }
            } else {
              Row(
                modifier =
                  Modifier.fillMaxWidth()
                    .clickable {
                      photoPickerLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                      )
                    }
                    .padding(vertical = 4.dp)
                    .testTag("tx_attach_receipt_button"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Icon(
                  imageVector = Icons.Rounded.AddPhotoAlternate,
                  contentDescription = "Attach receipt photo",
                  tint = scheme.onSurfaceVariant,
                  modifier = Modifier.size(20.dp),
                )
                Text(
                  text = "Attach receipt photo (optional)",
                  style = MaterialTheme.typography.bodyMedium,
                  color = scheme.onSurfaceVariant,
                )
              }
            }
          }
        }

        if (existingTx == null) {
          HorizontalDivider(color = semantic.cardBorder)
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Icon(Icons.Rounded.Repeat, contentDescription = null, modifier = Modifier.size(16.dp))
              Text("Repeat on schedule", style = MaterialTheme.typography.bodyMedium)
            }
            Switch(
              checked = enableRepeat,
              onCheckedChange = { enableRepeat = it },
              modifier = Modifier.testTag("tx_repeat_switch"),
            )
          }
          if (enableRepeat) {
            Row(
              modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              RecurrenceFrequency.entries.forEach { freq ->
                ShadcnFilterPill(
                  selected = freq == repeatFrequency,
                  label = freq.label,
                  onClick = { repeatFrequency = freq },
                )
              }
            }
          }
        }

        if (errorText != null) {
          Text(
            text = errorText!!,
            style = MaterialTheme.typography.bodySmall,
            color = scheme.error,
          )
        }
      }
    },
    confirmButton = {
      ShadcnPrimaryButton(
        onClick = {
          val amount = MoneyFormat.parseCentsOrNull(amountInput)
          if (amount == null || amount <= 0L) {
            errorText = "Enter a valid positive amount."
            return@ShadcnPrimaryButton
          }
          if (selectedAccountId <= 0L) {
            errorText = "Select an account."
            return@ShadcnPrimaryButton
          }
          if (txType == FinanceTxType.TRANSFER &&
            (selectedToAccountId <= 0L || selectedToAccountId == selectedAccountId)
          ) {
            errorText = "Select a different destination account."
            return@ShadcnPrimaryButton
          }
          onSave(
            amount,
            dateMillis,
            txType,
            category.trim().ifBlank { "Other" },
            bucket,
            selectedAccountId,
            if (txType == FinanceTxType.TRANSFER) selectedToAccountId else null,
            notes.trim(),
            receiptPath,
            if (existingTx == null && enableRepeat) repeatFrequency else null,
          )
        },
        modifier = Modifier.testTag("tx_save_button"),
      ) {
        Text(if (existingTx == null) "Save" else "Update")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Cancel") }
    },
  )

  if (showDatePicker) {
    val pickerState = rememberDatePickerState(initialSelectedDateMillis = dateMillis)
    DatePickerDialog(
      onDismissRequest = { showDatePicker = false },
      confirmButton = {
        TextButton(
          onClick = {
            pickerState.selectedDateMillis?.let { dateMillis = it }
            showDatePicker = false
          }
        ) {
          Text("OK")
        }
      },
      dismissButton = {
        TextButton(onClick = { showDatePicker = false }) { Text("Cancel") }
      },
    ) {
      DatePicker(state = pickerState)
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AccountEditorDialog(
  existingAccount: FinanceAccountEntity? = null,
  currency: CurrencyOption,
  onDismiss: () -> Unit,
  onSave: (name: String, type: AccountType, balanceCents: Long) -> Unit,
) {
  var name by remember(existingAccount) { mutableStateOf(existingAccount?.name ?: "") }
  var type by remember(existingAccount) {
    mutableStateOf(existingAccount?.let { AccountType.fromName(it.accountType) } ?: AccountType.CASH)
  }
  var balanceInput by remember(existingAccount) {
    mutableStateOf(existingAccount?.let { MoneyFormat.formatCentsPlain(it.balanceCents) } ?: "0.00")
  }
  var errorText by remember { mutableStateOf<String?>(null) }

  AlertDialog(
    onDismissRequest = onDismiss,
    shape = RoundedCornerShape(12.dp),
    containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
    title = {
      Text(
        text = if (existingAccount == null) "Add Account" else "Edit Account",
        style = MaterialTheme.typography.titleLarge,
      )
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
          value = name,
          onValueChange = {
            name = it.take(60)
            errorText = null
          },
          label = { Text("Account Name") },
          placeholder = { Text("e.g. Mobile Money, Savings") },
          singleLine = true,
          shape = MaterialTheme.shapes.medium,
          modifier = Modifier.fillMaxWidth().testTag("account_name_input"),
        )
        Text("Account Type", style = MaterialTheme.typography.labelLarge)
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          AccountType.entries.forEach { t ->
            ShadcnFilterPill(
              selected = t == type,
              label = t.label,
              onClick = { type = t },
            )
          }
        }
        OutlinedTextField(
          value = balanceInput,
          onValueChange = {
            balanceInput = it
            errorText = null
          },
          label = { Text("Balance (${currency.symbol})") },
          singleLine = true,
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
          shape = MaterialTheme.shapes.medium,
          modifier = Modifier.fillMaxWidth().testTag("account_balance_input"),
        )
        errorText?.let {
          Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        }
      }
    },
    confirmButton = {
      ShadcnPrimaryButton(
        onClick = {
          if (name.trim().isEmpty()) {
            errorText = "Enter an account name."
            return@ShadcnPrimaryButton
          }
          val bal = MoneyFormat.parseSignedCentsOrNull(balanceInput)
          if (bal == null) {
            errorText = "Enter a valid balance amount."
            return@ShadcnPrimaryButton
          }
          onSave(name.trim(), type, bal)
        },
        modifier = Modifier.testTag("account_save_button"),
      ) {
        Text("Save")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Cancel") }
    },
  )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun RecurringRuleDialog(
  accounts: List<FinanceAccountEntity>,
  currency: CurrencyOption,
  existingRule: RecurringTransactionEntity? = null,
  onDismiss: () -> Unit,
  onSave: (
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
) {
  val activeAccounts = remember(accounts) { accounts.filter { !it.archived } }
  var title by remember(existingRule) { mutableStateOf(existingRule?.title ?: "") }
  var amountInput by remember(existingRule) {
    mutableStateOf(existingRule?.let { MoneyFormat.formatCentsPlain(it.amountCents) } ?: "")
  }
  var txType by remember(existingRule) {
    mutableStateOf(existingRule?.let { FinanceTxType.fromName(it.txType) } ?: FinanceTxType.EXPENSE)
  }
  var category by remember(existingRule) {
    mutableStateOf(existingRule?.category ?: "Rent & Housing")
  }
  var bucket by remember(existingRule) {
    mutableStateOf(existingRule?.let { BudgetBucket.fromName(it.bucket) } ?: BudgetBucket.NEEDS)
  }
  var accountId by remember(existingRule, activeAccounts) {
    mutableLongStateOf(existingRule?.accountId ?: activeAccounts.firstOrNull()?.id ?: 0L)
  }
  var toAccountId by remember(existingRule, activeAccounts) {
    mutableLongStateOf(
      existingRule?.toAccountId
        ?: activeAccounts.firstOrNull { it.id != (existingRule?.accountId ?: activeAccounts.firstOrNull()?.id) }?.id
        ?: 0L
    )
  }
  var frequency by remember(existingRule) {
    mutableStateOf(existingRule?.let { RecurrenceFrequency.fromName(it.frequency) } ?: RecurrenceFrequency.MONTHLY)
  }
  var nextDueMillis by remember(existingRule) {
    mutableLongStateOf(existingRule?.nextDueDateMillis ?: System.currentTimeMillis())
  }
  var notes by remember(existingRule) { mutableStateOf(existingRule?.notes ?: "") }
  var showDatePicker by remember { mutableStateOf(false) }
  var errorText by remember { mutableStateOf<String?>(null) }

  AlertDialog(
    onDismissRequest = onDismiss,
    shape = RoundedCornerShape(12.dp),
    containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
    title = {
      Text(
        text = if (existingRule == null) "New Recurring Schedule" else "Edit Recurring Schedule",
        style = MaterialTheme.typography.titleLarge,
      )
    },
    text = {
      Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        ShadcnTabs(
          options = FinanceTxType.entries,
          selected = txType,
          onSelect = { nextType ->
            txType = nextType
            val defaultCat =
              when (nextType) {
                FinanceTxType.EXPENSE -> FinanceCategories.expenseCategories.first().name
                FinanceTxType.INCOME -> FinanceCategories.incomeCategories.first()
                FinanceTxType.TRANSFER -> FinanceCategories.transferCategories.first()
              }
            if (existingRule == null || FinanceTxType.fromName(existingRule.txType) != nextType) {
              category = defaultCat
              bucket = FinanceCategories.defaultBucketFor(nextType, defaultCat)
            }
          },
          labelOf = { it.label },
          tagPrefix = "rec_type",
        )

        OutlinedTextField(
          value = title,
          onValueChange = {
            title = it.take(80)
            errorText = null
          },
          label = { Text("Schedule Name (e.g. Rent, Netflix, Salary)") },
          singleLine = true,
          shape = MaterialTheme.shapes.medium,
          modifier = Modifier.fillMaxWidth().testTag("rec_title_input"),
        )

        OutlinedTextField(
          value = amountInput,
          onValueChange = {
            amountInput = it
            errorText = null
          },
          label = { Text("Amount (${currency.symbol})") },
          singleLine = true,
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
          shape = MaterialTheme.shapes.medium,
          modifier = Modifier.fillMaxWidth().testTag("rec_amount_input"),
        )

        Text("Frequency", style = MaterialTheme.typography.labelLarge)
        Row(
          modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          RecurrenceFrequency.entries.forEach { freq ->
            ShadcnFilterPill(
              selected = freq == frequency,
              label = freq.label,
              onClick = { frequency = freq },
            )
          }
        }

        ShadcnOutlineButton(
          onClick = { showDatePicker = true },
          modifier = Modifier.fillMaxWidth(),
        ) {
          Icon(Icons.Rounded.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(Modifier.width(6.dp))
          Text("Next Due: ${FinanceDateHelper.formatDateShort(nextDueMillis)}")
        }

        if (txType == FinanceTxType.EXPENSE) {
          ShadcnTabs(
            options = BudgetBucket.ruleBuckets,
            selected = if (bucket in BudgetBucket.ruleBuckets) bucket else BudgetBucket.NEEDS,
            onSelect = { bucket = it },
            labelOf = { it.shortLabel },
            tagPrefix = "rec_bucket",
          )
        }

        if (activeAccounts.isNotEmpty()) {
          Text("Account", style = MaterialTheme.typography.labelLarge)
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            activeAccounts.forEach { acc ->
              ShadcnFilterPill(
                selected = acc.id == accountId,
                label = acc.name,
                onClick = { accountId = acc.id },
              )
            }
          }
          if (txType == FinanceTxType.TRANSFER) {
            Text("To Account", style = MaterialTheme.typography.labelLarge)
            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(6.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              activeAccounts.filter { it.id != accountId }.forEach { acc ->
                ShadcnFilterPill(
                  selected = acc.id == toAccountId,
                  label = acc.name,
                  onClick = { toAccountId = acc.id },
                )
              }
            }
          }
        }

        OutlinedTextField(
          value = notes,
          onValueChange = { notes = it.take(300) },
          label = { Text("Notes (optional)") },
          singleLine = true,
          shape = MaterialTheme.shapes.medium,
          modifier = Modifier.fillMaxWidth(),
        )

        errorText?.let {
          Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        }
      }
    },
    confirmButton = {
      ShadcnPrimaryButton(
        onClick = {
          if (title.trim().isEmpty()) {
            errorText = "Enter a schedule name."
            return@ShadcnPrimaryButton
          }
          val amt = MoneyFormat.parseCentsOrNull(amountInput)
          if (amt == null || amt <= 0L) {
            errorText = "Enter a valid positive amount."
            return@ShadcnPrimaryButton
          }
          if (accountId <= 0L) {
            errorText = "Select an account."
            return@ShadcnPrimaryButton
          }
          if (txType == FinanceTxType.TRANSFER && (toAccountId <= 0L || toAccountId == accountId)) {
            errorText = "Select a different destination account."
            return@ShadcnPrimaryButton
          }
          onSave(
            title.trim(),
            amt,
            txType,
            category.trim().ifBlank { title.trim() },
            bucket,
            accountId,
            if (txType == FinanceTxType.TRANSFER) toAccountId else null,
            frequency,
            nextDueMillis,
            notes.trim(),
          )
        },
        modifier = Modifier.testTag("rec_save_button"),
      ) {
        Text("Save Schedule")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Cancel") }
    },
  )

  if (showDatePicker) {
    val pickerState = rememberDatePickerState(initialSelectedDateMillis = nextDueMillis)
    DatePickerDialog(
      onDismissRequest = { showDatePicker = false },
      confirmButton = {
        TextButton(
          onClick = {
            pickerState.selectedDateMillis?.let { nextDueMillis = it }
            showDatePicker = false
          }
        ) {
          Text("OK")
        }
      },
      dismissButton = {
        TextButton(onClick = { showDatePicker = false }) { Text("Cancel") }
      },
    ) {
      DatePicker(state = pickerState)
    }
  }
}

@Composable
fun ReceiptPreviewDialog(
  receiptPath: String,
  onDismiss: () -> Unit,
) {
  AlertDialog(
    onDismissRequest = onDismiss,
    shape = RoundedCornerShape(12.dp),
    containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
    title = { Text("Receipt Attachment", style = MaterialTheme.typography.titleMedium) },
    text = {
      Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        AsyncImage(
          model = File(receiptPath),
          contentDescription = "Receipt photo preview",
          contentScale = ContentScale.Fit,
          modifier = Modifier.fillMaxWidth().height(320.dp).clip(RoundedCornerShape(8.dp)),
        )
      }
    },
    confirmButton = {
      ShadcnPrimaryButton(onClick = onDismiss) { Text("Close") }
    },
  )
}

@Composable
fun FinanceExportDialog(
  monthLabel: String,
  filteredCount: Int,
  onDismiss: () -> Unit,
  onExportFilteredTransactions: () -> Unit,
  onExportMonthlySummary: () -> Unit,
) {
  AlertDialog(
    onDismissRequest = onDismiss,
    shape = RoundedCornerShape(12.dp),
    containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
    title = { Text("Export Finance Report", style = MaterialTheme.typography.titleLarge) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
          text = "Download spreadsheet-ready CSV files via Android's document picker.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        ShadcnPrimaryButton(
          onClick = {
            onDismiss()
            onExportFilteredTransactions()
          },
          modifier = Modifier.fillMaxWidth().testTag("export_finance_tx_csv"),
        ) {
          Icon(Icons.Rounded.TableChart, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(Modifier.width(6.dp))
          Text("Transactions CSV ($filteredCount rows)")
        }
        ShadcnOutlineButton(
          onClick = {
            onDismiss()
            onExportMonthlySummary()
          },
          modifier = Modifier.fillMaxWidth().testTag("export_finance_summary_csv"),
        ) {
          Icon(Icons.Rounded.TableChart, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(Modifier.width(6.dp))
          Text("Summary & 50/30/20 CSV ($monthLabel)")
        }
      }
    },
    confirmButton = {
      TextButton(onClick = onDismiss) { Text("Close") }
    },
  )
}
