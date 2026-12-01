package com.example.ui.screens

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.InventoryItemEntity
import com.example.data.local.StockMovementEntity
import com.example.domain.model.AppSettings
import com.example.domain.model.MoneyFormat
import com.example.domain.model.MovementReason
import com.example.domain.model.StockStatus
import com.example.ui.components.AddEditItemDialog
import com.example.ui.components.CustomAdjustStockDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ItemMovementsDialog
import com.example.ui.components.RestockDialog
import com.example.ui.components.StockStatusBadge
import com.example.ui.theme.LedgerNumberLarge
import com.example.ui.theme.LedgerNumberMedium
import com.example.ui.theme.LedgerNumberSmall
import com.example.ui.theme.LocalSemanticColors
import com.example.ui.viewmodel.InventoryUiState
import kotlinx.coroutines.flow.Flow

@Composable
fun InventoryScreen(
  uiState: InventoryUiState,
  settings: AppSettings,
  observeItemMovements: (Long) -> Flow<List<StockMovementEntity>>,
  onSearchChange: (String) -> Unit,
  onCategorySelect: (String?) -> Unit,
  onStatusSelect: (StockStatus?) -> Unit,
  onAddItem: (
    name: String,
    sku: String,
    category: String,
    initialQuantity: Int,
    reorderLevel: Int,
    costCents: Long,
    sellPriceCents: Long,
    notes: String,
  ) -> Unit,
  onUpdateItem: (
    itemId: Long,
    name: String,
    sku: String,
    category: String,
    reorderLevel: Int,
    costCents: Long,
    sellPriceCents: Long,
    notes: String,
  ) -> Unit,
  onDeleteItem: (InventoryItemEntity) -> Unit,
  onAdjustStock: (itemId: Long, delta: Int, reason: MovementReason, note: String) -> Unit,
  onRestockItem: (itemId: Long, qty: Int, unitCostCents: Long, updateRef: Boolean, note: String) -> Unit,
  modifier: Modifier = Modifier,
) {
  var showAddDialog by remember { mutableStateOf(false) }
  var editTarget by remember { mutableStateOf<InventoryItemEntity?>(null) }
  var restockTarget by remember { mutableStateOf<InventoryItemEntity?>(null) }
  var adjustTarget by remember { mutableStateOf<InventoryItemEntity?>(null) }
  var historyTarget by remember { mutableStateOf<InventoryItemEntity?>(null) }
  var deleteTarget by remember { mutableStateOf<InventoryItemEntity?>(null) }
  var inlineStepReason by remember { mutableStateOf(MovementReason.ADJUSTMENT) }

  val scheme = MaterialTheme.colorScheme
  val currency = settings.currency

  Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    Column(modifier = Modifier.fillMaxSize().widthIn(max = 720.dp)) {
      // Search + Filters header
      Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        OutlinedTextField(
          value = uiState.searchQuery,
          onValueChange = onSearchChange,
          placeholder = { Text("Search name, SKU, or category") },
          leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
          trailingIcon = {
            if (uiState.searchQuery.isNotEmpty()) {
              IconButton(onClick = { onSearchChange("") }) {
                Icon(Icons.Rounded.Close, contentDescription = "Clear search")
              }
            }
          },
          singleLine = true,
          shape = MaterialTheme.shapes.medium,
          modifier = Modifier.fillMaxWidth().testTag("inventory_search_input"),
        )

        // Status filter chips
        Row(
          modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          FilterChip(
            selected = uiState.selectedStatus == null,
            onClick = { onStatusSelect(null) },
            label = { Text("All Status") },
          )
          StockStatus.entries.forEach { status ->
            FilterChip(
              selected = uiState.selectedStatus == status,
              onClick = { onStatusSelect(if (uiState.selectedStatus == status) null else status) },
              label = { Text(status.label) },
              modifier = Modifier.testTag("filter_status_${status.name.lowercase()}"),
            )
          }
        }

        // Category chips (when categories exist)
        if (uiState.categories.isNotEmpty()) {
          Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            FilterChip(
              selected = uiState.selectedCategory == null,
              onClick = { onCategorySelect(null) },
              label = { Text("All Categories") },
            )
            uiState.categories.forEach { cat ->
              FilterChip(
                selected = uiState.selectedCategory.equals(cat, ignoreCase = true),
                onClick = {
                  onCategorySelect(
                    if (uiState.selectedCategory.equals(cat, ignoreCase = true)) null else cat
                  )
                },
                label = { Text(cat) },
              )
            }
          }
        }

        // Inline +/- reason tag selector
        Surface(
          shape = MaterialTheme.shapes.small,
          color = scheme.surfaceContainerLow,
        ) {
          Row(
            modifier =
              Modifier.fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Text(
              text = "+/− Tag:",
              style = MaterialTheme.typography.labelMedium,
              color = scheme.onSurfaceVariant,
            )
            MovementReason.entries.forEach { reason ->
              FilterChip(
                selected = inlineStepReason == reason,
                onClick = { inlineStepReason = reason },
                label = { Text(reason.label) },
                modifier = Modifier.testTag("inline_reason_${reason.code}"),
              )
            }
          }
        }
      }

      if (uiState.items.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize().padding(16.dp)) {
          val isFiltered =
            uiState.searchQuery.isNotBlank() ||
              uiState.selectedCategory != null ||
              uiState.selectedStatus != null
          EmptyStateCard(
            icon = Icons.Rounded.Inventory2,
            title = if (isFiltered) "No matching items" else "No inventory items yet",
            subtitle =
              if (isFiltered) "Try clearing your search or status/category filters."
              else "Add items with SKU, cost, selling price, and reorder levels to begin tracking.",
            actionLabel = if (isFiltered) "Clear Filters" else "Add First Item",
            onAction = {
              if (isFiltered) {
                onSearchChange("")
                onCategorySelect(null)
                onStatusSelect(null)
              } else {
                showAddDialog = true
              }
            },
            actionTestTag = "inventory_empty_action",
          )
        }
      } else {
        LazyColumn(
          modifier = Modifier.fillMaxSize(),
          contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 92.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          items(uiState.items, key = { it.id }) { item ->
            InventoryItemCard(
              item = item,
              currency = currency,
              inlineReason = inlineStepReason,
              onStepMinus = {
                onAdjustStock(item.id, -1, inlineStepReason, "Inline −1 (${inlineStepReason.label})")
              },
              onStepPlus = {
                onAdjustStock(item.id, 1, inlineStepReason, "Inline +1 (${inlineStepReason.label})")
              },
              onRestock = { restockTarget = item },
              onAdjust = { adjustTarget = item },
              onHistory = { historyTarget = item },
              onEdit = { editTarget = item },
              onDelete = { deleteTarget = item },
            )
          }
        }
      }
    }

    FloatingActionButton(
      onClick = { showAddDialog = true },
      containerColor = scheme.primary,
      contentColor = scheme.onPrimary,
      modifier =
        Modifier.align(Alignment.BottomEnd)
          .padding(16.dp)
          .testTag("add_inventory_fab"),
    ) {
      Row(
        modifier = Modifier.padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Icon(Icons.Rounded.Add, contentDescription = "Add inventory item")
        Spacer(Modifier.width(6.dp))
        Text("Add Item", style = MaterialTheme.typography.labelLarge)
      }
    }
  }

  if (showAddDialog) {
    AddEditItemDialog(
      existingItem = null,
      currency = currency,
      existingCategories = uiState.categories,
      onDismiss = { showAddDialog = false },
      onSave = { name, sku, cat, qty, reorder, cost, sell, notes ->
        onAddItem(name, sku, cat, qty, reorder, cost, sell, notes)
        showAddDialog = false
      },
    )
  }

  editTarget?.let { target ->
    AddEditItemDialog(
      existingItem = target,
      currency = currency,
      existingCategories = uiState.categories,
      onDismiss = { editTarget = null },
      onSave = { name, sku, cat, _, reorder, cost, sell, notes ->
        onUpdateItem(target.id, name, sku, cat, reorder, cost, sell, notes)
        editTarget = null
      },
    )
  }

  restockTarget?.let { target ->
    RestockDialog(
      item = target,
      currency = currency,
      onDismiss = { restockTarget = null },
      onRestock = { qty, unitCost, updateRef, note ->
        onRestockItem(target.id, qty, unitCost, updateRef, note)
        restockTarget = null
      },
    )
  }

  adjustTarget?.let { target ->
    CustomAdjustStockDialog(
      item = target,
      initialDeltaSign = 1,
      initialReason = inlineStepReason,
      onDismiss = { adjustTarget = null },
      onConfirm = { delta, reason, note ->
        onAdjustStock(target.id, delta, reason, note)
        adjustTarget = null
      },
    )
  }

  historyTarget?.let { target ->
    val itemMovements by observeItemMovements(target.id).collectAsStateWithLifecycle(initialValue = emptyList())
    ItemMovementsDialog(
      item = target,
      movements = itemMovements,
      currency = currency,
      onDismiss = { historyTarget = null },
    )
  }

  deleteTarget?.let { target ->
    AlertDialog(
      onDismissRequest = { deleteTarget = null },
      title = { Text("Delete Item?") },
      text = {
        Text("Remove \"${target.name}\" from inventory? Past sale snapshots and movement logs remain preserved.")
      },
      confirmButton = {
        TextButton(
          colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
          onClick = {
            onDeleteItem(target)
            deleteTarget = null
          },
        ) {
          Text("Delete")
        }
      },
      dismissButton = {
        TextButton(onClick = { deleteTarget = null }) { Text("Cancel") }
      },
    )
  }
}

@Composable
private fun InventoryItemCard(
  item: InventoryItemEntity,
  currency: com.example.domain.model.CurrencyOption,
  inlineReason: MovementReason,
  onStepMinus: () -> Unit,
  onStepPlus: () -> Unit,
  onRestock: () -> Unit,
  onAdjust: () -> Unit,
  onHistory: () -> Unit,
  onEdit: () -> Unit,
  onDelete: () -> Unit,
) {
  val scheme = MaterialTheme.colorScheme
  val semantic = LocalSemanticColors.current
  val status = StockStatus.fromCounts(item.quantity, item.reorderLevel)
  val marginPct = MoneyFormat.calculateMarginPercent(item.sellPriceCents, item.costCents)

  Card(
    modifier = Modifier.fillMaxWidth().testTag("inventory_card_${item.id}"),
    shape = MaterialTheme.shapes.large,
    colors = CardDefaults.cardColors(containerColor = scheme.surfaceContainerLowest),
  ) {
    Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top,
      ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
          Text(
            text = item.name,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
          )
          Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Surface(
              shape = RoundedCornerShape(6.dp),
              color = scheme.surfaceContainer,
            ) {
              Text(
                text = item.category,
                style = MaterialTheme.typography.labelMedium,
                color = scheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
              )
            }
            if (item.sku.isNotBlank()) {
              Text(
                text = "SKU: ${item.sku}",
                style = LedgerNumberSmall,
                color = scheme.onSurfaceVariant,
              )
            }
          }
        }
        StockStatusBadge(status)
      }

      // Price, Cost & Inline +/- Stepper
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
          Text(
            text = "Sell ${MoneyFormat.formatCents(item.sellPriceCents, currency)}",
            style = LedgerNumberMedium,
            color = scheme.onSurface,
          )
          Text(
            text = "Cost ${MoneyFormat.formatCents(item.costCents, currency)} · ${MoneyFormat.formatPercent(marginPct)} margin",
            style = LedgerNumberSmall,
            color = semantic.profit,
          )
        }

        // Inline - / Qty / + stepper tagged with selected reason
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          FilledTonalIconButton(
            onClick = onStepMinus,
            enabled = item.quantity > 0,
            modifier = Modifier.size(48.dp).testTag("step_minus_${item.id}"),
          ) {
            Icon(
              Icons.Rounded.Remove,
              contentDescription = "Decrease stock by 1 (${inlineReason.label})",
            )
          }
          Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(horizontal = 6.dp)) {
            Text(
              text = item.quantity.toString(),
              style = LedgerNumberLarge,
              color = scheme.onSurface,
            )
            Text(
              text = "min ${item.reorderLevel}",
              style = MaterialTheme.typography.labelSmall,
              color = scheme.onSurfaceVariant,
            )
          }
          FilledIconButton(
            onClick = onStepPlus,
            colors = IconButtonDefaults.filledIconButtonColors(containerColor = scheme.primary),
            modifier = Modifier.size(48.dp).testTag("step_plus_${item.id}"),
          ) {
            Icon(
              Icons.Rounded.Add,
              contentDescription = "Increase stock by 1 (${inlineReason.label})",
            )
          }
        }
      }

      HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.6f))

      // Action bar
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        TextButton(onClick = onRestock, modifier = Modifier.testTag("restock_btn_${item.id}")) {
          Icon(Icons.Rounded.LocalShipping, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(Modifier.width(4.dp))
          Text("Restock")
        }
        TextButton(onClick = onAdjust) {
          Icon(Icons.Rounded.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(Modifier.width(4.dp))
          Text("Adjust")
        }
        IconButton(onClick = onHistory, modifier = Modifier.size(48.dp)) {
          Icon(Icons.Rounded.History, contentDescription = "View movement history")
        }
        IconButton(onClick = onEdit, modifier = Modifier.size(48.dp)) {
          Icon(Icons.Rounded.Edit, contentDescription = "Edit item")
        }
        IconButton(onClick = onDelete, modifier = Modifier.size(48.dp)) {
          Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete item", tint = scheme.error)
        }
      }
    }
  }
}
