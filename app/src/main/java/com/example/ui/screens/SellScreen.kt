package com.example.ui.screens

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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.PointOfSale
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.InventoryItemEntity
import com.example.domain.model.AppSettings
import com.example.domain.model.CartLine
import com.example.domain.model.DocumentKind
import com.example.domain.model.MoneyFormat
import com.example.domain.model.PaymentMethod
import com.example.domain.model.StockStatus
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ShadcnCard
import com.example.ui.components.ShadcnFilterPill
import com.example.ui.components.ShadcnOutlineButton
import com.example.ui.components.ShadcnPrimaryButton
import com.example.ui.components.ShadcnTabs
import com.example.ui.components.StockStatusBadge
import com.example.ui.components.icon
import com.example.ui.theme.LedgerNumberLarge
import com.example.ui.theme.LedgerNumberMedium
import com.example.ui.theme.LedgerNumberSmall
import com.example.ui.theme.LocalSemanticColors
import com.example.ui.viewmodel.SellUiState
import kotlin.math.ceil

@Composable
fun SellScreen(
  allItems: List<InventoryItemEntity>,
  sellState: SellUiState,
  settings: AppSettings,
  onSearchChange: (String) -> Unit,
  onAddItem: (InventoryItemEntity) -> Unit,
  onIncrementLine: (Long) -> Unit,
  onDecrementLine: (Long) -> Unit,
  onSetLineQuantity: (Long, Int) -> Unit,
  onClearCart: () -> Unit,
  onDiscountChange: (String) -> Unit,
  onCashTenderedChange: (String) -> Unit,
  onPaymentMethodSelect: (PaymentMethod) -> Unit,
  onNoteChange: (String) -> Unit,
  onCustomerNameChange: (String) -> Unit = {},
  onCustomerContactChange: (String) -> Unit = {},
  onDocumentKindSelect: (DocumentKind) -> Unit = {},
  onCompleteSale: () -> Unit,
  onNavigateToInventory: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var editQtyTarget by remember { mutableStateOf<CartLine?>(null) }

  val scheme = MaterialTheme.colorScheme
  val semantic = LocalSemanticColors.current
  val currency = settings.currency

  val q = sellState.searchQuery.trim().lowercase()
  val filteredItems =
    allItems.filter { item ->
      q.isEmpty() ||
        item.name.lowercase().contains(q) ||
        item.sku.lowercase().contains(q) ||
        item.category.lowercase().contains(q)
    }

  val cartQtyById = sellState.cartLines.associate { it.itemId to it.quantity }

  Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    if (allItems.isEmpty()) {
      Box(modifier = Modifier.fillMaxSize().widthIn(max = 720.dp).padding(16.dp)) {
        EmptyStateCard(
          icon = Icons.Rounded.PointOfSale,
          title = "Add stock before recording sales",
          subtitle = "Once you add items to Stock, you can pick them here to record sales and track exact margins.",
          actionLabel = "Go to Stock",
          onAction = onNavigateToInventory,
          actionTestTag = "sell_empty_inventory_button",
        )
      }
    } else {
      LazyColumn(
        modifier = Modifier.fillMaxSize().widthIn(max = 720.dp),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        item {
          ShadcnCard(containerColor = scheme.surfaceContainerLowest) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(
                  text = "Current Sale (${sellState.totalUnitsInCart} units)",
                  style = MaterialTheme.typography.titleLarge,
                )
                if (sellState.cartLines.isNotEmpty()) {
                  TextButton(onClick = onClearCart) {
                    Icon(Icons.Rounded.DeleteSweep, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Clear")
                  }
                }
              }

              if (sellState.cartLines.isEmpty()) {
                Surface(
                  shape = RoundedCornerShape(8.dp),
                  color = semantic.mutedSurface,
                  border = BorderStroke(1.dp, semantic.cardBorder),
                ) {
                  Text(
                    text = "Tap + Add on any available item below to build a sale.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = scheme.onSurfaceVariant,
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                  )
                }
              } else {
                sellState.cartLines.forEach { line ->
                  Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                      Text(line.itemName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                      Text(
                        text = "${MoneyFormat.formatCents(line.unitSellPriceCents, currency)} × ${line.quantity} · Stock: ${line.availableQuantity}",
                        style = LedgerNumberSmall,
                        color = scheme.onSurfaceVariant,
                      )
                      Text(
                        text = "Locked cost ${MoneyFormat.formatCents(line.unitCostCents, currency)} · Profit ${MoneyFormat.formatCents(line.lineProfitCents, currency, showPositiveSign = true)}",
                        style = LedgerNumberSmall,
                        color = semantic.profit,
                      )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                      Surface(
                        onClick = { onDecrementLine(line.itemId) },
                        shape = RoundedCornerShape(6.dp),
                        color = semantic.mutedSurface,
                        border = BorderStroke(1.dp, semantic.cardBorder),
                        modifier = Modifier.size(42.dp).testTag("cart_minus_${line.itemId}"),
                      ) {
                        Box(contentAlignment = Alignment.Center) {
                          Icon(Icons.Rounded.Remove, contentDescription = "Decrease ${line.itemName}", modifier = Modifier.size(16.dp))
                        }
                      }
                      Surface(
                        onClick = { editQtyTarget = line },
                        shape = RoundedCornerShape(6.dp),
                        color = scheme.surfaceContainerLowest,
                        border = BorderStroke(1.dp, semantic.cardBorder),
                        modifier = Modifier.testTag("cart_qty_pill_${line.itemId}"),
                      ) {
                        Text(
                          text = "${line.quantity}",
                          style = LedgerNumberMedium,
                          modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                        )
                      }
                      Surface(
                        onClick = { onIncrementLine(line.itemId) },
                        enabled = line.quantity < line.availableQuantity,
                        shape = RoundedCornerShape(6.dp),
                        color = if (line.quantity < line.availableQuantity) scheme.primary else semantic.mutedSurface,
                        modifier = Modifier.size(42.dp).testTag("cart_plus_${line.itemId}"),
                      ) {
                        Box(contentAlignment = Alignment.Center) {
                          Icon(
                            Icons.Rounded.Add,
                            contentDescription = "Increase ${line.itemName}",
                            tint = if (line.quantity < line.availableQuantity) scheme.onPrimary else scheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp),
                          )
                        }
                      }
                    }
                  }
                  HorizontalDivider(color = semantic.cardBorder)
                }

                Text("Payment Method", style = MaterialTheme.typography.labelLarge)
                Row(
                  modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                  PaymentMethod.entries.forEach { method ->
                    ShadcnFilterPill(
                      selected = sellState.paymentMethod == method,
                      onClick = { onPaymentMethodSelect(method) },
                      leadingIcon = { Icon(method.icon(), contentDescription = null, modifier = Modifier.size(14.dp)) },
                      label = method.label,
                      modifier = Modifier.testTag("payment_${method.code}"),
                    )
                  }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                  OutlinedTextField(
                    value = sellState.discountInput,
                    onValueChange = onDiscountChange,
                    label = { Text("Discount (${currency.symbol})") },
                    placeholder = { Text("0.00") },
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f).testTag("sale_discount_input"),
                  )
                  OutlinedTextField(
                    value = sellState.note,
                    onValueChange = onNoteChange,
                    label = { Text("Note (optional)") },
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.weight(1.2f).testTag("sale_note_input"),
                  )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                  OutlinedTextField(
                    value = sellState.customerName,
                    onValueChange = onCustomerNameChange,
                    label = { Text("Customer (optional)") },
                    placeholder = { Text("Walk-in / Client") },
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.weight(1f).testTag("sale_customer_name_input"),
                  )
                  OutlinedTextField(
                    value = sellState.customerContact,
                    onValueChange = onCustomerContactChange,
                    label = { Text("Phone / Email") },
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.weight(1f).testTag("sale_customer_contact_input"),
                  )
                }

                Text("Document to Issue", style = MaterialTheme.typography.labelLarge)
                ShadcnTabs(
                  options = DocumentKind.entries,
                  selected = sellState.documentKind,
                  onSelect = onDocumentKindSelect,
                  labelOf = { "Digital ${it.label}" },
                  tagPrefix = "sell_doc_kind",
                )

                // Cash Tendered & Change Due Calculator
                if (sellState.paymentMethod == PaymentMethod.CASH) {
                  Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = semantic.mutedSurface,
                    border = BorderStroke(1.dp, semantic.cardBorder),
                  ) {
                    Column(
                      modifier = Modifier.fillMaxWidth().padding(12.dp),
                      verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                      Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                      ) {
                        Text("Cash Tendered", style = MaterialTheme.typography.labelLarge)
                        sellState.changeDueCents?.let { change ->
                          Text(
                            text =
                              if (change >= 0L) "Change ${MoneyFormat.formatCents(change, currency)}"
                              else "Short ${MoneyFormat.formatCents(-change, currency)}",
                            style = LedgerNumberMedium,
                            color = if (change >= 0L) semantic.profit else scheme.error,
                            modifier = Modifier.testTag("cash_change_due"),
                          )
                        }
                      }

                      OutlinedTextField(
                        value = sellState.cashTenderedInput,
                        onValueChange = onCashTenderedChange,
                        placeholder = { Text("Enter amount received (${currency.symbol})") },
                        singleLine = true,
                        shape = MaterialTheme.shapes.medium,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth().testTag("cash_tendered_input"),
                      )

                      // Quick tendered chips
                      val totalMajor = (sellState.totalCents / 100.0)
                      val next10 = (ceil(totalMajor / 10.0) * 10.0).toLong().coerceAtLeast(10L) * 100L
                      val next50 = (ceil(totalMajor / 50.0) * 50.0).toLong().coerceAtLeast(50L) * 100L
                      val next100 = (ceil(totalMajor / 100.0) * 100.0).toLong().coerceAtLeast(100L) * 100L
                      val quickAmounts = listOf(sellState.totalCents, next10, next50, next100).distinct()

                      Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                      ) {
                        quickAmounts.forEach { amt ->
                          val label = if (amt == sellState.totalCents) "Exact" else MoneyFormat.formatCents(amt, currency)
                          ShadcnFilterPill(
                            selected = sellState.parsedCashTenderedCents == amt,
                            label = label,
                            onClick = { onCashTenderedChange(MoneyFormat.formatCentsPlain(amt)) },
                          )
                        }
                      }
                    }
                  }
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
                    SummaryRow("Subtotal", MoneyFormat.formatCents(sellState.subtotalCents, currency))
                    if (sellState.parsedDiscountCents > 0L) {
                      SummaryRow(
                        "Discount",
                        MoneyFormat.formatCents(-sellState.parsedDiscountCents, currency),
                        valueColor = semantic.lowStock,
                      )
                    }
                    if (settings.showTaxBreakdown) {
                      val taxInfo =
                        MoneyFormat.calculateDisplayTax(
                          amountCents = sellState.totalCents,
                          taxRateBps = settings.taxRateBps,
                          inclusive = settings.taxInclusive,
                        )
                      SummaryRow(
                        label = "Display Tax (${taxInfo.ratePercentLabel} ${if (taxInfo.isInclusive) "incl." else "excl."})",
                        value = MoneyFormat.formatCents(taxInfo.taxCents, currency),
                      )
                    }
                    HorizontalDivider(color = semantic.cardBorder)
                    Row(
                      modifier = Modifier.fillMaxWidth(),
                      horizontalArrangement = Arrangement.SpaceBetween,
                      verticalAlignment = Alignment.CenterVertically,
                    ) {
                      Text("Total", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                      Text(
                        text = MoneyFormat.formatCents(sellState.totalCents, currency),
                        style = LedgerNumberLarge,
                        color = scheme.onSurface,
                      )
                    }
                    Row(
                      modifier = Modifier.fillMaxWidth(),
                      horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                      Text(
                        text = "Est. Profit (${MoneyFormat.formatPercent(sellState.estimatedMarginPercent)})",
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                      )
                      Text(
                        text = MoneyFormat.formatCents(sellState.estimatedProfitCents, currency, showPositiveSign = true),
                        style = LedgerNumberSmall,
                        color = if (sellState.estimatedProfitCents >= 0) semantic.profit else scheme.error,
                      )
                    }
                  }
                }

                ShadcnPrimaryButton(
                  onClick = onCompleteSale,
                  enabled = !sellState.isSubmitting && sellState.cartLines.isNotEmpty(),
                  modifier = Modifier.fillMaxWidth().height(48.dp).testTag("complete_sale_button"),
                ) {
                  Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                  Spacer(Modifier.width(8.dp))
                  Text("Complete Sale & ${sellState.documentKind.label} · ${MoneyFormat.formatCents(sellState.totalCents, currency)}")
                }
              }
            }
          }
        }

        item {
          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Pick Items to Sell", style = MaterialTheme.typography.titleMedium)
            OutlinedTextField(
              value = sellState.searchQuery,
              onValueChange = onSearchChange,
              placeholder = { Text("Search items by name or SKU") },
              leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
              trailingIcon = {
                if (sellState.searchQuery.isNotEmpty()) {
                  IconButton(onClick = { onSearchChange("") }) {
                    Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                  }
                }
              },
              singleLine = true,
              shape = MaterialTheme.shapes.medium,
              modifier = Modifier.fillMaxWidth().testTag("sell_search_input"),
            )
          }
        }

        items(filteredItems, key = { it.id }) { item ->
          val inCart = cartQtyById[item.id] ?: 0
          val remaining = (item.quantity - inCart).coerceAtLeast(0)
          val status = StockStatus.fromCounts(item.quantity, item.reorderLevel)

          ShadcnCard(contentPadding = 12.dp) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(item.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Row(
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  StockStatusBadge(status)
                  Text(
                    text =
                      if (inCart > 0) "${item.quantity} in stock ($inCart in cart)"
                      else "${item.quantity} available",
                    style = LedgerNumberSmall,
                    color = scheme.onSurfaceVariant,
                  )
                }
                Text(
                  text = MoneyFormat.formatCents(item.sellPriceCents, currency),
                  style = LedgerNumberMedium,
                  color = scheme.onSurface,
                )
              }

              ShadcnOutlineButton(
                onClick = { onAddItem(item) },
                enabled = remaining > 0,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                modifier = Modifier.testTag("pick_item_${item.id}"),
              ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(4.dp))
                Text(if (item.quantity <= 0) "Out" else if (remaining == 0) "Max" else "Add")
              }
            }
          }
        }

        item { Spacer(Modifier.height(16.dp)) }
      }
    }
  }

  editQtyTarget?.let { line ->
    var qtyText by remember(line) { mutableStateOf(line.quantity.toString()) }
    AlertDialog(
      onDismissRequest = { editQtyTarget = null },
      shape = RoundedCornerShape(10.dp),
      containerColor = scheme.surfaceContainerLowest,
      title = { Text("Set Quantity", style = MaterialTheme.typography.titleLarge) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            text = "${line.itemName} (available: ${line.availableQuantity})",
            style = MaterialTheme.typography.bodyMedium,
            color = scheme.onSurfaceVariant,
          )
          OutlinedTextField(
            value = qtyText,
            onValueChange = { if (it.all(Char::isDigit)) qtyText = it },
            label = { Text("Quantity") },
            singleLine = true,
            shape = MaterialTheme.shapes.medium,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.fillMaxWidth().testTag("cart_exact_qty_input"),
          )
        }
      },
      confirmButton = {
        ShadcnPrimaryButton(
          onClick = {
            val parsed = qtyText.toIntOrNull() ?: 0
            onSetLineQuantity(line.itemId, parsed)
            editQtyTarget = null
          },
        ) {
          Text("Update")
        }
      },
      dismissButton = {
        TextButton(onClick = { editQtyTarget = null }) { Text("Cancel") }
      },
    )
  }
}

@Composable
private fun SummaryRow(
  label: String,
  value: String,
  valueColor: Color = MaterialTheme.colorScheme.onSurface,
) {
  Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
    Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Text(value, style = LedgerNumberMedium, color = valueColor)
  }
}
