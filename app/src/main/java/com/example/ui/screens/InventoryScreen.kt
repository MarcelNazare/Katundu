package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.PointOfSale
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.InventoryItemEntity
import com.example.data.local.StockMovementEntity
import com.example.domain.model.AppSettings
import com.example.domain.model.CurrencyOption
import com.example.domain.model.InventorySortOption
import com.example.domain.model.MoneyFormat
import com.example.domain.model.MovementReason
import com.example.domain.model.StockStatus
import com.example.ui.components.AddEditItemDialog
import com.example.ui.components.CustomAdjustStockDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ItemMovementsDialog
import com.example.ui.components.RestockDialog
import com.example.ui.components.ShadcnBadge
import com.example.ui.components.ShadcnBadgeVariant
import com.example.ui.components.ShadcnCard
import com.example.ui.components.ShadcnFilterPill
import com.example.ui.components.ShadcnOutlineButton
import com.example.ui.components.StockStatusBadge
import com.example.ui.theme.LedgerNumberLarge
import com.example.ui.theme.LedgerNumberMedium
import com.example.ui.theme.LedgerNumberSmall
import com.example.ui.theme.LocalSemanticColors
import com.example.ui.viewmodel.InventoryUiState
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow

@Composable
fun InventoryScreen(
  uiState: InventoryUiState,
  settings: AppSettings,
  observeItemMovements: (Long) -> Flow<List<StockMovementEntity>>,
  onSearchChange: (String) -> Unit,
  onCategorySelect: (String?) -> Unit,
  onStatusSelect: (StockStatus?) -> Unit,
  onSortSelect: (InventorySortOption) -> Unit,
  onAddItem: (
    name: String,
    sku: String,
    category: String,
    initialQuantity: Int,
    reorderLevel: Int,
    costCents: Long,
    sellPriceCents: Long,
    notes: String,
    quiet: Boolean,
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
  onOpenPricingForItem: (InventoryItemEntity) -> Unit,
  onQuickSellItem: (InventoryItemEntity) -> Unit,
  onLoadSampleCatalog: (() -> Unit)? = null,
  modifier: Modifier = Modifier,
) {
  var showAddDialog by remember { mutableStateOf(false) }
  var editTarget by remember { mutableStateOf<InventoryItemEntity?>(null) }
  var restockTarget by remember { mutableStateOf<InventoryItemEntity?>(null) }
  var adjustTarget by remember { mutableStateOf<InventoryItemEntity?>(null) }
  var historyTarget by remember { mutableStateOf<InventoryItemEntity?>(null) }
  var deleteTarget by remember { mutableStateOf<InventoryItemEntity?>(null) }
  var inlineStepReason by remember { mutableStateOf(MovementReason.ADJUSTMENT) }
  var showInlineReasonPicker by remember { mutableStateOf(false) }

  val scheme = MaterialTheme.colorScheme
  val semantic = LocalSemanticColors.current
  val currency = settings.currency
  val isFiltered =
    uiState.searchQuery.isNotBlank() ||
      uiState.selectedCategory != null ||
      uiState.selectedStatus != null
  val hasAnyCatalog = uiState.items.isNotEmpty() || isFiltered

  Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    Column(modifier = Modifier.fillMaxSize().widthIn(max = 720.dp)) {
      if (hasAnyCatalog) {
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

          Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            ShadcnFilterPill(
              selected = uiState.selectedStatus == null,
              onClick = { onStatusSelect(null) },
              label = "All Status",
            )
            StockStatus.entries.forEach { status ->
              ShadcnFilterPill(
                selected = uiState.selectedStatus == status,
                onClick = { onStatusSelect(if (uiState.selectedStatus == status) null else status) },
                label = status.label,
                modifier = Modifier.testTag("filter_status_${status.name.lowercase()}"),
              )
            }
          }

          if (uiState.categories.size > 1) {
            Row(
              modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              ShadcnFilterPill(
                selected = uiState.selectedCategory == null,
                onClick = { onCategorySelect(null) },
                label = "All Categories",
              )
              uiState.categories.forEach { cat ->
                ShadcnFilterPill(
                  selected = uiState.selectedCategory.equals(cat, ignoreCase = true),
                  onClick = {
                    onCategorySelect(
                      if (uiState.selectedCategory.equals(cat, ignoreCase = true)) null else cat
                    )
                  },
                  label = cat,
                )
              }
            }
          }

          // Sort Strip
          Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Icon(Icons.Rounded.SwapVert, contentDescription = null, modifier = Modifier.size(16.dp), tint = scheme.onSurfaceVariant)
            InventorySortOption.entries.forEach { sortOpt ->
              ShadcnFilterPill(
                selected = uiState.sortOption == sortOpt,
                onClick = { onSortSelect(sortOpt) },
                label = sortOpt.label,
                modifier = Modifier.testTag("sort_${sortOpt.name.lowercase()}"),
              )
            }
          }

          Surface(
            shape = MaterialTheme.shapes.medium,
            color = semantic.mutedSurface,
            border = BorderStroke(1.dp, semantic.cardBorder),
          ) {
            Column(modifier = Modifier.fillMaxWidth()) {
              Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 7.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                if (uiState.items.isNotEmpty()) {
                  Text(
                    text = "${uiState.items.size} items · ${uiState.totalUnits} units · ${MoneyFormat.formatCents(uiState.totalRetailCents, currency)}",
                    style = LedgerNumberSmall,
                    color = scheme.onSurface,
                    modifier = Modifier.weight(1f),
                  )
                } else {
                  Text(
                    text = "Quick +/− reason",
                    style = MaterialTheme.typography.labelMedium,
                    color = scheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                  )
                }
                Surface(
                  onClick = { showInlineReasonPicker = !showInlineReasonPicker },
                  shape = RoundedCornerShape(6.dp),
                  color = scheme.surfaceContainerLowest,
                  border = BorderStroke(1.dp, semantic.cardBorder),
                  modifier = Modifier.testTag("toggle_inline_reason_picker"),
                ) {
                  Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                  ) {
                    Text(
                      text = "+/−: ${inlineStepReason.label}",
                      style = MaterialTheme.typography.labelSmall,
                      color = scheme.onSurface,
                    )
                    Icon(
                      imageVector = if (showInlineReasonPicker) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                      contentDescription = "Change quick adjustment tag",
                      modifier = Modifier.size(14.dp),
                    )
                  }
                }
              }

              if (showInlineReasonPicker) {
                HorizontalDivider(color = semantic.cardBorder)
                Row(
                  modifier =
                    Modifier.fillMaxWidth()
                      .horizontalScroll(rememberScrollState())
                      .padding(horizontal = 10.dp, vertical = 6.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                  MovementReason.entries.forEach { reason ->
                    ShadcnFilterPill(
                      selected = inlineStepReason == reason,
                      onClick = {
                        inlineStepReason = reason
                        showInlineReasonPicker = false
                      },
                      label = reason.label,
                      modifier = Modifier.testTag("inline_reason_${reason.code}"),
                    )
                  }
                }
              }
            }
          }
        }
      }

      if (uiState.items.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize().padding(16.dp)) {
          Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            EmptyStateCard(
              icon = Icons.Rounded.Inventory2,
              title = if (isFiltered) "No matching items" else "Your stock shelf is empty",
              subtitle =
                if (isFiltered) "Try clearing your search or status/category filters."
                else "Add your first product with cost, selling price, and opening quantity—everything stays saved offline.",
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
            if (!isFiltered && onLoadSampleCatalog != null) {
              ShadcnOutlineButton(
                onClick = onLoadSampleCatalog,
                modifier = Modifier.fillMaxWidth().testTag("inventory_load_sample_button"),
              ) {
                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Or Try Sample Store")
              }
            }
          }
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
              onQuickSell = { onQuickSellItem(item) },
              onRestock = { restockTarget = item },
              onAdjust = { adjustTarget = item },
              onPriceCalc = { onOpenPricingForItem(item) },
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
      shape = RoundedCornerShape(10.dp),
      elevation = FloatingActionButtonDefaults.elevation(0.dp, 0.dp, 0.dp, 0.dp),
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
        onAddItem(name, sku, cat, qty, reorder, cost, sell, notes, false)
        showAddDialog = false
      },
      onSaveAndContinue = { name, sku, cat, qty, reorder, cost, sell, notes ->
        onAddItem(name, sku, cat, qty, reorder, cost, sell, notes, true)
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
      shape = RoundedCornerShape(10.dp),
      containerColor = scheme.surfaceContainerLowest,
      title = { Text("Delete Item?", style = MaterialTheme.typography.titleLarge) },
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
  currency: CurrencyOption,
  inlineReason: MovementReason,
  onStepMinus: () -> Unit,
  onStepPlus: () -> Unit,
  onQuickSell: () -> Unit,
  onRestock: () -> Unit,
  onAdjust: () -> Unit,
  onPriceCalc: () -> Unit,
  onHistory: () -> Unit,
  onEdit: () -> Unit,
  onDelete: () -> Unit,
) {
  val scheme = MaterialTheme.colorScheme
  val semantic = LocalSemanticColors.current
  val status = StockStatus.fromCounts(item.quantity, item.reorderLevel)
  val marginPct = MoneyFormat.calculateMarginPercent(item.sellPriceCents, item.costCents)
  var inlineDelta by remember(item.id) { mutableIntStateOf(0) }
  var tapSeq by remember(item.id) { mutableIntStateOf(0) }

  LaunchedEffect(tapSeq) {
    if (tapSeq > 0) {
      delay(1400L)
      inlineDelta = 0
    }
  }

  ShadcnCard(
    modifier = Modifier.testTag("inventory_card_${item.id}"),
    contentPadding = 14.dp,
  ) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top,
      ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
          Text(
            text = item.name,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
          )
          Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            ShadcnBadge(text = item.category, variant = ShadcnBadgeVariant.SECONDARY)
            if (item.sku.isNotBlank()) {
              Text(
                text = "SKU ${item.sku}",
                style = LedgerNumberSmall,
                color = scheme.onSurfaceVariant,
              )
            }
          }
        }
        StockStatusBadge(status)
      }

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

        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
          AnimatedVisibility(
            visible = inlineDelta != 0,
            enter = fadeIn(),
            exit = fadeOut(),
          ) {
            val deltaLabel = if (inlineDelta > 0) "+$inlineDelta ${inlineReason.label}" else "$inlineDelta ${inlineReason.label}"
            ShadcnBadge(
              text = deltaLabel,
              variant = if (inlineDelta > 0) ShadcnBadgeVariant.SUCCESS else ShadcnBadgeVariant.WARNING,
            )
          }
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            Surface(
              onClick = {
                inlineDelta -= 1
                tapSeq += 1
                onStepMinus()
              },
              enabled = item.quantity > 0,
              shape = RoundedCornerShape(6.dp),
              color = semantic.mutedSurface,
              border = BorderStroke(1.dp, semantic.cardBorder),
              modifier = Modifier.size(44.dp).testTag("step_minus_${item.id}"),
            ) {
              Box(contentAlignment = Alignment.Center) {
                Icon(
                  Icons.Rounded.Remove,
                  contentDescription = "Decrease stock by 1 (${inlineReason.label})",
                  tint = if (item.quantity > 0) scheme.onSurface else scheme.onSurfaceVariant.copy(alpha = 0.4f),
                  modifier = Modifier.size(18.dp),
                )
              }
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
            Surface(
              onClick = {
                inlineDelta += 1
                tapSeq += 1
                onStepPlus()
              },
              shape = RoundedCornerShape(6.dp),
              color = scheme.primary,
              modifier = Modifier.size(44.dp).testTag("step_plus_${item.id}"),
            ) {
              Box(contentAlignment = Alignment.Center) {
                Icon(
                  Icons.Rounded.Add,
                  contentDescription = "Increase stock by 1 (${inlineReason.label})",
                  tint = scheme.onPrimary,
                  modifier = Modifier.size(18.dp),
                )
              }
            }
          }
        }
      }

      HorizontalDivider(color = semantic.cardBorder)

      Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        if (item.quantity > 0) {
          TextButton(onClick = onQuickSell, modifier = Modifier.testTag("quick_sell_btn_${item.id}")) {
            Icon(Icons.Rounded.PointOfSale, contentDescription = null, modifier = Modifier.size(15.dp))
            Spacer(Modifier.width(4.dp))
            Text("Sell")
          }
        }
        TextButton(onClick = onRestock, modifier = Modifier.testTag("restock_btn_${item.id}")) {
          Icon(Icons.Rounded.LocalShipping, contentDescription = null, modifier = Modifier.size(15.dp))
          Spacer(Modifier.width(4.dp))
          Text("Restock")
        }
        TextButton(onClick = onAdjust) {
          Icon(Icons.Rounded.Tune, contentDescription = null, modifier = Modifier.size(15.dp))
          Spacer(Modifier.width(4.dp))
          Text("Adjust")
        }
        TextButton(onClick = onPriceCalc, modifier = Modifier.testTag("price_calc_btn_${item.id}")) {
          Icon(Icons.Rounded.Calculate, contentDescription = null, modifier = Modifier.size(15.dp))
          Spacer(Modifier.width(4.dp))
          Text("Price")
        }
        IconButton(onClick = onHistory, modifier = Modifier.size(44.dp)) {
          Icon(Icons.Rounded.History, contentDescription = "View movement history", modifier = Modifier.size(18.dp))
        }
        IconButton(onClick = onEdit, modifier = Modifier.size(44.dp)) {
          Icon(Icons.Rounded.Edit, contentDescription = "Edit item", modifier = Modifier.size(18.dp))
        }
        IconButton(onClick = onDelete, modifier = Modifier.size(44.dp)) {
          Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete item", tint = scheme.error, modifier = Modifier.size(18.dp))
        }
      }
    }
  }
}
