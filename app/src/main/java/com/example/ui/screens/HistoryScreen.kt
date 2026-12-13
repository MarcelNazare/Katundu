package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import com.example.domain.model.DocumentKind
import com.example.domain.model.MoneyFormat
import com.example.domain.model.MovementReason
import com.example.domain.model.PaymentMethod
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.MovementReasonBadge
import com.example.ui.components.ShadcnBadge
import com.example.ui.components.ShadcnBadgeVariant
import com.example.ui.components.ShadcnCard
import com.example.ui.components.ShadcnFilterPill
import com.example.ui.components.ShadcnOutlineButton
import com.example.ui.components.ShadcnTabs
import com.example.ui.components.icon
import com.example.ui.theme.LedgerNumberMedium
import com.example.ui.theme.LedgerNumberSmall
import com.example.ui.theme.LocalSemanticColors

@Composable
fun HistoryScreen(
  sales: List<SaleWithLineItems>,
  movements: List<StockMovementEntity>,
  searchQuery: String,
  paymentFilter: PaymentMethod?,
  showVoided: Boolean,
  movementReasonFilter: MovementReason?,
  settings: AppSettings,
  onSearchQueryChange: (String) -> Unit,
  onPaymentFilterSelect: (PaymentMethod?) -> Unit,
  onShowVoidedChange: (Boolean) -> Unit,
  onMovementReasonFilterSelect: (MovementReason?) -> Unit,
  onVoidSale: (Long) -> Unit,
  onOpenDocument: (SaleWithLineItems, DocumentKind) -> Unit = { _, _ -> },
  modifier: Modifier = Modifier,
) {
  var selectedTab by remember { mutableIntStateOf(0) } // 0 = Sales, 1 = Movements
  var voidTarget by remember { mutableStateOf<SaleWithLineItems?>(null) }

  val scheme = MaterialTheme.colorScheme
  val currency = settings.currency

  Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    Column(modifier = Modifier.fillMaxSize().widthIn(max = 720.dp)) {
      Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        ShadcnTabs(
          options = listOf(0, 1),
          selected = selectedTab,
          onSelect = { selectedTab = it },
          labelOf = { if (it == 0) "Sales (${sales.size})" else "Movements (${movements.size})" },
          tagPrefix = "history_tab",
        )

        OutlinedTextField(
          value = searchQuery,
          onValueChange = onSearchQueryChange,
          placeholder = {
            Text(
              if (selectedTab == 0) "Search sale #, customer, item, SKU, or note…"
              else "Search item name or movement note…",
            )
          },
          leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
          trailingIcon = {
            if (searchQuery.isNotEmpty()) {
              IconButton(onClick = { onSearchQueryChange("") }) {
                Icon(Icons.Rounded.Close, contentDescription = "Clear search")
              }
            }
          },
          singleLine = true,
          shape = MaterialTheme.shapes.medium,
          modifier = Modifier.fillMaxWidth().testTag("history_search_input"),
        )
      }

      if (selectedTab == 0) {
        Row(
          modifier =
            Modifier.fillMaxWidth()
              .horizontalScroll(rememberScrollState())
              .padding(horizontal = 16.dp, vertical = 2.dp),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          ShadcnFilterPill(
            selected = paymentFilter == null,
            onClick = { onPaymentFilterSelect(null) },
            label = "All Methods",
            modifier = Modifier.testTag("history_payment_all"),
          )
          PaymentMethod.entries.forEach { method ->
            ShadcnFilterPill(
              selected = paymentFilter == method,
              onClick = {
                onPaymentFilterSelect(if (paymentFilter == method) null else method)
              },
              label = method.label,
              leadingIcon = { Icon(method.icon(), contentDescription = null, modifier = Modifier.size(13.dp)) },
              modifier = Modifier.testTag("history_payment_${method.code}"),
            )
          }
          ShadcnFilterPill(
            selected = showVoided,
            onClick = { onShowVoidedChange(!showVoided) },
            label = if (showVoided) "Showing Voided" else "Hiding Voided",
            modifier = Modifier.testTag("history_show_voided_pill"),
          )
        }

        if (sales.isEmpty()) {
          val hasFilters = searchQuery.isNotBlank() || paymentFilter != null || !showVoided
          Box(modifier = Modifier.fillMaxSize().padding(16.dp)) {
            EmptyStateCard(
              icon = Icons.AutoMirrored.Rounded.ReceiptLong,
              title = if (hasFilters) "No matching sales" else "No sales recorded yet",
              subtitle =
                if (hasFilters) "Try clearing your search or payment filters to see more recorded sales."
                else "Completed sales appear here with locked unit cost, profit margin, and one-tap void/refund support.",
              actionLabel = if (hasFilters) "Clear Filters" else null,
              onAction =
                if (hasFilters) {
                  {
                    onSearchQueryChange("")
                    onPaymentFilterSelect(null)
                    onShowVoidedChange(true)
                  }
                } else null,
              actionTestTag = "history_clear_sales_filters_button",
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
                onOpenDocument = { kind -> onOpenDocument(saleWithLines, kind) },
              )
            }
            item { Spacer(Modifier.height(12.dp)) }
          }
        }
      } else {
        Row(
          modifier =
            Modifier.fillMaxWidth()
              .horizontalScroll(rememberScrollState())
              .padding(horizontal = 16.dp, vertical = 2.dp),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          ShadcnFilterPill(
            selected = movementReasonFilter == null,
            onClick = { onMovementReasonFilterSelect(null) },
            label = "All",
          )
          MovementReason.entries.forEach { reason ->
            ShadcnFilterPill(
              selected = movementReasonFilter == reason,
              onClick = {
                onMovementReasonFilterSelect(if (movementReasonFilter == reason) null else reason)
              },
              label = reason.label,
            )
          }
        }

        if (movements.isEmpty()) {
          val hasFilters = searchQuery.isNotBlank() || movementReasonFilter != null
          Box(modifier = Modifier.fillMaxSize().padding(16.dp)) {
            EmptyStateCard(
              icon = Icons.Rounded.History,
              title = if (hasFilters) "No matching movements" else "No stock movements",
              subtitle =
                if (hasFilters) "Try clearing your search or movement reason filter."
                else "Every purchase, sale, adjustment, return, and damage entry is logged here automatically.",
              actionLabel = if (hasFilters) "Clear Filters" else null,
              onAction =
                if (hasFilters) {
                  {
                    onSearchQueryChange("")
                    onMovementReasonFilterSelect(null)
                  }
                } else null,
              actionTestTag = "history_clear_movements_filters_button",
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
      shape = RoundedCornerShape(10.dp),
      containerColor = scheme.surfaceContainerLowest,
      title = { Text("Void & Refund ${target.sale.saleNumber}?", style = MaterialTheme.typography.titleLarge) },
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
  onOpenDocument: (DocumentKind) -> Unit,
) {
  var expanded by remember { mutableStateOf(false) }
  val sale = saleWithLines.sale
  val currency = settings.currency
  val scheme = MaterialTheme.colorScheme
  val semantic = LocalSemanticColors.current
  val method = PaymentMethod.fromCode(sale.paymentMethod)
  val profitCents = sale.totalCents - sale.totalCostCents
  val marginPct = MoneyFormat.calculateMarginPercent(sale.totalCents, sale.totalCostCents)

  ShadcnCard(
    modifier = Modifier.testTag("sale_card_${sale.id}"),
    containerColor = if (sale.isVoided) semantic.mutedSurface else scheme.surfaceContainerLowest,
    contentPadding = 14.dp,
    onClick = { expanded = !expanded },
  ) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
              text = sale.saleNumber,
              style = LedgerNumberMedium,
              textDecoration = if (sale.isVoided) TextDecoration.LineThrough else TextDecoration.None,
            )
            ShadcnBadge(
              text = if (sale.isVoided) "VOIDED" else method.label,
              variant = if (sale.isVoided) ShadcnBadgeVariant.DESTRUCTIVE else ShadcnBadgeVariant.SECONDARY,
              leadingIcon =
                if (!sale.isVoided) {
                  { Icon(method.icon(), contentDescription = null, modifier = Modifier.size(11.dp)) }
                } else null,
            )
          }
          Text(
            text =
              if (sale.customerName.isNotBlank()) "${MoneyFormat.formatTimestamp(sale.createdAt)} · ${sale.customerName}"
              else MoneyFormat.formatTimestamp(sale.createdAt),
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
          HorizontalDivider(color = semantic.cardBorder)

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
                color = semantic.lowStock,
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

          if (sale.customerName.isNotBlank() || sale.customerContact.isNotBlank()) {
            val customerLabel = listOf(sale.customerName, sale.customerContact).filter { it.isNotBlank() }.joinToString(" · ")
            Text(
              text = "Customer: $customerLabel",
              style = MaterialTheme.typography.bodySmall,
              color = scheme.onSurfaceVariant,
            )
          }

          val tendered = sale.cashTenderedCents
          if (tendered != null && method == PaymentMethod.CASH && !sale.isVoided) {
            val change = tendered - sale.totalCents
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
              Text("Cash Tendered", style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
              Text(
                text =
                  if (change >= 0L) "${MoneyFormat.formatCents(tendered, currency)} (Change ${MoneyFormat.formatCents(change, currency)})"
                  else MoneyFormat.formatCents(tendered, currency),
                style = LedgerNumberSmall,
              )
            }
          }

          if (sale.note.isNotBlank()) {
            Text(
              text = "Note: ${sale.note}",
              style = MaterialTheme.typography.bodySmall,
              color = scheme.onSurfaceVariant,
            )
          }

          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ShadcnOutlineButton(
              onClick = { onOpenDocument(DocumentKind.RECEIPT) },
              contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
              modifier = Modifier.weight(1f).testTag("open_receipt_${sale.id}"),
            ) {
              Icon(Icons.AutoMirrored.Rounded.ReceiptLong, contentDescription = null, modifier = Modifier.size(15.dp))
              Spacer(Modifier.width(6.dp))
              Text("Digital Receipt")
            }
            ShadcnOutlineButton(
              onClick = { onOpenDocument(DocumentKind.INVOICE) },
              contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
              modifier = Modifier.weight(1f).testTag("open_invoice_${sale.id}"),
            ) {
              Icon(Icons.Rounded.Description, contentDescription = null, modifier = Modifier.size(15.dp))
              Spacer(Modifier.width(6.dp))
              Text("Digital Invoice")
            }
          }

          if (!sale.isVoided) {
            ShadcnOutlineButton(
              onClick = onRequestVoid,
              isDestructive = true,
              modifier = Modifier.fillMaxWidth().testTag("void_sale_${sale.id}"),
            ) {
              Icon(Icons.Rounded.Replay, contentDescription = null, modifier = Modifier.size(15.dp))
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

  ShadcnCard(contentPadding = 12.dp) {
    Row(
      modifier = Modifier.fillMaxWidth(),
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
