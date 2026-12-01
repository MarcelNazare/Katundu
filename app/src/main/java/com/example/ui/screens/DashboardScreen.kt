package com.example.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddShoppingCart
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.PointOfSale
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.InventoryItemEntity
import com.example.domain.model.AppSettings
import com.example.domain.model.MoneyFormat
import com.example.domain.model.ProfitSnapshot
import com.example.domain.model.SnapshotPeriod
import com.example.domain.model.StockStatus
import com.example.domain.model.TrendGranularity
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.RestockDialog
import com.example.ui.components.SalesProfitTrendChart
import com.example.ui.components.StockStatusBadge
import com.example.ui.theme.LedgerNumberLarge
import com.example.ui.theme.LedgerNumberMedium
import com.example.ui.theme.LedgerNumberSmall
import com.example.ui.theme.LocalSemanticColors

@Composable
fun DashboardScreen(
  snapshot: ProfitSnapshot,
  alertItems: List<InventoryItemEntity>,
  period: SnapshotPeriod,
  granularity: TrendGranularity,
  settings: AppSettings,
  onSelectPeriod: (SnapshotPeriod) -> Unit,
  onSelectGranularity: (TrendGranularity) -> Unit,
  onNavigateToInventory: () -> Unit,
  onNavigateToSell: () -> Unit,
  onRestockItem: (itemId: Long, qty: Int, unitCostCents: Long, updateRef: Boolean, note: String) -> Unit,
  modifier: Modifier = Modifier,
) {
  var restockTarget by remember { mutableStateOf<InventoryItemEntity?>(null) }
  val currency = settings.currency
  val scheme = MaterialTheme.colorScheme
  val semantic = LocalSemanticColors.current

  Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    LazyColumn(
      modifier = Modifier.fillMaxSize().widthIn(max = 720.dp),
      contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      // Period Filter Strip
      item {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = "Profit & Stock",
            style = MaterialTheme.typography.headlineMedium,
            color = scheme.onBackground,
          )
          Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            SnapshotPeriod.entries.forEach { p ->
              FilterChip(
                selected = period == p,
                onClick = { onSelectPeriod(p) },
                label = { Text(p.label) },
                modifier = Modifier.testTag("period_${p.name.lowercase()}"),
              )
            }
          }
        }
      }

      // Hero Profit Snapshot Card
      item {
        val heroBrush =
          Brush.linearGradient(
            colors = listOf(scheme.primary, scheme.primary.copy(alpha = 0.86f), Color(0xFF0A3A35))
          )
        Box(
          modifier =
            Modifier.fillMaxWidth()
              .clip(MaterialTheme.shapes.extraLarge)
              .background(heroBrush)
              .drawBehind {
                drawCircle(
                  color = Color.White.copy(alpha = 0.06f),
                  radius = size.height * 0.65f,
                  center = Offset(size.width * 0.92f, size.height * 0.15f),
                )
                drawCircle(
                  color = Color.White.copy(alpha = 0.04f),
                  radius = size.height * 0.45f,
                  center = Offset(size.width * 0.12f, size.height * 0.95f),
                )
              }
              .padding(20.dp)
        ) {
          Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = "GROSS PROFIT (${period.label.uppercase()})",
                style = MaterialTheme.typography.labelMedium,
                color = scheme.onPrimary.copy(alpha = 0.82f),
              )
              Surface(
                shape = RoundedCornerShape(10.dp),
                color = scheme.onPrimary.copy(alpha = 0.16f),
              ) {
                Text(
                  text = "Margin ${MoneyFormat.formatPercent(snapshot.marginPercent)}",
                  style = LedgerNumberSmall,
                  color = scheme.onPrimary,
                  modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                )
              }
            }

            Text(
              text = MoneyFormat.formatCents(snapshot.grossProfitCents, currency),
              style = MaterialTheme.typography.displaySmall,
              color = scheme.onPrimary,
              modifier = Modifier.testTag("snapshot_gross_profit"),
            )

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              HeroMetricBox(
                label = "Revenue",
                value = MoneyFormat.formatCents(snapshot.revenueCents, currency),
                modifier = Modifier.weight(1f),
              )
              HeroMetricBox(
                label = "Cost of Goods",
                value = MoneyFormat.formatCents(snapshot.cogsCents, currency),
                modifier = Modifier.weight(1f),
              )
              HeroMetricBox(
                label = "Sales",
                value = if (snapshot.voidedCount > 0) "${snapshot.salesCount} (${snapshot.voidedCount} void)" else "${snapshot.salesCount}",
                modifier = Modifier.weight(0.8f),
              )
            }

            if (settings.showTaxBreakdown && snapshot.revenueCents > 0L) {
              val taxInfo =
                MoneyFormat.calculateDisplayTax(
                  amountCents = snapshot.revenueCents,
                  taxRateBps = settings.taxRateBps,
                  inclusive = settings.taxInclusive,
                )
              Surface(
                shape = MaterialTheme.shapes.small,
                color = scheme.onPrimary.copy(alpha = 0.12f),
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                  horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                  Text(
                    text = "Est. Tax (${taxInfo.ratePercentLabel} ${if (taxInfo.isInclusive) "incl." else "excl."})",
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onPrimary.copy(alpha = 0.88f),
                  )
                  Text(
                    text = MoneyFormat.formatCents(taxInfo.taxCents, currency),
                    style = LedgerNumberSmall,
                    color = scheme.onPrimary,
                  )
                }
              }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
              Button(
                onClick = onNavigateToSell,
                colors =
                  ButtonDefaults.buttonColors(
                    containerColor = scheme.secondary,
                    contentColor = scheme.onSecondary,
                  ),
                modifier = Modifier.weight(1f).testTag("dashboard_record_sale_button"),
              ) {
                Icon(Icons.Rounded.PointOfSale, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Record Sale")
              }
              FilledTonalButton(
                onClick = onNavigateToInventory,
                colors =
                  ButtonDefaults.filledTonalButtonColors(
                    containerColor = scheme.onPrimary.copy(alpha = 0.18f),
                    contentColor = scheme.onPrimary,
                  ),
                modifier = Modifier.weight(1f).testTag("dashboard_manage_stock_button"),
              ) {
                Icon(Icons.Rounded.Inventory2, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Manage Stock")
              }
            }
          }
        }
      }

      // Inventory Valuation Card
      item {
        Card(
          modifier = Modifier.fillMaxWidth(),
          shape = MaterialTheme.shapes.large,
          colors = CardDefaults.cardColors(containerColor = scheme.surfaceContainerLowest),
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text("Inventory Valuation", style = MaterialTheme.typography.titleMedium)
              Text(
                text = "${snapshot.totalSkuCount} items · ${snapshot.totalInventoryUnits} units",
                style = LedgerNumberSmall,
                color = scheme.onSurfaceVariant,
              )
            }
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              ValuationTile(
                label = "At Cost",
                value = MoneyFormat.formatCents(snapshot.inventoryValueAtCostCents, currency),
                accent = scheme.onSurface,
                modifier = Modifier.weight(1f),
              )
              ValuationTile(
                label = "At Retail",
                value = MoneyFormat.formatCents(snapshot.inventoryValueAtRetailCents, currency),
                accent = scheme.primary,
                modifier = Modifier.weight(1f),
              )
            }
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = "Potential Margin in Stock",
                style = MaterialTheme.typography.bodyMedium,
                color = scheme.onSurfaceVariant,
              )
              Text(
                text = MoneyFormat.formatCents(snapshot.potentialProfitCents, currency, showPositiveSign = true),
                style = LedgerNumberMedium,
                color = semantic.profit,
              )
            }
          }
        }
      }

      // Sales & Profit Trend Chart Card
      item {
        Card(
          modifier = Modifier.fillMaxWidth(),
          shape = MaterialTheme.shapes.large,
          colors = CardDefaults.cardColors(containerColor = scheme.surfaceContainerLowest),
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Rounded.TrendingUp, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(20.dp))
                Text("Sales & Profit Trend", style = MaterialTheme.typography.titleMedium)
              }
              Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TrendGranularity.entries.forEach { g ->
                  FilterChip(
                    selected = granularity == g,
                    onClick = { onSelectGranularity(g) },
                    label = { Text(g.label) },
                  )
                }
              }
            }
            SalesProfitTrendChart(
              buckets = snapshot.trendBuckets,
              currency = currency,
            )
          }
        }
      }

      // Empty inventory callout or Low-stock alerts
      if (snapshot.totalSkuCount == 0) {
        item {
          EmptyStateCard(
            icon = Icons.Rounded.AddShoppingCart,
            title = "Your stock ledger is empty",
            subtitle = "Add your first item in Stock to track quantities, restocks, sales, and margins locally.",
            actionLabel = "Go to Stock",
            onAction = onNavigateToInventory,
            actionTestTag = "empty_dashboard_stock_button",
          )
        }
      } else {
        item {
          Row(
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              Icon(
                Icons.Rounded.WarningAmber,
                contentDescription = null,
                tint = if (alertItems.isEmpty()) semantic.inStock else semantic.lowStock,
                modifier = Modifier.size(20.dp),
              )
              Text("Stock Alerts", style = MaterialTheme.typography.titleMedium)
            }
            Text(
              text = "${snapshot.lowStockCount} low · ${snapshot.outOfStockCount} out",
              style = LedgerNumberSmall,
              color = scheme.onSurfaceVariant,
            )
          }
        }

        if (alertItems.isEmpty()) {
          item {
            Card(
              modifier = Modifier.fillMaxWidth(),
              shape = MaterialTheme.shapes.medium,
              colors = CardDefaults.cardColors(containerColor = semantic.inStockContainer.copy(alpha = 0.55f)),
            ) {
              Text(
                text = "All ${snapshot.totalSkuCount} items are well stocked above their reorder levels.",
                style = MaterialTheme.typography.bodyMedium,
                color = semantic.inStock,
                modifier = Modifier.padding(16.dp),
              )
            }
          }
        } else {
          items(alertItems, key = { it.id }) { item ->
            val status = StockStatus.fromCounts(item.quantity, item.reorderLevel)
            Card(
              modifier = Modifier.fillMaxWidth(),
              shape = MaterialTheme.shapes.medium,
              colors = CardDefaults.cardColors(containerColor = scheme.surfaceContainerLowest),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth().padding(14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                  Text(item.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                  Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    StockStatusBadge(status)
                    Text(
                      text = "${item.quantity} left (min ${item.reorderLevel})",
                      style = LedgerNumberSmall,
                      color = scheme.onSurfaceVariant,
                    )
                  }
                }
                FilledTonalButton(
                  onClick = { restockTarget = item },
                  modifier = Modifier.testTag("alert_restock_${item.id}"),
                ) {
                  Icon(Icons.Rounded.LocalShipping, contentDescription = null, modifier = Modifier.size(16.dp))
                  Spacer(Modifier.width(6.dp))
                  Text("Restock")
                }
              }
            }
          }
        }
      }

      item { Spacer(Modifier.height(12.dp)) }
    }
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
}

@Composable
private fun HeroMetricBox(
  label: String,
  value: String,
  modifier: Modifier = Modifier,
) {
  Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
    Text(
      text = label,
      style = MaterialTheme.typography.labelMedium,
      color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.78f),
    )
    Text(
      text = value,
      style = LedgerNumberMedium,
      color = MaterialTheme.colorScheme.onPrimary,
      maxLines = 1,
    )
  }
}

@Composable
private fun ValuationTile(
  label: String,
  value: String,
  accent: Color,
  modifier: Modifier = Modifier,
) {
  Surface(
    modifier = modifier,
    shape = MaterialTheme.shapes.medium,
    color = MaterialTheme.colorScheme.surfaceContainerLow,
  ) {
    Column(
      modifier = Modifier.padding(12.dp),
      verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
      Text(value, style = LedgerNumberLarge, color = accent, maxLines = 1)
    }
  }
}
