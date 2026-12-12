package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.InventoryItemEntity
import com.example.data.local.StockMovementEntity
import com.example.domain.model.CurrencyOption
import com.example.domain.model.MoneyFormat
import com.example.domain.model.MovementReason
import com.example.ui.theme.LedgerNumberMedium
import com.example.ui.theme.LedgerNumberSmall
import com.example.ui.theme.LocalSemanticColors

@Composable
fun AddEditItemDialog(
  existingItem: InventoryItemEntity?,
  currency: CurrencyOption,
  existingCategories: List<String>,
  onDismiss: () -> Unit,
  onSave: (
    name: String,
    sku: String,
    category: String,
    initialQuantity: Int,
    reorderLevel: Int,
    costCents: Long,
    sellPriceCents: Long,
    notes: String,
  ) -> Unit,
  onSaveAndContinue: ((
    name: String,
    sku: String,
    category: String,
    initialQuantity: Int,
    reorderLevel: Int,
    costCents: Long,
    sellPriceCents: Long,
    notes: String,
  ) -> Unit)? = null,
) {
  val isNewItem = existingItem == null || existingItem.id == 0L
  var name by remember(existingItem) { mutableStateOf(existingItem?.name ?: "") }
  var sku by remember(existingItem) { mutableStateOf(existingItem?.sku ?: "") }
  var category by remember(existingItem) { mutableStateOf(existingItem?.category ?: "General") }
  var qtyText by remember(existingItem) {
    mutableStateOf(
      if (existingItem != null) existingItem.quantity.toString() else "1"
    )
  }
  var reorderText by remember(existingItem) { mutableStateOf(existingItem?.reorderLevel?.toString() ?: "5") }
  var costText by remember(existingItem) {
    mutableStateOf(
      existingItem?.takeIf { it.costCents > 0L || !isNewItem }?.let { MoneyFormat.formatCentsPlain(it.costCents) } ?: ""
    )
  }
  var sellText by remember(existingItem) {
    mutableStateOf(
      existingItem?.takeIf { it.sellPriceCents > 0L || !isNewItem }?.let { MoneyFormat.formatCentsPlain(it.sellPriceCents) } ?: ""
    )
  }
  var notes by remember(existingItem) { mutableStateOf(existingItem?.notes ?: "") }
  var showMoreOptions by remember(existingItem) {
    mutableStateOf(!isNewItem || !existingItem?.sku.isNullOrBlank() || !existingItem?.notes.isNullOrBlank())
  }
  var savedBanner by remember { mutableStateOf<String?>(null) }
  var errorMsg by remember { mutableStateOf<String?>(null) }

  val parsedCost = MoneyFormat.parseCentsOrNull(costText) ?: 0L
  val parsedSell = MoneyFormat.parseCentsOrNull(sellText) ?: 0L
  val unitProfit = parsedSell - parsedCost
  val marginPct = MoneyFormat.calculateMarginPercent(parsedSell, parsedCost)
  val semantic = LocalSemanticColors.current
  val scheme = MaterialTheme.colorScheme
  val categorySuggestions =
    remember(existingCategories) {
      if (existingCategories.isNotEmpty()) existingCategories.take(5)
      else listOf("General", "Beverages", "Pantry", "Accessories")
    }

  fun validateAndBuild(
    action: (
      name: String,
      sku: String,
      category: String,
      initialQuantity: Int,
      reorderLevel: Int,
      costCents: Long,
      sellPriceCents: Long,
      notes: String,
    ) -> Unit,
  ): Boolean {
    val cleanName = name.trim()
    if (cleanName.isEmpty()) {
      errorMsg = "Please enter an item name."
      return false
    }
    val qty = qtyText.toIntOrNull() ?: 0
    val reorder = reorderText.toIntOrNull() ?: 5
    val costCents =
      if (costText.isBlank()) 0L
      else MoneyFormat.parseCentsOrNull(costText) ?: run {
        errorMsg = "Enter a valid unit cost."
        return false
      }
    val sellCents =
      if (sellText.isBlank()) 0L
      else MoneyFormat.parseCentsOrNull(sellText) ?: run {
        errorMsg = "Enter a valid selling price."
        return false
      }
    action(cleanName, sku.trim(), category.trim(), qty, reorder, costCents, sellCents, notes.trim())
    return true
  }

  AlertDialog(
    onDismissRequest = onDismiss,
    shape = RoundedCornerShape(10.dp),
    containerColor = scheme.surfaceContainerLowest,
    title = {
      Text(
        text = if (isNewItem) "Add Inventory Item" else "Edit Item Details",
        style = MaterialTheme.typography.titleLarge,
      )
    },
    text = {
      Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        if (savedBanner != null) {
          Surface(
            shape = MaterialTheme.shapes.medium,
            color = semantic.inStockContainer,
            border = BorderStroke(1.dp, semantic.inStockBorder),
          ) {
            Text(
              text = savedBanner!!,
              style = MaterialTheme.typography.labelMedium,
              color = semantic.inStock,
              modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 7.dp),
            )
          }
        }

        OutlinedTextField(
          value = name,
          onValueChange = {
            name = it
            errorMsg = null
            savedBanner = null
          },
          label = { Text("Item Name *") },
          placeholder = { Text("e.g., Arabica Beans 250g") },
          singleLine = true,
          shape = MaterialTheme.shapes.medium,
          keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
          modifier = Modifier.fillMaxWidth().testTag("item_name_input"),
        )

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(
            value = costText,
            onValueChange = {
              costText = it
              errorMsg = null
            },
            label = { Text("Cost (${currency.symbol})") },
            placeholder = { Text("0.00") },
            singleLine = true,
            shape = MaterialTheme.shapes.medium,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.weight(1f).testTag("item_cost_input"),
          )
          OutlinedTextField(
            value = sellText,
            onValueChange = {
              sellText = it
              errorMsg = null
            },
            label = { Text("Sell Price (${currency.symbol})") },
            placeholder = { Text("0.00") },
            singleLine = true,
            shape = MaterialTheme.shapes.medium,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.weight(1f).testTag("item_sell_input"),
          )
        }

        Surface(
          shape = MaterialTheme.shapes.medium,
          color = semantic.mutedSurface,
          border = BorderStroke(1.dp, semantic.cardBorder),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text("Unit Margin", style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
            Text(
              text = "${MoneyFormat.formatCents(unitProfit, currency, showPositiveSign = true)} (${MoneyFormat.formatPercent(marginPct)})",
              style = LedgerNumberSmall,
              color = if (unitProfit >= 0) semantic.profit else scheme.error,
            )
          }
        }

        if (isNewItem) {
          Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              OutlinedTextField(
                value = qtyText,
                onValueChange = { if (it.all(Char::isDigit)) qtyText = it },
                label = { Text("Opening Qty") },
                singleLine = true,
                shape = MaterialTheme.shapes.medium,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(1f).testTag("item_qty_input"),
              )
              OutlinedTextField(
                value = category,
                onValueChange = { category = it },
                label = { Text("Category") },
                singleLine = true,
                shape = MaterialTheme.shapes.medium,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                modifier = Modifier.weight(1f).testTag("item_category_input"),
              )
            }
            Row(
              modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
              horizontalArrangement = Arrangement.spacedBy(6.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text("Qty:", style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant)
              listOf("1", "5", "10", "25").forEach { preset ->
                ShadcnFilterPill(
                  selected = qtyText == preset,
                  onClick = { qtyText = preset },
                  label = preset,
                )
              }
            }
          }
        } else {
          OutlinedTextField(
            value = category,
            onValueChange = { category = it },
            label = { Text("Category") },
            singleLine = true,
            shape = MaterialTheme.shapes.medium,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
            modifier = Modifier.fillMaxWidth().testTag("item_category_input"),
          )
        }

        Row(
          modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          categorySuggestions.forEach { cat ->
            ShadcnFilterPill(
              selected = category.equals(cat, ignoreCase = true),
              onClick = { category = cat },
              label = cat,
            )
          }
        }

        TextButton(
          onClick = { showMoreOptions = !showMoreOptions },
          modifier = Modifier.testTag("toggle_more_item_options"),
        ) {
          Text(
            text =
              if (showMoreOptions) "Hide optional fields"
              else "More details (SKU, Reorder alert, Notes)",
            style = MaterialTheme.typography.labelMedium,
          )
        }

        if (showMoreOptions) {
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
              value = sku,
              onValueChange = { sku = it },
              label = { Text("SKU / Barcode") },
              singleLine = true,
              shape = MaterialTheme.shapes.medium,
              modifier = Modifier.weight(1f).testTag("item_sku_input"),
            )
            OutlinedTextField(
              value = reorderText,
              onValueChange = { if (it.all(Char::isDigit)) reorderText = it },
              label = { Text("Reorder Alert At") },
              singleLine = true,
              shape = MaterialTheme.shapes.medium,
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
              modifier = Modifier.weight(1f).testTag("item_reorder_input"),
            )
          }

          OutlinedTextField(
            value = notes,
            onValueChange = { notes = it },
            label = { Text("Notes (optional)") },
            maxLines = 2,
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier.fillMaxWidth(),
          )
        }

        if (errorMsg != null) {
          Text(
            text = errorMsg!!,
            style = MaterialTheme.typography.bodySmall,
            color = scheme.error,
          )
        }
      }
    },
    confirmButton = {
      Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        if (isNewItem && onSaveAndContinue != null) {
          ShadcnOutlineButton(
            modifier = Modifier.testTag("save_and_next_item_button"),
            onClick = {
              val savedName = name.trim()
              if (validateAndBuild(onSaveAndContinue)) {
                name = ""
                sku = ""
                qtyText = "1"
                costText = ""
                sellText = ""
                notes = ""
                errorMsg = null
                savedBanner = "Saved \"$savedName\" — ready for next item"
              }
            },
          ) {
            Text("Save & Next")
          }
        }
        ShadcnPrimaryButton(
          modifier = Modifier.testTag("save_item_button"),
          onClick = { validateAndBuild(onSave) },
        ) {
          Text(if (isNewItem) "Add Item" else "Save Changes")
        }
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Cancel") }
    },
  )
}

@Composable
fun RestockDialog(
  item: InventoryItemEntity,
  currency: CurrencyOption,
  onDismiss: () -> Unit,
  onRestock: (addedQty: Int, unitCostCents: Long, updateReferenceCost: Boolean, note: String) -> Unit,
) {
  var qtyText by remember(item) { mutableStateOf("10") }
  var costText by remember(item) { mutableStateOf(MoneyFormat.formatCentsPlain(item.costCents)) }
  var updateRefCost by remember { mutableStateOf(true) }
  var note by remember { mutableStateOf("") }
  var errorMsg by remember { mutableStateOf<String?>(null) }

  val parsedQty = qtyText.toIntOrNull() ?: 0
  val parsedCost = MoneyFormat.parseCentsOrNull(costText) ?: 0L
  val totalSpend = parsedQty.toLong() * parsedCost
  val semantic = LocalSemanticColors.current

  AlertDialog(
    onDismissRequest = onDismiss,
    shape = RoundedCornerShape(10.dp),
    containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
    title = { Text("Restock Purchase", style = MaterialTheme.typography.titleLarge) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
          text = "${item.name} · Current stock: ${item.quantity}",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(
            value = qtyText,
            onValueChange = {
              if (it.all(Char::isDigit)) {
                qtyText = it
                errorMsg = null
              }
            },
            label = { Text("Add Qty *") },
            singleLine = true,
            shape = MaterialTheme.shapes.medium,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.weight(1f).testTag("restock_qty_input"),
          )
          OutlinedTextField(
            value = costText,
            onValueChange = {
              costText = it
              errorMsg = null
            },
            label = { Text("Unit Cost (${currency.symbol})") },
            singleLine = true,
            shape = MaterialTheme.shapes.medium,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.weight(1f).testTag("restock_cost_input"),
          )
        }
        Row(
          modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          listOf("5", "10", "25", "50").forEach { preset ->
            ShadcnFilterPill(
              selected = qtyText == preset,
              onClick = {
                qtyText = preset
                errorMsg = null
              },
              label = "+$preset",
            )
          }
        }
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Checkbox(
            checked = updateRefCost,
            onCheckedChange = { updateRefCost = it },
          )
          Spacer(Modifier.width(4.dp))
          Text(
            text = "Update item's reference unit cost",
            style = MaterialTheme.typography.bodyMedium,
          )
        }
        OutlinedTextField(
          value = note,
          onValueChange = { note = it },
          label = { Text("Supplier / Note (optional)") },
          singleLine = true,
          shape = MaterialTheme.shapes.medium,
          modifier = Modifier.fillMaxWidth(),
        )
        Surface(
          shape = MaterialTheme.shapes.medium,
          color = semantic.mutedSurface,
          border = BorderStroke(1.dp, semantic.cardBorder),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 9.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text("Purchase Total", style = MaterialTheme.typography.bodySmall)
            Text(
              text = MoneyFormat.formatCents(totalSpend, currency),
              style = LedgerNumberMedium,
              color = MaterialTheme.colorScheme.onSurface,
            )
          }
        }
        if (errorMsg != null) {
          Text(errorMsg!!, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        }
      }
    },
    confirmButton = {
      ShadcnPrimaryButton(
        modifier = Modifier.testTag("confirm_restock_button"),
        onClick = {
          val qty = qtyText.toIntOrNull()
          if (qty == null || qty <= 0) {
            errorMsg = "Enter a positive quantity to restock."
            return@ShadcnPrimaryButton
          }
          val unitCost = MoneyFormat.parseCentsOrNull(costText)
          if (unitCost == null) {
            errorMsg = "Enter a valid unit cost."
            return@ShadcnPrimaryButton
          }
          onRestock(qty, unitCost, updateRefCost, note.trim())
        },
      ) {
        Text("Record Restock")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Cancel") }
    },
  )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CustomAdjustStockDialog(
  item: InventoryItemEntity,
  initialDeltaSign: Int,
  initialReason: MovementReason,
  onDismiss: () -> Unit,
  onConfirm: (delta: Int, reason: MovementReason, note: String) -> Unit,
) {
  var isAdd by remember { mutableStateOf(initialDeltaSign >= 0) }
  var amountText by remember { mutableStateOf("1") }
  var reason by remember { mutableStateOf(initialReason) }
  var note by remember { mutableStateOf("") }
  var errorMsg by remember { mutableStateOf<String?>(null) }

  AlertDialog(
    onDismissRequest = onDismiss,
    shape = RoundedCornerShape(10.dp),
    containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
    title = { Text("Adjust Stock", style = MaterialTheme.typography.titleLarge) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
          text = "${item.name} · Available: ${item.quantity}",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        ShadcnTabs(
          options = listOf(true, false),
          selected = isAdd,
          onSelect = { isAdd = it },
          labelOf = { if (it) "+ Add Stock" else "− Remove Stock" },
          tagPrefix = "adjust_sign",
        )
        OutlinedTextField(
          value = amountText,
          onValueChange = {
            if (it.all(Char::isDigit)) {
              amountText = it
              errorMsg = null
            }
          },
          label = { Text("Quantity") },
          singleLine = true,
          shape = MaterialTheme.shapes.medium,
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
          modifier = Modifier.fillMaxWidth(),
        )
        Text("Reason Tag", style = MaterialTheme.typography.labelLarge)
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          MovementReason.entries.forEach { r ->
            ShadcnFilterPill(
              selected = reason == r,
              onClick = { reason = r },
              label = r.label,
            )
          }
        }
        OutlinedTextField(
          value = note,
          onValueChange = { note = it },
          label = { Text("Note (optional)") },
          singleLine = true,
          shape = MaterialTheme.shapes.medium,
          modifier = Modifier.fillMaxWidth(),
        )
        if (errorMsg != null) {
          Text(errorMsg!!, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        }
      }
    },
    confirmButton = {
      ShadcnPrimaryButton(
        onClick = {
          val qty = amountText.toIntOrNull()
          if (qty == null || qty <= 0) {
            errorMsg = "Enter a positive quantity."
            return@ShadcnPrimaryButton
          }
          val delta = if (isAdd) qty else -qty
          if (item.quantity + delta < 0) {
            errorMsg = "Cannot remove $qty; only ${item.quantity} in stock."
            return@ShadcnPrimaryButton
          }
          onConfirm(delta, reason, note.trim())
        },
      ) {
        Text("Apply")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Cancel") }
    },
  )
}

@Composable
fun ItemMovementsDialog(
  item: InventoryItemEntity,
  movements: List<StockMovementEntity>,
  currency: CurrencyOption,
  onDismiss: () -> Unit,
) {
  AlertDialog(
    onDismissRequest = onDismiss,
    shape = RoundedCornerShape(10.dp),
    containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
    title = {
      Column {
        Text(item.name, style = MaterialTheme.typography.titleLarge)
        Text(
          text = "Movement Ledger · On hand: ${item.quantity}",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    },
    text = {
      if (movements.isEmpty()) {
        Text(
          text = "No stock movements recorded for this item yet.",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.padding(vertical = 12.dp),
        )
      } else {
        LazyColumn(
          modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          items(movements, key = { it.id }) { m ->
            val reason = MovementReason.fromCode(m.reason)
            Column(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                MovementReasonBadge(reason)
                Text(
                  text = if (m.deltaQuantity >= 0) "+${m.deltaQuantity}" else "${m.deltaQuantity}",
                  style = LedgerNumberMedium,
                  color =
                    if (m.deltaQuantity >= 0) LocalSemanticColors.current.inStock
                    else MaterialTheme.colorScheme.error,
                )
              }
              Spacer(Modifier.height(4.dp))
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Text(
                  text = "${m.quantityBefore} → ${m.quantityAfter} units",
                  style = LedgerNumberSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (m.unitCostCents != null) {
                  Text(
                    text = "@ ${MoneyFormat.formatCents(m.unitCostCents, currency)}",
                    style = LedgerNumberSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
              if (m.note.isNotBlank()) {
                Text(
                  text = m.note,
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              Text(
                text = MoneyFormat.formatTimestamp(m.createdAt),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.outline,
              )
              Spacer(Modifier.height(6.dp))
              HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
          }
        }
      }
    },
    confirmButton = {
      ShadcnOutlineButton(onClick = onDismiss) { Text("Close") }
    },
  )
}
