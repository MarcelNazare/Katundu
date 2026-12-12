package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.InventoryItemEntity
import com.example.domain.model.AppSettings
import com.example.domain.model.MoneyFormat
import com.example.domain.model.PriceRoundingRule
import com.example.domain.model.PricingCalculator
import com.example.domain.model.PricingCalculatorInput
import com.example.domain.model.PricingCalculatorResult
import com.example.domain.model.PricingMode
import com.example.ui.components.AddEditItemDialog
import com.example.ui.components.ShadcnBadge
import com.example.ui.components.ShadcnBadgeVariant
import com.example.ui.components.ShadcnCard
import com.example.ui.components.ShadcnFilterPill
import com.example.ui.components.ShadcnOutlineButton
import com.example.ui.components.ShadcnPrimaryButton
import com.example.ui.components.ShadcnTabs
import com.example.ui.theme.LedgerNumberLarge
import com.example.ui.theme.LedgerNumberMedium
import com.example.ui.theme.LedgerNumberSmall
import com.example.ui.theme.LocalSemanticColors
import com.example.ui.viewmodel.PricingUiState
import kotlin.math.roundToInt
import kotlin.math.roundToLong

@Composable
fun PricingScreen(
  uiState: PricingUiState,
  allItems: List<InventoryItemEntity>,
  existingCategories: List<String>,
  settings: AppSettings,
  onModeSelect: (PricingMode) -> Unit,
  onUnitCostChange: (String) -> Unit,
  onExtraCostChange: (String) -> Unit,
  onTargetPercentChange: (String) -> Unit,
  onManualSellPriceChange: (String) -> Unit,
  onPaymentFeePercentChange: (String) -> Unit,
  onFixedFeeChange: (String) -> Unit,
  onIncludeTaxChange: (Boolean) -> Unit,
  onRoundingRuleSelect: (PriceRoundingRule) -> Unit,
  onBatchUnitsChange: (String) -> Unit,
  onBatchOverheadChange: (String) -> Unit,
  onSelectInventoryItem: (InventoryItemEntity) -> Unit,
  onUnlinkItem: () -> Unit,
  onApplyToLinkedItem: () -> Unit,
  onSaveAsNewItem: (
    name: String,
    sku: String,
    category: String,
    initialQuantity: Int,
    reorderLevel: Int,
    costCents: Long,
    sellPriceCents: Long,
    notes: String,
  ) -> Unit,
  modifier: Modifier = Modifier,
) {
  var showItemPicker by remember { mutableStateOf(false) }
  var showSaveNewDialog by remember { mutableStateOf(false) }

  val scheme = MaterialTheme.colorScheme
  val semantic = LocalSemanticColors.current
  val currency = settings.currency
  val res = uiState.result

  Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    LazyColumn(
      modifier = Modifier.fillMaxSize().widthIn(max = 720.dp),
      contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      // Header + Link Item Selector
      item {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text("Pricing Calculator", style = MaterialTheme.typography.headlineMedium)
            Text(
              text = "Model unit margins, fees, rounding & break-even",
              style = MaterialTheme.typography.bodySmall,
              color = scheme.onSurfaceVariant,
            )
          }
          ShadcnOutlineButton(
            onClick = { showItemPicker = true },
            enabled = allItems.isNotEmpty(),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            modifier = Modifier.testTag("pricing_pick_item_button"),
          ) {
            Icon(Icons.Rounded.Link, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(if (uiState.linkedItemId != null) "Switch" else "Link Item")
          }
        }
      }

      // Linked Item Banner
      if (uiState.linkedItemName != null) {
        item {
          Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(8.dp),
            color = semantic.mutedSurface,
            border = BorderStroke(1.dp, semantic.cardBorder),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f),
              ) {
                Icon(Icons.Rounded.Inventory2, contentDescription = null, modifier = Modifier.size(16.dp), tint = scheme.onSurfaceVariant)
                Text(
                  text = "Linked: ${uiState.linkedItemName}",
                  style = MaterialTheme.typography.labelLarge,
                  color = scheme.onSurface,
                )
              }
              IconButton(
                onClick = onUnlinkItem,
                modifier = Modifier.size(32.dp),
              ) {
                Icon(Icons.Rounded.Close, contentDescription = "Unlink item", modifier = Modifier.size(16.dp))
              }
            }
          }
        }
      }

      // Calculation Mode Tabs
      item {
        ShadcnTabs(
          options = PricingMode.entries,
          selected = uiState.mode,
          onSelect = onModeSelect,
          labelOf = { it.label },
          tagPrefix = "pricing_mode",
        )
      }

      // Live Output Summary Card
      item {
        ShadcnCard(containerColor = scheme.surfaceContainerLowest) {
          Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.Top,
            ) {
              Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                  text = if (uiState.mode == PricingMode.FROM_PRICE) "SELLING PRICE" else "RECOMMENDED SELLING PRICE",
                  style = MaterialTheme.typography.labelMedium,
                  color = scheme.onSurfaceVariant,
                )
                Text(
                  text = MoneyFormat.formatCents(res.recommendedSellPriceCents, currency),
                  style = MaterialTheme.typography.displaySmall,
                  color = scheme.onSurface,
                  modifier = Modifier.testTag("pricing_recommended_price"),
                )
                if (uiState.includeTax && !settings.taxInclusive && res.taxPerUnitCents > 0L) {
                  Text(
                    text = "Customer pays ${MoneyFormat.formatCents(res.customerTotalPriceCents, currency)} incl. tax",
                    style = LedgerNumberSmall,
                    color = scheme.onSurfaceVariant,
                  )
                }
              }

              ShadcnBadge(
                text =
                  if (!res.isFeasible) "Check Inputs"
                  else if (res.profitPerUnitCents >= 0L) "Margin ${MoneyFormat.formatPercent(res.grossMarginPercent)}"
                  else "Loss",
                variant =
                  when {
                    !res.isFeasible || res.profitPerUnitCents < 0L -> ShadcnBadgeVariant.DESTRUCTIVE
                    res.grossMarginPercent >= 25.0 -> ShadcnBadgeVariant.SUCCESS
                    else -> ShadcnBadgeVariant.WARNING
                  },
              )
            }

            if (!res.isFeasible && res.infeasibilityReason != null) {
              Surface(
                shape = RoundedCornerShape(6.dp),
                color = semantic.outOfStockContainer,
                border = BorderStroke(1.dp, semantic.outOfStockBorder),
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth().padding(10.dp),
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = semantic.outOfStock, modifier = Modifier.size(16.dp))
                  Text(res.infeasibilityReason, style = MaterialTheme.typography.bodySmall, color = semantic.outOfStock)
                }
              }
            }

            // Stacked Breakdown Proportion Bar
            PriceBreakdownBar(
              costCents = res.baseCostPerUnitCents,
              feesAndTaxCents = res.paymentFeePerUnitCents + res.taxPerUnitCents,
              profitCents = res.profitPerUnitCents,
            )

            // 2x2 Metrics Grid
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              PricingKpiTile(
                label = "Profit / Unit",
                value = MoneyFormat.formatCents(res.profitPerUnitCents, currency, showPositiveSign = true),
                valueColor = if (res.profitPerUnitCents >= 0L) semantic.profit else scheme.error,
                modifier = Modifier.weight(1f),
              )
              PricingKpiTile(
                label = "Markup",
                value = MoneyFormat.formatPercent(res.markupPercent),
                valueColor = scheme.onSurface,
                modifier = Modifier.weight(1f),
              )
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              PricingKpiTile(
                label = "Landed Cost",
                value = MoneyFormat.formatCents(res.baseCostPerUnitCents, currency),
                valueColor = scheme.onSurface,
                modifier = Modifier.weight(1f),
              )
              PricingKpiTile(
                label = "Fees & Tax",
                value = MoneyFormat.formatCents(res.paymentFeePerUnitCents + res.taxPerUnitCents, currency),
                valueColor = if (res.paymentFeePerUnitCents + res.taxPerUnitCents > 0L) semantic.lowStock else scheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
              )
            }

            // Psychological Rounding Strip (for target margin / markup modes)
            if (uiState.mode != PricingMode.FROM_PRICE) {
              Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Price Rounding", style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant)
                Row(
                  modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                  PriceRoundingRule.entries.forEach { rule ->
                    ShadcnFilterPill(
                      selected = uiState.roundingRule == rule,
                      label = rule.label,
                      onClick = { onRoundingRuleSelect(rule) },
                      modifier = Modifier.testTag("rounding_${rule.name.lowercase()}"),
                    )
                  }
                }
              }
            }

            // Apply / Save Actions
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              if (uiState.linkedItemId != null) {
                ShadcnPrimaryButton(
                  onClick = onApplyToLinkedItem,
                  modifier = Modifier.weight(1f).testTag("apply_price_to_item_button"),
                ) {
                  Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                  Spacer(Modifier.width(6.dp))
                  Text("Update Item Price")
                }
              }
              ShadcnOutlineButton(
                onClick = { showSaveNewDialog = true },
                modifier = Modifier.weight(1f).testTag("save_new_item_from_pricing_button"),
              ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("New Stock Item")
              }
            }
          }
        }
      }

      // Price Sensitivity Comparison (-10% / Selected / +10%)
      if (res.recommendedSellPriceCents > 0L) {
        item {
          PriceSensitivityCard(
            uiState = uiState,
            settings = settings,
            currentResult = res,
            onSelectScenarioPrice = { scenarioCents ->
              onModeSelect(PricingMode.FROM_PRICE)
              onManualSellPriceChange(MoneyFormat.formatCentsPlain(scenarioCents))
            },
          )
        }
      }

      // Cost & Target Inputs Card
      item {
        ShadcnCard(containerColor = scheme.surfaceContainerLowest) {
          Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Cost & Pricing Inputs", style = MaterialTheme.typography.titleMedium)

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              OutlinedTextField(
                value = uiState.unitCostInput,
                onValueChange = onUnitCostChange,
                label = { Text("Unit Cost (${currency.symbol})") },
                placeholder = { Text("0.00") },
                singleLine = true,
                shape = MaterialTheme.shapes.medium,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.weight(1f).testTag("pricing_unit_cost_input"),
              )
              OutlinedTextField(
                value = uiState.extraUnitCostInput,
                onValueChange = onExtraCostChange,
                label = { Text("Packaging / Unit") },
                placeholder = { Text("0.00") },
                singleLine = true,
                shape = MaterialTheme.shapes.medium,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.weight(1f).testTag("pricing_extra_cost_input"),
              )
            }

            if (uiState.mode == PricingMode.FROM_PRICE) {
              OutlinedTextField(
                value = uiState.manualSellPriceInput,
                onValueChange = onManualSellPriceChange,
                label = { Text("Selling Price (${currency.symbol})") },
                placeholder = { Text("0.00") },
                singleLine = true,
                shape = MaterialTheme.shapes.medium,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth().testTag("pricing_manual_price_input"),
              )

              // Quick price adjustment pills
              Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                listOf(-10, -5, 5, 10, 20).forEach { pct ->
                  val label = if (pct > 0) "+$pct%" else "$pct%"
                  ShadcnFilterPill(
                    selected = false,
                    label = label,
                    onClick = {
                      val currentCents = MoneyFormat.parseCentsOrNull(uiState.manualSellPriceInput) ?: 0L
                      val nextCents = (currentCents * (100.0 + pct) / 100.0).roundToLong().coerceAtLeast(0L)
                      onManualSellPriceChange(MoneyFormat.formatCentsPlain(nextCents))
                    },
                  )
                }
              }
            } else {
              val isMargin = uiState.mode == PricingMode.TARGET_MARGIN
              val maxRange = if (isMargin) 85f else 200f
              val currentPct =
                (uiState.targetPercentInput.toFloatOrNull() ?: 35f).coerceIn(0f, maxRange)

              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(
                  text = if (isMargin) "Target Gross Margin %" else "Target Markup %",
                  style = MaterialTheme.typography.labelLarge,
                )
                OutlinedTextField(
                  value = uiState.targetPercentInput,
                  onValueChange = onTargetPercentChange,
                  suffix = { Text("%") },
                  singleLine = true,
                  shape = MaterialTheme.shapes.medium,
                  keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                  modifier = Modifier.width(110.dp).testTag("pricing_target_percent_input"),
                )
              }

              Slider(
                value = currentPct,
                onValueChange = { onTargetPercentChange(it.roundToInt().toString()) },
                valueRange = 0f..maxRange,
                colors =
                  SliderDefaults.colors(
                    thumbColor = scheme.primary,
                    activeTrackColor = scheme.primary,
                    inactiveTrackColor = semantic.cardBorder,
                  ),
                modifier = Modifier.fillMaxWidth().testTag("pricing_target_slider"),
              )

              val presets = if (isMargin) listOf(15, 25, 35, 50, 65) else listOf(25, 50, 75, 100, 150)
              Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                presets.forEach { preset ->
                  ShadcnFilterPill(
                    selected = uiState.targetPercentInput == preset.toString(),
                    label = "$preset%",
                    onClick = { onTargetPercentChange(preset.toString()) },
                  )
                }
              }
            }

            HorizontalDivider(color = semantic.cardBorder)

            // Payment Fees & Tax Toggle
            Text("Transaction Fees & Tax", style = MaterialTheme.typography.titleSmall)

            Row(
              modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              listOf("0" to "No Fee", "1.5" to "1.5% MoMo", "2.9" to "2.9% Card", "3.5" to "3.5%").forEach { (valStr, label) ->
                ShadcnFilterPill(
                  selected = uiState.paymentFeePercentInput == valStr,
                  label = label,
                  onClick = { onPaymentFeePercentChange(valStr) },
                )
              }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              OutlinedTextField(
                value = uiState.paymentFeePercentInput,
                onValueChange = onPaymentFeePercentChange,
                label = { Text("Fee %") },
                suffix = { Text("%") },
                singleLine = true,
                shape = MaterialTheme.shapes.medium,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.weight(1f),
              )
              OutlinedTextField(
                value = uiState.fixedFeeInput,
                onValueChange = onFixedFeeChange,
                label = { Text("Fixed Fee (${currency.symbol})") },
                placeholder = { Text("0.00") },
                singleLine = true,
                shape = MaterialTheme.shapes.medium,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.weight(1f),
              )
            }

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text("Factor in Tax", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                Text(
                  text =
                    "Uses ${MoneyFormat.formatTaxRateBps(settings.taxRateBps)} (${if (settings.taxInclusive) "inclusive" else "exclusive"}) from Settings",
                  style = MaterialTheme.typography.bodySmall,
                  color = scheme.onSurfaceVariant,
                )
              }
              Switch(
                checked = uiState.includeTax,
                onCheckedChange = onIncludeTaxChange,
                modifier = Modifier.testTag("pricing_tax_switch"),
              )
            }
          }
        }
      }

      // Batch & Break-Even Planner Card
      item {
        ShadcnCard(containerColor = scheme.surfaceContainerLowest) {
          Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Rounded.Calculate, contentDescription = null, modifier = Modifier.size(18.dp), tint = scheme.onSurface)
                Text("Batch & Break-Even", style = MaterialTheme.typography.titleMedium)
              }
              ShadcnBadge(
                text =
                  when (val be = res.breakEvenUnits) {
                    null -> "No break-even"
                    0 -> "Instant profit"
                    else -> "Break-even: $be units"
                  },
                variant = if (res.breakEvenUnits != null) ShadcnBadgeVariant.SECONDARY else ShadcnBadgeVariant.DESTRUCTIVE,
              )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              OutlinedTextField(
                value = uiState.batchUnitsInput,
                onValueChange = { if (it.all(Char::isDigit)) onBatchUnitsChange(it) },
                label = { Text("Batch Qty") },
                singleLine = true,
                shape = MaterialTheme.shapes.medium,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(1f),
              )
              OutlinedTextField(
                value = uiState.batchOverheadInput,
                onValueChange = onBatchOverheadChange,
                label = { Text("Fixed Overhead (${currency.symbol})") },
                placeholder = { Text("0.00") },
                singleLine = true,
                shape = MaterialTheme.shapes.medium,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.weight(1.3f),
              )
            }

            Surface(
              shape = RoundedCornerShape(8.dp),
              color = semantic.mutedSurface,
              border = BorderStroke(1.dp, semantic.cardBorder),
            ) {
              Column(
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                BatchRow("Batch Net Revenue", MoneyFormat.formatCents(res.batchRevenueCents, currency))
                BatchRow("Total Batch Costs", MoneyFormat.formatCents(res.batchTotalCostCents, currency))
                HorizontalDivider(color = semantic.cardBorder)
                BatchRow(
                  label = "Net Batch Profit",
                  value = MoneyFormat.formatCents(res.batchNetProfitCents, currency, showPositiveSign = true),
                  valueColor = if (res.batchNetProfitCents >= 0L) semantic.profit else scheme.error,
                )
              }
            }
          }
        }
      }

      item { Spacer(Modifier.height(16.dp)) }
    }
  }

  if (showItemPicker) {
    AlertDialog(
      onDismissRequest = { showItemPicker = false },
      shape = RoundedCornerShape(10.dp),
      containerColor = scheme.surfaceContainerLowest,
      title = { Text("Load Stock Item", style = MaterialTheme.typography.titleLarge) },
      text = {
        LazyColumn(
          modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          items(allItems, key = { it.id }) { item ->
            ShadcnCard(
              contentPadding = 12.dp,
              onClick = {
                onSelectInventoryItem(item)
                showItemPicker = false
              },
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(item.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                  Text(
                    text = "Cost ${MoneyFormat.formatCents(item.costCents, currency)} · Sell ${MoneyFormat.formatCents(item.sellPriceCents, currency)}",
                    style = LedgerNumberSmall,
                    color = scheme.onSurfaceVariant,
                  )
                }
                ShadcnBadge(text = "${item.quantity} qty", variant = ShadcnBadgeVariant.OUTLINE)
              }
            }
          }
        }
      },
      confirmButton = {
        ShadcnOutlineButton(onClick = { showItemPicker = false }) { Text("Close") }
      },
    )
  }

  if (showSaveNewDialog) {
    val prefilled =
      InventoryItemEntity(
        id = 0L,
        name = "",
        sku = "",
        category = "General",
        quantity = uiState.batchUnitsInput.toIntOrNull() ?: 1,
        reorderLevel = 5,
        costCents = MoneyFormat.parseCentsOrNull(uiState.unitCostInput) ?: 0L,
        sellPriceCents = res.recommendedSellPriceCents,
      )
    AddEditItemDialog(
      existingItem = prefilled,
      currency = currency,
      existingCategories = existingCategories,
      onDismiss = { showSaveNewDialog = false },
      onSave = { name, sku, cat, qty, reorder, cost, sell, notes ->
        onSaveAsNewItem(name, sku, cat, qty, reorder, cost, sell, notes)
        showSaveNewDialog = false
      },
    )
  }
}

@Composable
private fun PriceBreakdownBar(
  costCents: Long,
  feesAndTaxCents: Long,
  profitCents: Long,
) {
  val scheme = MaterialTheme.colorScheme
  val semantic = LocalSemanticColors.current
  val safeCost = costCents.coerceAtLeast(0L)
  val safeFee = feesAndTaxCents.coerceAtLeast(0L)
  val safeProfit = profitCents.coerceAtLeast(0L)
  val total = (safeCost + safeFee + safeProfit).coerceAtLeast(1L)

  val costFrac = safeCost.toFloat() / total.toFloat()
  val feeFrac = safeFee.toFloat() / total.toFloat()
  val profitFrac = safeProfit.toFloat() / total.toFloat()

  Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
    Canvas(
      modifier =
        Modifier.fillMaxWidth()
          .height(10.dp)
          .clip(RoundedCornerShape(5.dp))
    ) {
      drawRect(color = semantic.mutedSurface, size = size)
      var cursorX = 0f
      val costW = size.width * costFrac
      val feeW = size.width * feeFrac
      val profitW = size.width * profitFrac

      if (costW > 0f) {
        drawRoundRect(
          color = scheme.primary,
          topLeft = Offset(cursorX, 0f),
          size = Size(costW, size.height),
          cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
        )
        cursorX += costW
      }
      if (feeW > 0f) {
        drawRect(
          color = semantic.lowStock,
          topLeft = Offset(cursorX, 0f),
          size = Size(feeW, size.height),
        )
        cursorX += feeW
      }
      if (profitW > 0f) {
        drawRoundRect(
          color = semantic.profit,
          topLeft = Offset(cursorX, 0f),
          size = Size(profitW, size.height),
          cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
        )
      }
    }

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      BreakdownDot(color = scheme.primary, text = "Cost ${(costFrac * 100f).roundToInt()}%")
      if (safeFee > 0L) {
        BreakdownDot(color = semantic.lowStock, text = "Fees/Tax ${(feeFrac * 100f).roundToInt()}%")
      }
      BreakdownDot(
        color = if (profitCents >= 0L) semantic.profit else scheme.error,
        text = "Profit ${(profitFrac * 100f).roundToInt()}%",
      )
    }
  }
}

@Composable
private fun BreakdownDot(color: Color, text: String) {
  Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
    Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(color))
    Text(text = text, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
  }
}

@Composable
private fun PricingKpiTile(
  label: String,
  value: String,
  valueColor: Color,
  modifier: Modifier = Modifier,
) {
  val semantic = LocalSemanticColors.current
  Surface(
    modifier = modifier,
    shape = RoundedCornerShape(8.dp),
    color = semantic.mutedSurface,
    border = BorderStroke(1.dp, semantic.cardBorder),
  ) {
    Column(
      modifier = Modifier.padding(10.dp),
      verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
      Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
      Text(value, style = LedgerNumberMedium, color = valueColor, maxLines = 1)
    }
  }
}

@Composable
private fun BatchRow(
  label: String,
  value: String,
  valueColor: Color = MaterialTheme.colorScheme.onSurface,
) {
  Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
    Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Text(value, style = LedgerNumberMedium, color = valueColor)
  }
}

@Composable
private fun PriceSensitivityCard(
  uiState: PricingUiState,
  settings: AppSettings,
  currentResult: PricingCalculatorResult,
  onSelectScenarioPrice: (Long) -> Unit,
) {
  val scheme = MaterialTheme.colorScheme
  val semantic = LocalSemanticColors.current
  val currency = settings.currency
  val basePrice = currentResult.recommendedSellPriceCents
  val unitCost = MoneyFormat.parseCentsOrNull(uiState.unitCostInput) ?: 0L
  val extraCost = MoneyFormat.parseCentsOrNull(uiState.extraUnitCostInput) ?: 0L
  val feeBps = MoneyFormat.parseTaxRateBpsOrNull(uiState.paymentFeePercentInput) ?: 0
  val fixedFee = MoneyFormat.parseCentsOrNull(uiState.fixedFeeInput) ?: 0L

  val lowPrice = (basePrice * 90L + 50L) / 100L
  val highPrice = (basePrice * 110L + 50L) / 100L

  val lowResult =
    PricingCalculator.calculate(
      PricingCalculatorInput(
        mode = PricingMode.FROM_PRICE,
        unitCostCents = unitCost,
        extraUnitCostCents = extraCost,
        manualSellPriceCents = lowPrice,
        paymentFeeBps = feeBps,
        fixedFeeCents = fixedFee,
        includeTax = uiState.includeTax,
        taxRateBps = settings.taxRateBps,
        taxInclusive = settings.taxInclusive,
      )
    )
  val highResult =
    PricingCalculator.calculate(
      PricingCalculatorInput(
        mode = PricingMode.FROM_PRICE,
        unitCostCents = unitCost,
        extraUnitCostCents = extraCost,
        manualSellPriceCents = highPrice,
        paymentFeeBps = feeBps,
        fixedFeeCents = fixedFee,
        includeTax = uiState.includeTax,
        taxRateBps = settings.taxRateBps,
        taxInclusive = settings.taxInclusive,
      )
    )

  ShadcnCard(containerColor = scheme.surfaceContainerLowest) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column {
          Text("Price Sensitivity", style = MaterialTheme.typography.titleMedium)
          Text(
            text = "Compare −10% and +10% unit profit & margin (tap to switch)",
            style = MaterialTheme.typography.bodySmall,
            color = scheme.onSurfaceVariant,
          )
        }
      }

      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        SensitivityTile(
          tag = "−10%",
          result = lowResult,
          currency = currency,
          highlighted = false,
          onClick = { onSelectScenarioPrice(lowResult.recommendedSellPriceCents) },
          modifier = Modifier.weight(1f).testTag("sensitivity_minus_10"),
        )
        SensitivityTile(
          tag = "Selected",
          result = currentResult,
          currency = currency,
          highlighted = true,
          onClick = null,
          modifier = Modifier.weight(1f).testTag("sensitivity_selected"),
        )
        SensitivityTile(
          tag = "+10%",
          result = highResult,
          currency = currency,
          highlighted = false,
          onClick = { onSelectScenarioPrice(highResult.recommendedSellPriceCents) },
          modifier = Modifier.weight(1f).testTag("sensitivity_plus_10"),
        )
      }
    }
  }
}

@Composable
private fun SensitivityTile(
  tag: String,
  result: PricingCalculatorResult,
  currency: com.example.domain.model.CurrencyOption,
  highlighted: Boolean,
  onClick: (() -> Unit)?,
  modifier: Modifier = Modifier,
) {
  val scheme = MaterialTheme.colorScheme
  val semantic = LocalSemanticColors.current
  val bg = if (highlighted) scheme.surfaceContainerLowest else semantic.mutedSurface
  val border = if (highlighted) scheme.primary else semantic.cardBorder
  val profitColor = if (result.profitPerUnitCents >= 0L) semantic.profit else scheme.error

  val content: @Composable () -> Unit = {
    Column(
      modifier = Modifier.fillMaxWidth().padding(10.dp),
      verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
      Text(
        text = tag,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = if (highlighted) FontWeight.Bold else FontWeight.Medium,
        color = if (highlighted) scheme.primary else scheme.onSurfaceVariant,
      )
      Text(
        text = MoneyFormat.formatCents(result.recommendedSellPriceCents, currency),
        style = LedgerNumberSmall,
        fontWeight = FontWeight.SemiBold,
        color = scheme.onSurface,
        maxLines = 1,
      )
      HorizontalDivider(color = semantic.cardBorder)
      Text(
        text = MoneyFormat.formatCents(result.profitPerUnitCents, currency, showPositiveSign = true),
        style = LedgerNumberSmall,
        color = profitColor,
        maxLines = 1,
      )
      Text(
        text = "${MoneyFormat.formatPercent(result.grossMarginPercent)} margin",
        style = MaterialTheme.typography.labelSmall,
        color = scheme.onSurfaceVariant,
        maxLines = 1,
      )
    }
  }

  if (onClick != null) {
    Surface(
      onClick = onClick,
      modifier = modifier,
      shape = RoundedCornerShape(8.dp),
      color = bg,
      border = BorderStroke(1.dp, border),
    ) {
      content()
    }
  } else {
    Surface(
      modifier = modifier,
      shape = RoundedCornerShape(8.dp),
      color = bg,
      border = BorderStroke(1.5.dp, border),
    ) {
      content()
    }
  }
}
