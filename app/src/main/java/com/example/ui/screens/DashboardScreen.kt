package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.PointOfSale
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.InventoryItemEntity
import com.example.domain.model.AppSettings
import com.example.domain.model.CurrencyOption
import com.example.domain.model.MoneyFormat
import com.example.domain.model.ProfitSnapshot
import com.example.domain.model.SnapshotPeriod
import com.example.domain.model.StockStatus
import com.example.domain.model.TrendGranularity
import com.example.ui.components.AddEditItemDialog
import com.example.ui.components.RestockDialog
import com.example.ui.components.SalesProfitTrendChart
import com.example.ui.components.ShadcnBadge
import com.example.ui.components.ShadcnBadgeVariant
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

@Composable
fun DashboardScreen(
  snapshot: ProfitSnapshot,
  alertItems: List<InventoryItemEntity>,
  existingCategories: List<String>,
  period: SnapshotPeriod,
  granularity: TrendGranularity,
  settings: AppSettings,
  onSelectPeriod: (SnapshotPeriod) -> Unit,
  onSelectGranularity: (TrendGranularity) -> Unit,
  onSelectCurrency: (CurrencyOption) -> Unit,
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
  onDismissOnboarding: () -> Unit,
  onNavigateToInventoryWithStatus: (StockStatus?) -> Unit,
  onNavigateToSell: () -> Unit,
  onNavigateToPricing: () -> Unit,
  onLoadSampleCatalog: () -> Unit,
  onRestockItem: (itemId: Long, qty: Int, unitCostCents: Long, updateRef: Boolean, note: String) -> Unit,
  onNavigateToFinance: () -> Unit = {},
  modifier: Modifier = Modifier,
) {
  var restockTarget by remember { mutableStateOf<InventoryItemEntity?>(null) }
  var showQuickAddDialog by remember { mutableStateOf(false) }
  val currency = settings.currency
  val scheme = MaterialTheme.colorScheme
  val semantic = LocalSemanticColors.current
  val showOnboardingCard =
    snapshot.totalSkuCount == 0 || (!settings.hasDismissedOnboarding && snapshot.salesCount == 0)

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
                text =
                  if (snapshot.totalSkuCount == 0) "Set up your offline shop ledger"
                  else "Local inventory valuation & realized margin",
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

          if (snapshot.totalSkuCount > 0 || snapshot.salesCount > 0) {
            ShadcnTabs(
              options = SnapshotPeriod.entries,
              selected = period,
              onSelect = onSelectPeriod,
              labelOf = { it.label },
              tagPrefix = "period",
            )
          }
        }
      }

      if (showOnboardingCard) {
        item {
          OnboardingGuideCard(
            snapshot = snapshot,
            currency = currency,
            canDismiss = snapshot.totalSkuCount > 0,
            onSelectCurrency = onSelectCurrency,
            onAddFirstItem = { showQuickAddDialog = true },
            onLoadSampleCatalog = onLoadSampleCatalog,
            onNavigateToSell = onNavigateToSell,
            onNavigateToPricing = onNavigateToPricing,
            onDismiss = onDismissOnboarding,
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
                onClick = { onNavigateToInventoryWithStatus(null) },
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

      // Personal Finance Shortcut Card
      item {
        ShadcnCard(
          containerColor = scheme.surfaceContainerLowest,
          onClick = onNavigateToFinance,
          modifier = Modifier.testTag("dashboard_finance_shortcut_card"),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Row(
              modifier = Modifier.weight(1f),
              horizontalArrangement = Arrangement.spacedBy(10.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Surface(
                shape = RoundedCornerShape(8.dp),
                color = semantic.mutedSurface,
                border = BorderStroke(1.dp, semantic.cardBorder),
              ) {
                Icon(
                  imageVector = Icons.Rounded.AccountBalanceWallet,
                  contentDescription = null,
                  tint = scheme.onSurface,
                  modifier = Modifier.padding(10.dp).size(20.dp),
                )
              }
              Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Personal Finance & 50/30/20", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(
                  text = "Track expenses, accounts, recurring bills & charts",
                  style = MaterialTheme.typography.bodySmall,
                  color = scheme.onSurfaceVariant,
                )
              }
            }
            Icon(
              imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
              contentDescription = "Open Personal Finance",
              tint = scheme.onSurfaceVariant,
              modifier = Modifier.size(18.dp),
            )
          }
        }
      }

      // Inventory Valuation & Clickable Health Breakdown Card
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
            if (snapshot.totalSkuCount > 0) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                HealthFilterChip(
                  label = "${snapshot.inStockCount} Healthy",
                  containerColor = semantic.inStockContainer,
                  contentColor = semantic.inStock,
                  borderColor = semantic.inStockBorder,
                  onClick = { onNavigateToInventoryWithStatus(StockStatus.IN_STOCK) },
                  modifier = Modifier.weight(1f),
                )
                HealthFilterChip(
                  label = "${snapshot.lowStockCount} Low",
                  containerColor = semantic.lowStockContainer,
                  contentColor = semantic.lowStock,
                  borderColor = semantic.lowStockBorder,
                  onClick = { onNavigateToInventoryWithStatus(StockStatus.LOW_STOCK) },
                  modifier = Modifier.weight(1f),
                )
                HealthFilterChip(
                  label = "${snapshot.outOfStockCount} Out",
                  containerColor = semantic.outOfStockContainer,
                  contentColor = semantic.outOfStock,
                  borderColor = semantic.outOfStockBorder,
                  onClick = { onNavigateToInventoryWithStatus(StockStatus.OUT_OF_STOCK) },
                  modifier = Modifier.weight(1f),
                )
              }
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

      // Sales & Profit Trend Chart Card (only when store has items or sales)
      if (snapshot.totalSkuCount > 0 || snapshot.salesCount > 0) {
        item {
          ShadcnCard(containerColor = scheme.surfaceContainerLowest) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                  Icon(Icons.AutoMirrored.Rounded.TrendingUp, contentDescription = null, tint = scheme.onSurface, modifier = Modifier.size(18.dp))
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
      }

      // Top Performers Card (when sales exist in period)
      if (snapshot.topItems.isNotEmpty()) {
        item {
          ShadcnCard(containerColor = scheme.surfaceContainerLowest) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                  Icon(Icons.Rounded.StarOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                  Text("Top Performers (${period.label})", style = MaterialTheme.typography.titleMedium)
                }
                Text("By Profit", style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant)
              }

              snapshot.topItems.forEachIndexed { idx, stat ->
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                      text = "${idx + 1}. ${stat.itemName}",
                      style = MaterialTheme.typography.bodyMedium,
                      fontWeight = FontWeight.Medium,
                    )
                    Text(
                      text = "${stat.unitsSold} units · Rev ${MoneyFormat.formatCents(stat.revenueCents, currency)}",
                      style = LedgerNumberSmall,
                      color = scheme.onSurfaceVariant,
                    )
                  }
                  Column(horizontalAlignment = Alignment.End) {
                    Text(
                      text = MoneyFormat.formatCents(stat.profitCents, currency, showPositiveSign = true),
                      style = LedgerNumberMedium,
                      color = if (stat.profitCents >= 0L) semantic.profit else scheme.error,
                    )
                    Text(
                      text = "${MoneyFormat.formatPercent(stat.marginPercent)} margin",
                      style = LedgerNumberSmall,
                      color = scheme.onSurfaceVariant,
                    )
                  }
                }
                if (idx < snapshot.topItems.lastIndex) {
                  HorizontalDivider(color = semantic.cardBorder)
                }
              }
            }
          }
        }
      }

      // Payment Mix Card (when sales exist in period)
      if (snapshot.paymentBreakdown.isNotEmpty()) {
        item {
          ShadcnCard(containerColor = scheme.surfaceContainerLowest) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
              Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Rounded.Payments, contentDescription = null, modifier = Modifier.size(18.dp))
                Text("Payment Mix (${period.label})", style = MaterialTheme.typography.titleMedium)
              }
              val maxPay = snapshot.paymentBreakdown.sumOf { it.totalCents }.coerceAtLeast(1L)
              snapshot.paymentBreakdown.forEach { mix ->
                val share = (mix.totalCents.toFloat() / maxPay.toFloat()).coerceIn(0f, 1f)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                      Icon(mix.method.icon(), contentDescription = null, modifier = Modifier.size(14.dp), tint = scheme.onSurfaceVariant)
                      Text("${mix.method.label} (${mix.count})", style = MaterialTheme.typography.bodySmall)
                    }
                    Text(
                      text = "${MoneyFormat.formatCents(mix.totalCents, currency)} · ${(share * 100).toInt()}%",
                      style = LedgerNumberSmall,
                      color = scheme.onSurface,
                    )
                  }
                  Box(
                    modifier =
                      Modifier.fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(semantic.mutedSurface)
                  ) {
                    Box(
                      modifier =
                        Modifier.fillMaxWidth(share)
                          .height(6.dp)
                          .clip(RoundedCornerShape(3.dp))
                          .background(scheme.primary)
                    )
                  }
                }
              }
            }
          }
        }
      }

      // Low-stock alerts (when inventory exists; empty inventory uses top Quick Start card)
      if (snapshot.totalSkuCount > 0) {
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

  if (showQuickAddDialog) {
    AddEditItemDialog(
      existingItem = null,
      currency = currency,
      existingCategories = existingCategories,
      onDismiss = { showQuickAddDialog = false },
      onSave = { name, sku, cat, qty, reorder, cost, sell, notes ->
        onAddItem(name, sku, cat, qty, reorder, cost, sell, notes, false)
        showQuickAddDialog = false
      },
      onSaveAndContinue = { name, sku, cat, qty, reorder, cost, sell, notes ->
        onAddItem(name, sku, cat, qty, reorder, cost, sell, notes, true)
      },
    )
  }
}

@Composable
private fun OnboardingGuideCard(
  snapshot: ProfitSnapshot,
  currency: CurrencyOption,
  canDismiss: Boolean,
  onSelectCurrency: (CurrencyOption) -> Unit,
  onAddFirstItem: () -> Unit,
  onLoadSampleCatalog: () -> Unit,
  onNavigateToSell: () -> Unit,
  onNavigateToPricing: () -> Unit,
  onDismiss: () -> Unit,
) {
  val scheme = MaterialTheme.colorScheme
  val semantic = LocalSemanticColors.current
  val hasItems = snapshot.totalSkuCount > 0
  val hasSales = snapshot.salesCount > 0
  val completedSteps = 1 + (if (hasItems) 1 else 0) + (if (hasSales) 1 else 0)

  ShadcnCard(
    containerColor = scheme.surfaceContainerLowest,
    modifier = Modifier.testTag("onboarding_guide_card"),
  ) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
          Text(
            text = if (hasItems) "Almost ready" else "Welcome to Katundu",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
          )
          Text(
            text = "Get started in 3 quick steps — 100% offline.",
            style = MaterialTheme.typography.bodySmall,
            color = scheme.onSurfaceVariant,
          )
        }
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          ShadcnBadge(
            text = "$completedSteps/3",
            variant = if (completedSteps >= 2) ShadcnBadgeVariant.SUCCESS else ShadcnBadgeVariant.SECONDARY,
          )
          if (canDismiss) {
            TextButton(
              onClick = onDismiss,
              modifier = Modifier.testTag("dismiss_onboarding_button"),
            ) {
              Text("Hide")
            }
          }
        }
      }

      Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
          text = "1. Choose your shop currency",
          style = MaterialTheme.typography.labelLarge,
          color = scheme.onSurface,
        )
        Row(
          modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          CurrencyOption.entries.forEach { option ->
            ShadcnFilterPill(
              selected = option == currency,
              onClick = { onSelectCurrency(option) },
              label = "${option.symbol} ${option.code}",
              modifier = Modifier.testTag("onboarding_currency_${option.code.lowercase()}"),
            )
          }
        }
      }

      HorizontalDivider(color = semantic.cardBorder)

      OnboardingStepRow(
        done = hasItems,
        title = if (hasItems) "Stock added (${snapshot.totalSkuCount} items)" else "2. Add your first stock item",
        subtitle = if (hasItems) "Manage quantities or add more anytime in Stock" else "Name, cost, selling price & opening qty",
        actionLabel = if (hasItems) "Add More" else "Add Item",
        onClick = onAddFirstItem,
        modifier = Modifier.testTag("onboarding_step_add_item"),
      )

      OnboardingStepRow(
        done = hasSales,
        title = if (hasSales) "First sale recorded" else "3. Record a sale or model a price",
        subtitle = if (hasItems) "Ring up a sale in Sell or check margins in Pricing" else "Available once you have at least 1 item",
        actionLabel = if (hasItems) "Sell" else "Pricing",
        onClick = if (hasItems) onNavigateToSell else onNavigateToPricing,
        modifier = Modifier.testTag("onboarding_step_sell_or_price"),
      )

      if (!hasItems) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          ShadcnPrimaryButton(
            onClick = onAddFirstItem,
            modifier = Modifier.weight(1f).testTag("onboarding_add_first_item_button"),
          ) {
            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text("Add First Item")
          }
          ShadcnOutlineButton(
            onClick = onLoadSampleCatalog,
            modifier = Modifier.weight(1f).testTag("load_sample_catalog_button"),
          ) {
            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text("Sample Store")
          }
        }
      }
    }
  }
}

@Composable
private fun OnboardingStepRow(
  done: Boolean,
  title: String,
  subtitle: String,
  actionLabel: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val scheme = MaterialTheme.colorScheme
  val semantic = LocalSemanticColors.current
  Surface(
    onClick = onClick,
    modifier = modifier.fillMaxWidth(),
    shape = RoundedCornerShape(8.dp),
    color = if (done) semantic.inStockContainer.copy(alpha = 0.55f) else semantic.mutedSurface,
    border = BorderStroke(1.dp, if (done) semantic.inStockBorder else semantic.cardBorder),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
      horizontalArrangement = Arrangement.spacedBy(10.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Icon(
        imageVector = if (done) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
        contentDescription = null,
        tint = if (done) semantic.inStock else scheme.onSurfaceVariant,
        modifier = Modifier.size(20.dp),
      )
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
          text = title,
          style = MaterialTheme.typography.bodyMedium,
          fontWeight = FontWeight.Medium,
          color = scheme.onSurface,
        )
        Text(
          text = subtitle,
          style = MaterialTheme.typography.bodySmall,
          color = scheme.onSurfaceVariant,
        )
      }
      ShadcnBadge(
        text = actionLabel,
        variant = if (done) ShadcnBadgeVariant.SUCCESS else ShadcnBadgeVariant.OUTLINE,
      )
    }
  }
}

@Composable
private fun HealthFilterChip(
  label: String,
  containerColor: Color,
  contentColor: Color,
  borderColor: Color,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    onClick = onClick,
    modifier = modifier,
    shape = RoundedCornerShape(6.dp),
    color = containerColor,
    contentColor = contentColor,
    border = BorderStroke(1.dp, borderColor),
  ) {
    Box(
      modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp),
      contentAlignment = Alignment.Center,
    ) {
      Text(label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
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
