package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.model.MoneyFormat
import com.example.domain.model.StockItem
import com.example.ui.components.ShadcnBadge
import com.example.ui.components.ShadcnCard
import com.example.ui.components.ShadcnOutlineButton
import com.example.ui.components.ShadcnSeparator
import com.example.ui.components.ShadcnTabs
import com.example.ui.theme.LedgerNumberLarge
import com.example.ui.theme.LedgerNumberMedium
import com.example.ui.theme.LedgerNumberSmall
import com.example.ui.theme.LocalSemanticColors
import kotlin.math.roundToLong

private enum class CalculatorMode(val label: String) {
  MARGIN("Margin & Markup"),
  BULK("Bulk & Tiers"),
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PricingCalculatorScreen(
  allItems: List<StockItem>,
  currencySymbol: String,
  modifier: Modifier = Modifier,
) {
  val scheme = MaterialTheme.colorScheme
  val semantic = LocalSemanticColors.current

  var mode by remember { mutableStateOf(CalculatorMode.MARGIN) }
  var showItemPicker by remember { mutableStateOf(false) }

  // Margin & Markup state
  var costInput by remember { mutableStateOf("10.00") }
  var targetMarginPct by remember { mutableFloatStateOf(30f) }
  var taxPct by remember { mutableFloatStateOf(16f) }
  var discountPct by remember { mutableFloatStateOf(0f) }

  // Bulk & Tiers state
  var bulkSellPriceInput by remember { mutableStateOf("15.00") }
  var bulkQuantity by remember { mutableIntStateOf(10) }
  var bulkDiscountPct by remember { mutableFloatStateOf(10f) }

  val costValue = costInput.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
  val costCents = (costValue * 100.0).roundToLong()

  LazyColumn(
    modifier = modifier.fillMaxSize(),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp),
  ) {
    item {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "Pricing Calculator",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
          )
          Text(
            text = "Model margins, tax, and bulk tiers in real time",
            style = MaterialTheme.typography.bodySmall,
            color = scheme.onSurfaceVariant,
          )
        }
        ShadcnOutlineButton(
          onClick = { showItemPicker = true },
          enabled = allItems.isNotEmpty(),
          contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
        ) {
          Icon(Icons.Rounded.Inventory2, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(Modifier.width(6.dp))
          Text("From Stock", style = MaterialTheme.typography.labelLarge)
        }
      }
    }

    item {
      ShadcnTabs(
        options = CalculatorMode.entries,
        selected = mode,
        onSelect = { mode = it },
        label = { it.label },
      )
    }

    if (mode == CalculatorMode.MARGIN) {
      // Calculations
      val marginFraction = (targetMarginPct / 100.0).coerceIn(0.0, 0.95)
      val baseSellExTax = if (marginFraction < 1.0) costValue / (1.0 - marginFraction) else costValue
      val discountedExTax = baseSellExTax * (1.0 - discountPct / 100.0)
      val taxAmount = discountedExTax * (taxPct / 100.0)
      val finalSellIncTax = discountedExTax + taxAmount
      val profitPerUnit = discountedExTax - costValue
      val effectiveMarkupPct = if (costValue > 0.0) ((discountedExTax - costValue) / costValue) * 100.0 else 0.0
      val effectiveMarginPct = if (discountedExTax > 0.0) (profitPerUnit / discountedExTax) * 100.0 else 0.0

      item {
        ShadcnCard(modifier = Modifier.fillMaxWidth()) {
          Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = "Recommended Selling Price",
                style = MaterialTheme.typography.labelLarge,
                color = scheme.onSurfaceVariant,
              )
              ShadcnBadge(
                text = if (profitPerUnit >= 0) "Profitable" else "Below Cost",
                containerColor = if (profitPerUnit >= 0) semantic.inStockContainer else semantic.outOfStockContainer,
                contentColor = if (profitPerUnit >= 0) semantic.inStock else semantic.outOfStock,
              )
            }

            Text(
              text = MoneyFormat.format((finalSellIncTax * 100.0).roundToLong(), currencySymbol),
              style = LedgerNumberLarge,
              color = scheme.onSurface,
            )
            Text(
              text = "Includes ${taxPct.toInt()}% tax (${MoneyFormat.format((taxAmount * 100.0).roundToLong(), currencySymbol)})",
              style = MaterialTheme.typography.bodySmall,
              color = scheme.onSurfaceVariant,
            )

            ShadcnSeparator()

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              CalcMetricColumn(
                label = "Price (Ex-Tax)",
                value = MoneyFormat.format((discountedExTax * 100.0).roundToLong(), currencySymbol),
              )
              CalcMetricColumn(
                label = "Profit / Unit",
                value = MoneyFormat.format((profitPerUnit * 100.0).roundToLong(), currencySymbol),
                valueColor = if (profitPerUnit >= 0) semantic.profit else scheme.error,
              )
              CalcMetricColumn(
                label = "Markup",
                value = "${String.format("%.1f", effectiveMarkupPct)}%",
              )
            }
          }
        }
      }

      item {
        ShadcnCard(modifier = Modifier.fillMaxWidth()) {
          Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text("Cost & Margin Inputs", style = MaterialTheme.typography.titleMedium)
              TextButton(
                onClick = {
                  costInput = "10.00"
                  targetMarginPct = 30f
                  taxPct = 16f
                  discountPct = 0f
                },
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
              ) {
                Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Reset", style = MaterialTheme.typography.labelMedium)
              }
            }

            OutlinedTextField(
              value = costInput,
              onValueChange = { costInput = it.filter { ch -> ch.isDigit() || ch == '.' } },
              label = { Text("Unit Cost ($currencySymbol)") },
              singleLine = true,
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
              shape = RoundedCornerShape(6.dp),
              modifier = Modifier.fillMaxWidth(),
            )

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Text("Target Gross Margin", style = MaterialTheme.typography.labelLarge)
                Text(
                  text = "${targetMarginPct.toInt()}% (Eff: ${String.format("%.1f", effectiveMarginPct)}%)",
                  style = LedgerNumberSmall,
                  color = scheme.primary,
                )
              }
              Slider(
                value = targetMarginPct,
                onValueChange = { targetMarginPct = it },
                valueRange = 5f..80f,
                colors = SliderDefaults.colors(thumbColor = scheme.primary, activeTrackColor = scheme.primary),
              )
              FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(15f, 25f, 35f, 50f).forEach { preset ->
                  PresetChip(
                    label = "${preset.toInt()}%",
                    selected = targetMarginPct.toInt() == preset.toInt(),
                    onClick = { targetMarginPct = preset },
                  )
                }
              }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Text("Tax / VAT", style = MaterialTheme.typography.labelLarge)
                Text("${taxPct.toInt()}%", style = LedgerNumberSmall, color = scheme.onSurfaceVariant)
              }
              FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(0f, 5f, 10f, 16f, 20f).forEach { preset ->
                  PresetChip(
                    label = "${preset.toInt()}%",
                    selected = taxPct.toInt() == preset.toInt(),
                    onClick = { taxPct = preset },
                  )
                }
              }
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Text("Promotional Discount", style = MaterialTheme.typography.labelLarge)
                Text("${discountPct.toInt()}%", style = LedgerNumberSmall, color = scheme.onSurfaceVariant)
              }
              Slider(
                value = discountPct,
                onValueChange = { discountPct = it },
                valueRange = 0f..50f,
                colors = SliderDefaults.colors(thumbColor = scheme.primary, activeTrackColor = scheme.primary),
              )
            }
          }
        }
      }
    } else {
      // Bulk & Tiers Mode
      val baseSellValue = bulkSellPriceInput.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
      val effectiveUnitSell = baseSellValue * (1.0 - bulkDiscountPct / 100.0)
      val totalRevenue = effectiveUnitSell * bulkQuantity
      val totalCost = costValue * bulkQuantity
      val netProfit = totalRevenue - totalCost
      val bulkMarginPct = if (totalRevenue > 0.0) (netProfit / totalRevenue) * 100.0 else 0.0

      item {
        ShadcnCard(modifier = Modifier.fillMaxWidth()) {
          Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = "Bulk Order Total ($bulkQuantity units)",
                style = MaterialTheme.typography.labelLarge,
                color = scheme.onSurfaceVariant,
              )
              ShadcnBadge(
                text = "${String.format("%.1f", bulkMarginPct)}% Margin",
                containerColor = if (netProfit >= 0) semantic.inStockContainer else semantic.outOfStockContainer,
                contentColor = if (netProfit >= 0) semantic.inStock else semantic.outOfStock,
              )
            }

            Text(
              text = MoneyFormat.format((totalRevenue * 100.0).roundToLong(), currencySymbol),
              style = LedgerNumberLarge,
            )

            ShadcnSeparator()

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              CalcMetricColumn(
                label = "Unit Price",
                value = MoneyFormat.format((effectiveUnitSell * 100.0).roundToLong(), currencySymbol),
              )
              CalcMetricColumn(
                label = "Total Cost",
                value = MoneyFormat.format((totalCost * 100.0).roundToLong(), currencySymbol),
              )
              CalcMetricColumn(
                label = "Net Profit",
                value = MoneyFormat.format((netProfit * 100.0).roundToLong(), currencySymbol),
                valueColor = if (netProfit >= 0) semantic.profit else scheme.error,
              )
            }
          }
        }
      }

      item {
        ShadcnCard(modifier = Modifier.fillMaxWidth()) {
          Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
          ) {
            Text("Order Parameters", style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
              OutlinedTextField(
                value = costInput,
                onValueChange = { costInput = it.filter { ch -> ch.isDigit() || ch == '.' } },
                label = { Text("Unit Cost ($currencySymbol)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                shape = RoundedCornerShape(6.dp),
                modifier = Modifier.weight(1f),
              )
              OutlinedTextField(
                value = bulkSellPriceInput,
                onValueChange = { bulkSellPriceInput = it.filter { ch -> ch.isDigit() || ch == '.' } },
                label = { Text("Base Price ($currencySymbol)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                shape = RoundedCornerShape(6.dp),
                modifier = Modifier.weight(1f),
              )
            }

            Column {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Text("Quantity", style = MaterialTheme.typography.labelLarge)
                Text("$bulkQuantity units", style = LedgerNumberSmall, color = scheme.primary)
              }
              Slider(
                value = bulkQuantity.toFloat(),
                onValueChange = { bulkQuantity = it.toInt().coerceAtLeast(1) },
                valueRange = 1f..100f,
                colors = SliderDefaults.colors(thumbColor = scheme.primary, activeTrackColor = scheme.primary),
              )
            }

            Column {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Text("Bulk Discount", style = MaterialTheme.typography.labelLarge)
                Text("${bulkDiscountPct.toInt()}%", style = LedgerNumberSmall, color = scheme.onSurfaceVariant)
              }
              Slider(
                value = bulkDiscountPct,
                onValueChange = { bulkDiscountPct = it },
                valueRange = 0f..50f,
                colors = SliderDefaults.colors(thumbColor = scheme.primary, activeTrackColor = scheme.primary),
              )
            }
          }
        }
      }

      item {
        ShadcnCard(modifier = Modifier.fillMaxWidth()) {
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Quick Tier Comparison", style = MaterialTheme.typography.titleMedium)
            ShadcnSeparator()
            listOf(1, 5, 10, 25, 50).forEach { qty ->
              val tierDiscount = when {
                qty >= 50 -> 20.0
                qty >= 25 -> 15.0
                qty >= 10 -> 10.0
                qty >= 5 -> 5.0
                else -> 0.0
              }
              val tierUnit = baseSellValue * (1.0 - tierDiscount / 100.0)
              val tierProfit = (tierUnit - costValue) * qty
              Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text("${qty}x units (${tierDiscount.toInt()}% off)", style = MaterialTheme.typography.bodyMedium)
                Text(
                  text = "${MoneyFormat.format((tierUnit * 100.0).roundToLong(), currencySymbol)}/ea",
                  style = LedgerNumberSmall,
                  color = scheme.onSurfaceVariant,
                )
                Text(
                  text = MoneyFormat.format((tierProfit * 100.0).roundToLong(), currencySymbol),
                  style = LedgerNumberMedium,
                  color = if (tierProfit >= 0) semantic.profit else scheme.error,
                )
              }
            }
          }
        }
      }
    }
  }

  if (showItemPicker) {
    AlertDialog(
      onDismissRequest = { showItemPicker = false },
      title = { Text("Pick Item from Stock", style = MaterialTheme.typography.titleLarge) },
      text = {
        LazyColumn(
          modifier = Modifier.fillMaxWidth().height(320.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          items(allItems, key = { it.id }) { item ->
            ShadcnCard(
              onClick = {
                costInput = String.format("%.2f", item.costPriceCents / 100.0)
                bulkSellPriceInput = String.format("%.2f", item.sellingPriceCents / 100.0)
                showItemPicker = false
              },
            ) {
              Row(
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = item.name,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  Text(
                    text = "Cost: ${MoneyFormat.format(item.costPriceCents, currencySymbol)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                  )
                }
                Text(
                  text = MoneyFormat.format(item.sellingPriceCents, currencySymbol),
                  style = LedgerNumberSmall,
                )
              }
            }
          }
        }
      },
      confirmButton = {
        TextButton(onClick = { showItemPicker = false }) { Text("Close") }
      },
    )
  }
}

@Composable
private fun CalcMetricColumn(
  label: String,
  value: String,
  valueColor: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurface,
) {
  Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
    Text(text = label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Text(text = value, style = LedgerNumberMedium, color = valueColor)
  }
}

@Composable
private fun PresetChip(
  label: String,
  selected: Boolean,
  onClick: () -> Unit,
) {
  val scheme = MaterialTheme.colorScheme
  Surface(
    modifier = Modifier.clickable(onClick = onClick),
    shape = RoundedCornerShape(6.dp),
    color = if (selected) scheme.primary else scheme.surfaceVariant,
    contentColor = if (selected) scheme.onPrimary else scheme.onSurfaceVariant,
    border = if (selected) null else BorderStroke(1.dp, scheme.outlineVariant),
  ) {
    Text(
      text = label,
      modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
      style = MaterialTheme.typography.labelMedium,
      fontWeight = FontWeight.SemiBold,
    )
  }
}
