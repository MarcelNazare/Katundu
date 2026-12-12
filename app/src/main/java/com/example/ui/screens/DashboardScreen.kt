package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.PointOfSale
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.ButtonDefaults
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
import com.example.ui.components.ShadcnBadge
import com.example.ui.components.ShadcnBadgeVariant
import com.example.ui.components.ShadcnCard
import com.example.ui.components.ShadcnOutlineButton
import com.example.ui.components.ShadcnPrimaryButton
import com.example.ui.components.ShadcnTabs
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
  onNavigateToPricing: () -> Unit,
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
      contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      // Header + Period Segmented Tabs
      item {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
              Text("Overview", style = MaterialTheme.typography.headlineMedium)
              Text(
                text = "Local inventory valuation & realized margin",
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
              )
            }
            ShadcnOutlineButton(
              onClick = onNavigateToPricing,
              contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
              modifier = Modifier.testTag("dashboard_pricing_button"),
            ) {
              Icon(Icons.Rounded.Calculate, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(6.dp))
              Text("Pricing")
            }
          }

          ShadcnTabs(
            options = SnapshotPeriod.entries,
            selected = period,
            onSelect = onSelectPeriod,
            labelOf = { it.label },
            tagPrefix = "period",
          )
        }
      }

      // Shadcn Hero Profit Card
      item {
        ShadcnCard(containerColor = scheme.surfaceContainerLowest) {
          Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = "GROSS PROFIT (${period.label.uppercase()})",
                style = MaterialTheme.typography.labelMedium,
                color = scheme.onSurfaceVariant,
              )
              ShadcnBadge(
                text = "Margin ${MoneyFormat.formatPercent(snapshot.marginPercent)}",
                variant =
                  if (snapshot.grossProfitCents > 0L) ShadcnBadgeVariant.SUCCESS
                  else ShadcnBadgeVariant.SECONDARY,
              )
            }

            Text(
              text = MoneyFormat.formatCents(snapshot.grossProfitCents, currency),
              style = MaterialTheme.typography.displaySmall,
              color = if (snapshot.grossProfitCents >= 0L) scheme.onSurface else scheme.error,
              modifier = Modifier.testTag("snapshot_gross_profit"),
            )

            Surface(
              shape = RoundedCornerShape(8.dp),
              color = semantic.mutedSurface,
              border = BorderStroke(1.dp, semantic.cardBorder),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                HeroMetricBox(
                  label = "Revenue",
                  value = MoneyFormat.formatCents(snapshot.revenueCents, currency),
                  modifier = Modifier.weight(1f),
                )
                HeroMetricBox(
                  label = "COGS",
                  value = MoneyFormat.formatCents(snapshot.cogsCents, currency),
                  modifier = Modifier.weight(1f),
                )
                HeroMetricBox(
                  label = "Sales",
                  value = if (snapshot.voidedCount > 0) "${snapshot.salesCount} (${snapshot.voidedCount}v)" else "${snapshot.salesCount}",
                  modifier = Modifier.weight(0.65f),
                )
              }
            }

            if (settings.showTaxBreakdown && snapshot.revenueCents > 0L) {
              val taxInfo =
                MoneyFormat.calculateDisplayTax(
                  amountCents = snapshot.revenueCents,
                  taxRateBps = settings.taxRateBps,
                  inclusive = settings.taxInclusive,
                )
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Text(
                  text = "Est. Tax (${taxInfo.ratePercentLabel} ${if (taxInfo.isInclusive) "incl." else "excl."})",
                  style = MaterialTheme.typography.bodySmall,
                  color = scheme.onSurfaceVariant,
                )
                Text(
                  text = MoneyFormat.formatCents(taxInfo.taxCents, currency),
                  style = LedgerNumberSmall,
                  color = scheme.onSurface,
                )
              }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              ShadcnPrimaryButton(
                onClick = onNavigateToSell,
                modifier = Modifier.weight(1f).testTag("dashboard_record_sale_button"),
              ) {
                Icon(Icons.Rounded.PointOfSale, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Record Sale")
              }
              ShadcnOutlineButton(
                onClick = onNavigateToInventory,
                modifier = Modifier.weight(1f).testTag("dashboard_manage_stock_button"),
              ) {
                Icon(Icons.Rounded.Inventory2, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Manage Stock")
              }
            }
          }
        }
      }

      // Inventory Valuation Card
      item {
        ShadcnCard(containerColor = scheme.surfaceContainerLowest) {
          Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text("Inventory Valuation", style = MaterialTheme.typography.titleMedium)
              ShadcnBadge(
                text = "${snapshot.totalSkuCount} SKUs · ${snapshot.totalInventoryUnits} units",
                variant = ShadcnBadgeVariant.OUTLINE,
              )
            }
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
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
                accent = scheme.onSurface,
                modifier = Modifier.weight(1f),
              )
            }
            HorizontalDivider(color = semantic.cardBorder)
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
        ShadcnCard(containerColor = scheme.surfaceContainerLowest) {
          Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Rounded.TrendingUp, contentDescription = null, tint = scheme.onSurface, modifier = Modifier.size(18.dp))
                Text("Sales & Profit Trend", style = MaterialTheme.typography.titleMedium)
              }
              Box(modifier = Modifier.width(156.dp)) {
                ShadcnTabs(
                  options = TrendGranularity.entries,
                  selected = granularity,
                  onSelect = onSelectGranularity,
                  labelOf = { it.label },
                  tagPrefix = "trend",
                )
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
                modifier = Modifier.size(18.dp),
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
            Surface(
              modifier = Modifier.fillMaxWidth(),
              shape = RoundedCornerShape(10.dp),
              color = semantic.inStockContainer,
              border = BorderStroke(1.dp, semantic.inStockBorder),
            ) {
              Text(
                text = "All ${snapshot.totalSkuCount} items are stocked above their reorder thresholds.",
                style = MaterialTheme.typography.bodyMedium,
                color = semantic.inStock,
                modifier = Modifier.padding(14.dp),
              )
            }
          }
        } else {
          items(alertItems, key = { it.id }) { item ->
            val status = StockStatus.fromCounts(item.quantity, item.reorderLevel)
            ShadcnCard(contentPadding = 12.dp) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                  Text(item.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                  Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    StockStatusBadge(status)
                    Text(
                      text = "${item.quantity} left (min ${item.reorderLevel})",
                      style = LedgerNumberSmall,
                      color = scheme.onSurfaceVariant,
                    )
                  }
                }
                ShadcnOutlineButton(
                  onClick = { restockTarget = item },
                  contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                  modifier = Modifier.testTag("alert_restock_${item.id}"),
                ) {
                  Icon(Icons.Rounded.LocalShipping, contentDescription = null, modifier = Modifier.size(15.dp))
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
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Text(
      text = value,
      style = LedgerNumberMedium,
      color = MaterialTheme.colorScheme.onSurface,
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
  val semantic = LocalSemanticColors.current
  Surface(
    modifier = modifier,
    shape = RoundedCornerShape(8.dp),
    color = semantic.mutedSurface,
    border = BorderStroke(1.dp, semantic.cardBorder),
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
