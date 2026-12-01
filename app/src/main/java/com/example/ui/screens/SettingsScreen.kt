package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.domain.model.AppSettings
import com.example.domain.model.CurrencyOption
import com.example.domain.model.MoneyFormat

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
  settings: AppSettings,
  onSelectCurrency: (CurrencyOption) -> Unit,
  onUpdateTaxSettings: (showTax: Boolean, rateBps: Int, inclusive: Boolean) -> Unit,
  onUpdateDynamicColor: (Boolean) -> Unit,
  onExportJsonBackup: () -> Unit,
  onImportJsonBackup: () -> Unit,
  onExportInventoryCsv: () -> Unit,
  onExportSalesCsv: () -> Unit,
  onExportMovementsCsv: () -> Unit,
  onImportInventoryCsv: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var taxRateText by remember(settings.taxRateBps) {
    mutableStateOf((settings.taxRateBps / 100.0).let { if (settings.taxRateBps % 100 == 0) "${settings.taxRateBps / 100}" else "$it" })
  }
  val scheme = MaterialTheme.colorScheme

  Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    LazyColumn(
      modifier = Modifier.fillMaxSize().widthIn(max = 720.dp),
      contentPadding = PaddingValues(16.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      item {
        Text("Settings & Backups", style = MaterialTheme.typography.headlineMedium)
      }

      // Currency Card
      item {
        Card(
          modifier = Modifier.fillMaxWidth(),
          shape = MaterialTheme.shapes.large,
          colors = CardDefaults.cardColors(containerColor = scheme.surfaceContainerLowest),
        ) {
          Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Currency", style = MaterialTheme.typography.titleMedium)
            Text(
              text = "All monetary figures are stored in exact minor units (cents) locally.",
              style = MaterialTheme.typography.bodySmall,
              color = scheme.onSurfaceVariant,
            )
            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              CurrencyOption.entries.forEach { opt ->
                FilterChip(
                  selected = settings.currency == opt,
                  onClick = { onSelectCurrency(opt) },
                  label = { Text("${opt.code} (${opt.symbol})") },
                  modifier = Modifier.testTag("currency_${opt.code}"),
                )
              }
            }
          }
        }
      }

      // Display Tax Settings Card
      item {
        Card(
          modifier = Modifier.fillMaxWidth(),
          shape = MaterialTheme.shapes.large,
          colors = CardDefaults.cardColors(containerColor = scheme.surfaceContainerLowest),
        ) {
          Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text("Display Tax Breakdown", style = MaterialTheme.typography.titleMedium)
                Text(
                  text = "Show estimated tax on Snapshot, Sell, and Sales History without generating invoices.",
                  style = MaterialTheme.typography.bodySmall,
                  color = scheme.onSurfaceVariant,
                )
              }
              Switch(
                checked = settings.showTaxBreakdown,
                onCheckedChange = { enabled ->
                  val bps = MoneyFormat.parseTaxRateBpsOrNull(taxRateText) ?: settings.taxRateBps
                  onUpdateTaxSettings(enabled, bps, settings.taxInclusive)
                },
                modifier = Modifier.testTag("tax_breakdown_switch"),
              )
            }

            if (settings.showTaxBreakdown) {
              Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                OutlinedTextField(
                  value = taxRateText,
                  onValueChange = { input ->
                    taxRateText = input
                    MoneyFormat.parseTaxRateBpsOrNull(input)?.let { bps ->
                      onUpdateTaxSettings(true, bps, settings.taxInclusive)
                    }
                  },
                  label = { Text("Tax Rate (%)") },
                  singleLine = true,
                  keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                  modifier = Modifier.weight(1f),
                )
                FilterChip(
                  selected = settings.taxInclusive,
                  onClick = { onUpdateTaxSettings(true, settings.taxRateBps, true) },
                  label = { Text("Inclusive") },
                )
                FilterChip(
                  selected = !settings.taxInclusive,
                  onClick = { onUpdateTaxSettings(true, settings.taxRateBps, false) },
                  label = { Text("Exclusive") },
                )
              }
            }
          }
        }
      }

      // Theme Card
      item {
        Card(
          modifier = Modifier.fillMaxWidth(),
          shape = MaterialTheme.shapes.large,
          colors = CardDefaults.cardColors(containerColor = scheme.surfaceContainerLowest),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text("Dynamic Wallpaper Colors", style = MaterialTheme.typography.titleMedium)
              Text(
                text = "Use Android 12+ system palette instead of the default Merchant Ledger palette.",
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
              )
            }
            Switch(
              checked = settings.useDynamicColor,
              onCheckedChange = onUpdateDynamicColor,
            )
          }
        }
      }

      // Portability: JSON & CSV Backups
      item {
        Card(
          modifier = Modifier.fillMaxWidth(),
          shape = MaterialTheme.shapes.large,
          colors = CardDefaults.cardColors(containerColor = scheme.surfaceContainerLowest),
        ) {
          Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Portability & Local Backups", style = MaterialTheme.typography.titleMedium)
            Text(
              text = "Export full JSON backups or CSV spreadsheets directly via Android's file picker—no cloud account required.",
              style = MaterialTheme.typography.bodySmall,
              color = scheme.onSurfaceVariant,
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              Button(
                onClick = onExportJsonBackup,
                modifier = Modifier.weight(1f).testTag("export_json_button"),
              ) {
                Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Export JSON")
              }
              OutlinedButton(
                onClick = onImportJsonBackup,
                modifier = Modifier.weight(1f).testTag("import_json_button"),
              ) {
                Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Restore JSON")
              }
            }

            HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.6f))
            Text("CSV Spreadsheets", style = MaterialTheme.typography.labelLarge)

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              OutlinedButton(onClick = onExportInventoryCsv, modifier = Modifier.weight(1f)) {
                Icon(Icons.Rounded.TableChart, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Items CSV")
              }
              OutlinedButton(onClick = onImportInventoryCsv, modifier = Modifier.weight(1f)) {
                Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Import CSV")
              }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              OutlinedButton(onClick = onExportSalesCsv, modifier = Modifier.weight(1f)) {
                Icon(Icons.Rounded.TableChart, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Sales CSV")
              }
              OutlinedButton(onClick = onExportMovementsCsv, modifier = Modifier.weight(1f)) {
                Icon(Icons.Rounded.TableChart, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Movements CSV")
              }
            }
          }
        }
      }

      item { Spacer(Modifier.height(16.dp)) }
    }
  }
}
