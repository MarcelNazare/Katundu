package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.example.data.local.SaleWithLineItems
import com.example.data.local.StockMovementEntity
import com.example.domain.model.AppSettings
import com.example.domain.model.CurrencyOption
import com.example.domain.model.MoneyFormat
import com.example.domain.model.MovementReason
import com.example.domain.model.PaymentMethod
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.MovementReasonBadge
import com.example.ui.components.icon
import com.example.ui.theme.LedgerNumberMedium
import com.example.ui.theme.LedgerNumberSmall
import com.example.ui.theme.LocalSemanticColors

@Composable
fun HistoryScreen(
  sales: List<SaleWithLineItems>,
  movements: List<StockMovementEntity>,
  movementReasonFilter: MovementReason?,
  settings: AppSettings,
  onMovementReasonFilterSelect: (MovementReason?) -> Unit,
  onVoidSale: (Long) -> Unit,
  modifier: Modifier = Modifier,
) {
  var selectedTab by remember { mutableIntStateOf(0) } // 0 = Sales, 1 = Movements
  var voidTarget by remember { mutableStateOf<SaleWithLineItems?>(null) }

  val scheme = MaterialTheme.colorScheme
  val currency = settings.currency

  Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    Column(modifier = Modifier.fillMaxSize().widthIn(max = 720.dp)) {
      SingleChoiceSegmentedButtonRow(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)
      ) {
        SegmentedButton(
          selected = selectedTab == 0,
          onClick = { selectedTab = 0 },
          shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
          modifier = Modifier.testTag("history_tab_sales"),
        ) {
          Text("Sales (${sales.size})")
        }
        SegmentedButton(
          selected = selectedTab == 1,
          onClick = { selectedTab = 1 },
          shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
          modifier = Modifier.testTag("history_tab_movements"),
        ) {
          Text("Movements (${movements.size})")
        }
      }

      if (selectedTab == 0) {
        if (sales.isEmpty()) {
          Box(modifier = Modifier.fillMaxSize().padding(16.dp)) {
            EmptyStateCard(
              icon = Icons.Rounded.ReceiptLong,
              title = "No sales recorded yet",
              subtitle = "Completed sales appear here with locked unit cost, profit margin, and one-tap void/refund support.",
            )
          }
        } else {
          LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            items(sales, key = { it.sale.id }) { saleWithLines ->
              SaleHistoryCard(
                saleWithLines = saleWithLines,
                settings = settings,
                onRequestVoid = { voidTarget = saleWithLines },
              )
            }
            item { Spacer(Modifier.height(12.dp)) }
          }
        }
      } else {
        // Movements filter strip
        Row(
          modifier =
            Modifier.fillMaxWidth()
              .horizontalScroll(rememberScrollState())
              .padding(horizontal = 16.dp, vertical = 4.dp),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          FilterChip(
            selected = movementReasonFilter == null,
            onClick = { onMovementReasonFilterSelect(null) },
            label = { Text("All") },
          )
          MovementReason.entries.forEach { reason ->
            FilterChip(
              selected = movementReasonFilter == reason,
              onClick = {
                onMovementReasonFilterSelect(if (movementReasonFilter == reason) null else reason)
              },
              label = { Text(reason.label) },
            )
          }
        }

        if (movements.isEmpty()) {
          Box(modifier = Modifier.fillMaxSize().padding(16.dp)) {
            EmptyStateCard(
              icon = Icons.Rounded.History,
              title = "No stock movements",
              subtitle = "Every purchase, sale, adjustment, return, and damage entry is logged here automatically.",
            )
          }
        } else {
          LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            items(movements, key = { it.id }) { m ->
              MovementHistoryCard(movement = m, currency = currency)
            }
            item { Spacer(Modifier.height(12.dp)) }
          }
        }
      }
    }
  }

  voidTarget?.let { target ->
    AlertDialog(
      onDismissRequest = { voidTarget = null },
      title = { Text("Void & Refund ${target.sale.saleNumber}?") },
      text = {
        Text(
          "This marks the sale as voided, excludes it from revenue and profit totals, and restores ${target.lineItems.sumOf { it.quantity }} units back to inventory."
        )
      },
      confirmButton = {
        TextButton(
          colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
          modifier = Modifier.testTag("confirm_void_sale_button"),
          onClick = {
            onVoidSale(target.sale.id)
            voidTarget = null
          },
        ) {
          Text("Void & Restore Stock")
        }
      },
      dismissButton = {
        TextButton(onClick = { voidTarget = null }) { Text("Keep Sale") }
      },
    )
  }
}

@Composable
private fun SaleHistoryCard(
  saleWithLines: SaleWithLineItems,
  settings: AppSettings,
  onRequestVoid: () -> Unit,
) {
  var expanded by remember { mutableStateOf(false) }
  val sale = saleWithLines.sale
  val currency = settings.currency
  val scheme = MaterialTheme.colorScheme
  val semantic = LocalSemanticColors.current
  val method = PaymentMethod.fromCode(sale.paymentMethod)
  val profitCents = sale.totalCents - sale.totalCostCents
  val marginPct = MoneyFormat.calculateMarginPercent(sale.totalCents, sale.totalCostCents)

  Card(
    modifier =
      Modifier.fillMaxWidth()
        .clickable { expanded = !expanded }
        .testTag("sale_card_${sale.id}"),
    shape = MaterialTheme.shapes.large,
    colors =
      CardDefaults.cardColors(
        containerColor =
          if (sale.isVoided) scheme.surfaceContainerLow
          else scheme.surfaceContainerLowest
      ),
  ) {
    Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
              text = sale.saleNumber,
              style = LedgerNumberMedium,
              textDecoration = if (sale.isVoided) TextDecoration.LineThrough else TextDecoration.None,
            )
            Surface(
              shape = RoundedCornerShape(6.dp),
              color = if (sale.isVoided) semantic.outOfStockContainer else scheme.surfaceContainer,
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
              ) {
                if (!sale.isVoided) {
                  Icon(method.icon(), contentDescription = null, modifier = Modifier.size(12.dp))
                }
                Text(
                  text = if (sale.isVoided) "VOIDED" else method.label,
                  style = MaterialTheme.typography.labelSmall,
                  color = if (sale.isVoided) semantic.outOfStock else scheme.onSurfaceVariant,
                )
              }
            }
          }
          Text(
            text = MoneyFormat.formatTimestamp(sale.createdAt),
            style = MaterialTheme.typography.bodySmall,
            color = scheme.onSurfaceVariant,
          )
        }

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
          Column(horizontalAlignment = Alignment.End) {
            Text(
              text = MoneyFormat.formatCents(sale.totalCents, currency),
              style = LedgerNumberMedium,
              color = if (sale.isVoided) scheme.onSurfaceVariant else scheme.onSurface,
              textDecoration = if (sale.isVoided) TextDecoration.LineThrough else TextDecoration.None,
            )
            if (!sale.isVoided) {
              Text(
                text = "Profit ${MoneyFormat.formatCents(profitCents, currency, showPositiveSign = true)} (${MoneyFormat.formatPercent(marginPct)})",
                style = LedgerNumberSmall,
                color = if (profitCents >= 0) semantic.profit else scheme.error,
              )
            }
          }
          Icon(
            imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
            contentDescription = if (expanded) "Collapse sale details" else "Expand sale details",
            tint = scheme.onSurfaceVariant,
          )
        }
      }

      AnimatedVisibility(visible = expanded) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.7f))

          saleWithLines.lineItems.forEach { line ->
            val lineProfit = line.lineTotalCents - line.lineCostCents
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = "${line.quantity} × ${line.itemNameSnapshot}",
                  style = MaterialTheme.typography.bodyMedium,
                  fontWeight = FontWeight.Medium,
                )
                Text(
                  text = "@ ${MoneyFormat.formatCents(line.unitSellPriceCents, currency)} · Cost ${MoneyFormat.formatCents(line.unitCostCentsAtSale, currency)}",
                  style = LedgerNumberSmall,
                  color = scheme.onSurfaceVariant,
                )
              }
              Column(horizontalAlignment = Alignment.End) {
                Text(MoneyFormat.formatCents(line.lineTotalCents, currency), style = LedgerNumberSmall)
                Text(
                  text = MoneyFormat.formatCents(lineProfit, currency, showPositiveSign = true),
                  style = LedgerNumberSmall,
                  color = if (lineProfit >= 0) semantic.profit else scheme.error,
                )
              }
            }
          }

          if (sale.discountCents > 0L) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
              Text("Discount Applied", style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
              Text(
                text = MoneyFormat.formatCents(-sale.discountCents, currency),
                style = LedgerNumberSmall,
                color = scheme.secondary,
              )
            }
          }

          if (settings.showTaxBreakdown && !sale.isVoided) {
            val taxInfo = MoneyFormat.calculateDisplayTax(sale.totalCents, settings.taxRateBps, settings.taxInclusive)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
              Text(
                text = "Display Tax (${taxInfo.ratePercentLabel} ${if (taxInfo.isInclusive) "incl." else "excl."})",
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
              )
              Text(MoneyFormat.formatCents(taxInfo.taxCents, currency), style = LedgerNumberSmall)
            }
          }

          if (sale.note.isNotBlank()) {
            Text(
              text = "Note: ${sale.note}",
              style = MaterialTheme.typography.bodySmall,
              color = scheme.onSurfaceVariant,
            )
          }

          if (!sale.isVoided) {
            OutlinedButton(
              onClick = onRequestVoid,
              colors = ButtonDefaults.outlinedButtonColors(contentColor = scheme.error),
              modifier = Modifier.fillMaxWidth().testTag("void_sale_${sale.id}"),
            ) {
              Icon(Icons.Rounded.Replay, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(6.dp))
              Text("Void / Refund & Restore Stock")
            }
          } else if (sale.voidedAt != null) {
            Text(
              text = "Voided on ${MoneyFormat.formatTimestamp(sale.voidedAt)}",
              style = MaterialTheme.typography.labelSmall,
              color = semantic.outOfStock,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun MovementHistoryCard(
  movement: StockMovementEntity,
  currency: CurrencyOption,
) {
  val scheme = MaterialTheme.colorScheme
  val semantic = LocalSemanticColors.current
  val reason = MovementReason.fromCode(movement.reason)

  Card(
    modifier = Modifier.fillMaxWidth(),
    shape = MaterialTheme.shapes.medium,
    colors = CardDefaults.cardColors(containerColor = scheme.surfaceContainerLowest),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(12.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
          MovementReasonBadge(reason)
          Text(
            text = movement.itemNameSnapshot,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
          )
        }
        Text(
          text =
            buildString {
              append("${movement.quantityBefore} → ${movement.quantityAfter} units")
              if (movement.unitCostCents != null) {
                append(" · Cost ${MoneyFormat.formatCents(movement.unitCostCents, currency)}")
              }
            },
          style = LedgerNumberSmall,
          color = scheme.onSurfaceVariant,
        )
        if (movement.note.isNotBlank()) {
          Text(movement.note, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
        }
        Text(
          text = MoneyFormat.formatTimestamp(movement.createdAt),
          style = MaterialTheme.typography.labelSmall,
          color = scheme.outline,
        )
      }

      Text(
        text = if (movement.deltaQuantity >= 0) "+${movement.deltaQuantity}" else "${movement.deltaQuantity}",
        style = LedgerNumberMedium,
        color = if (movement.deltaQuantity >= 0) semantic.inStock else scheme.error,
        modifier = Modifier.padding(start = 8.dp),
      )
    }
  }
}
