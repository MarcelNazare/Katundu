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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.domain.model.AppSettings
import com.example.domain.model.CurrencyOption
import com.example.domain.model.MoneyFormat
import com.example.domain.model.ThemePreference
import com.example.ui.components.AppUpdateCard
import com.example.ui.components.CloudSyncCard
import com.example.ui.components.ShadcnCard
import com.example.ui.components.ShadcnFilterPill
import com.example.ui.components.ShadcnOutlineButton
import com.example.ui.components.ShadcnPrimaryButton
import com.example.ui.components.ShadcnTabs
import com.example.ui.theme.LocalSemanticColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
  settings: AppSettings,
  onSelectCurrency: (CurrencyOption) -> Unit,
  onUpdateTaxSettings: (showTax: Boolean, rateBps: Int, inclusive: Boolean) -> Unit,
  onUpdateDynamicColor: (Boolean) -> Unit,
  onSelectThemePreference: (ThemePreference) -> Unit,
  onExportJsonBackup: () -> Unit,
  onImportJsonBackup: () -> Unit,
  onExportInventoryCsv: () -> Unit,
  onExportSalesCsv: () -> Unit,
  onExportMovementsCsv: () -> Unit,
  onImportInventoryCsv: () -> Unit,
  onLoadSampleCatalog: () -> Unit,
  onClearAllData: () -> Unit,
  signedInEmail: String? = null,
  isCloudSyncing: Boolean = false,
  onSyncNow: () -> Unit = {},
  onToggleCloudSync: (Boolean) -> Unit = {},
  onAuthSuccess: () -> Unit = {},
  onAuthError: (String) -> Unit = {},
  onSignOutComplete: suspend () -> Unit = {},
  onClearFinanceData: () -> Unit = {},
  onUpdateBusinessProfile: (name: String, phone: String, address: String, taxId: String, footer: String) -> Unit = { _, _, _, _, _ -> },
  modifier: Modifier = Modifier,
) {
  var taxRateText by remember(settings.taxRateBps) {
    mutableStateOf((settings.taxRateBps / 100.0).let { if (settings.taxRateBps % 100 == 0) "${settings.taxRateBps / 100}" else "$it" })
  }
  var bizName by remember(settings.businessName) { mutableStateOf(settings.businessName) }
  var bizPhone by remember(settings.businessPhone) { mutableStateOf(settings.businessPhone) }
  var bizAddress by remember(settings.businessAddress) { mutableStateOf(settings.businessAddress) }
  var bizTaxId by remember(settings.businessTaxId) { mutableStateOf(settings.businessTaxId) }
  var bizFooter by remember(settings.receiptFooter) { mutableStateOf(settings.receiptFooter) }
  var showClearConfirm by remember { mutableStateOf(false) }
  var showClearFinanceConfirm by remember { mutableStateOf(false) }

  val scheme = MaterialTheme.colorScheme
  val semantic = LocalSemanticColors.current

  Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    LazyColumn(
      modifier = Modifier.fillMaxSize().widthIn(max = 720.dp),
      contentPadding = PaddingValues(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      item {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
          Text("Settings & Backups", style = MaterialTheme.typography.headlineMedium)
          Text(
            text = "Currency, tax display, theme, and local file backups",
            style = MaterialTheme.typography.bodySmall,
            color = scheme.onSurfaceVariant,
          )
        }
      }

      item {
        ShadcnCard {
          Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
                ShadcnFilterPill(
                  selected = settings.currency == opt,
                  onClick = { onSelectCurrency(opt) },
                  label = "${opt.code} (${opt.symbol})",
                  modifier = Modifier.testTag("currency_${opt.code}"),
                )
              }
            }
          }
        }
      }

      item {
        ShadcnCard {
          Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Icon(Icons.Rounded.Storefront, contentDescription = null, modifier = Modifier.size(18.dp))
              Text("Business Profile (Receipts & Invoices)", style = MaterialTheme.typography.titleMedium)
            }
            Text(
              text = "Shown in the header and footer of generated digital receipts, invoices, and PDFs.",
              style = MaterialTheme.typography.bodySmall,
              color = scheme.onSurfaceVariant,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              OutlinedTextField(
                value = bizName,
                onValueChange = { bizName = it },
                label = { Text("Store / Business Name") },
                singleLine = true,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.weight(1f).testTag("settings_business_name_input"),
              )
              OutlinedTextField(
                value = bizPhone,
                onValueChange = { bizPhone = it },
                label = { Text("Phone") },
                singleLine = true,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.weight(0.85f).testTag("settings_business_phone_input"),
              )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              OutlinedTextField(
                value = bizAddress,
                onValueChange = { bizAddress = it },
                label = { Text("Address / Location") },
                singleLine = true,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.weight(1.1f).testTag("settings_business_address_input"),
              )
              OutlinedTextField(
                value = bizTaxId,
                onValueChange = { bizTaxId = it },
                label = { Text("Tax ID / TPIN") },
                singleLine = true,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.weight(0.9f).testTag("settings_business_tax_id_input"),
              )
            }
            OutlinedTextField(
              value = bizFooter,
              onValueChange = { bizFooter = it },
              label = { Text("Receipt / Invoice Footer") },
              singleLine = true,
              shape = MaterialTheme.shapes.medium,
              modifier = Modifier.fillMaxWidth().testTag("settings_business_footer_input"),
            )
            ShadcnPrimaryButton(
              onClick = { onUpdateBusinessProfile(bizName, bizPhone, bizAddress, bizTaxId, bizFooter) },
              modifier = Modifier.fillMaxWidth().testTag("save_business_profile_button"),
            ) {
              Text("Save Business Profile")
            }
          }
        }
      }

      item {
        ShadcnCard {
          Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text("Display Tax Breakdown", style = MaterialTheme.typography.titleMedium)
                Text(
                  text = "Show estimated tax on Overview, Sell, History, and generated Receipts/Invoices.",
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
                horizontalArrangement = Arrangement.spacedBy(8.dp),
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
                  shape = MaterialTheme.shapes.medium,
                  keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                  modifier = Modifier.weight(1f),
                )
                ShadcnFilterPill(
                  selected = settings.taxInclusive,
                  onClick = { onUpdateTaxSettings(true, settings.taxRateBps, true) },
                  label = "Inclusive",
                )
                ShadcnFilterPill(
                  selected = !settings.taxInclusive,
                  onClick = { onUpdateTaxSettings(true, settings.taxRateBps, false) },
                  label = "Exclusive",
                )
              }
            }
          }
        }
      }

      item {
        ShadcnCard {
          Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Appearance", style = MaterialTheme.typography.titleMedium)
            ShadcnTabs(
              options = ThemePreference.entries,
              selected = settings.themePreference,
              onSelect = onSelectThemePreference,
              labelOf = { it.label },
              tagPrefix = "theme_pref",
            )
            HorizontalDivider(color = semantic.cardBorder)
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text("Dynamic Wallpaper Colors", style = MaterialTheme.typography.titleSmall)
                Text(
                  text = "Use Android 12+ system palette instead of the Shadcn Zinc palette.",
                  style = MaterialTheme.typography.bodySmall,
                  color = scheme.onSurfaceVariant,
                )
              }
              Switch(
                checked = settings.useDynamicColor,
                onCheckedChange = onUpdateDynamicColor,
                modifier = Modifier.testTag("dynamic_color_switch"),
              )
            }
          }
        }
      }

      item {
        ShadcnCard {
          Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Portability & Local Backups", style = MaterialTheme.typography.titleMedium)
            Text(
              text = "Export full JSON backups or CSV spreadsheets directly via Android's file picker.",
              style = MaterialTheme.typography.bodySmall,
              color = scheme.onSurfaceVariant,
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              ShadcnPrimaryButton(
                onClick = onExportJsonBackup,
                modifier = Modifier.weight(1f).testTag("export_json_button"),
              ) {
                Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Export JSON")
              }
              ShadcnOutlineButton(
                onClick = onImportJsonBackup,
                modifier = Modifier.weight(1f).testTag("import_json_button"),
              ) {
                Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Restore JSON")
              }
            }

            HorizontalDivider(color = semantic.cardBorder)
            Text("CSV Spreadsheets", style = MaterialTheme.typography.labelLarge)

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              ShadcnOutlineButton(onClick = onExportInventoryCsv, modifier = Modifier.weight(1f)) {
                Icon(Icons.Rounded.TableChart, contentDescription = null, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(4.dp))
                Text("Items CSV")
              }
              ShadcnOutlineButton(onClick = onImportInventoryCsv, modifier = Modifier.weight(1f)) {
                Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(4.dp))
                Text("Import CSV")
              }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              ShadcnOutlineButton(onClick = onExportSalesCsv, modifier = Modifier.weight(1f)) {
                Icon(Icons.Rounded.TableChart, contentDescription = null, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(4.dp))
                Text("Sales CSV")
              }
              ShadcnOutlineButton(onClick = onExportMovementsCsv, modifier = Modifier.weight(1f)) {
                Icon(Icons.Rounded.TableChart, contentDescription = null, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(4.dp))
                Text("Movements CSV")
              }
            }
          }
        }
      }

      item {
        CloudSyncCard(
          signedInEmail = signedInEmail,
          cloudSyncEnabled = settings.cloudSyncEnabled,
          isSyncing = isCloudSyncing,
          lastSyncedAtMillis = settings.lastSyncedAtMillis,
          onSyncNow = onSyncNow,
          onToggleCloudSync = onToggleCloudSync,
          onAuthSuccess = onAuthSuccess,
          onAuthError = onAuthError,
          onSignOutComplete = onSignOutComplete,
        )
      }

      item {
        AppUpdateCard(
          onExportBackupFirst = onExportJsonBackup,
          onNotify = { message, isError ->
            if (isError) onAuthError(message)
          },
        )
      }

      item {
        ShadcnCard {
          Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Data Management", style = MaterialTheme.typography.titleMedium)
            Text(
              text = "Load an example catalog on an empty store to explore Katundu, or wipe local records cleanly.",
              style = MaterialTheme.typography.bodySmall,
              color = scheme.onSurfaceVariant,
            )
            ShadcnOutlineButton(
              onClick = onLoadSampleCatalog,
              modifier = Modifier.fillMaxWidth().testTag("settings_load_sample_button"),
            ) {
              Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(6.dp))
              Text("Load Sample Catalog & Sales")
            }
            ShadcnOutlineButton(
              onClick = { showClearFinanceConfirm = true },
              isDestructive = true,
              modifier = Modifier.fillMaxWidth().testTag("settings_clear_finance_button"),
            ) {
              Icon(Icons.Rounded.DeleteForever, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(6.dp))
              Text("Reset Personal Finance Ledger")
            }
            ShadcnOutlineButton(
              onClick = { showClearConfirm = true },
              isDestructive = true,
              modifier = Modifier.fillMaxWidth().testTag("settings_clear_all_button"),
            ) {
              Icon(Icons.Rounded.DeleteForever, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(6.dp))
              Text("Reset Shop Stock & Sales Data")
            }
          }
        }
      }

      item { Spacer(Modifier.height(16.dp)) }
    }
  }

  if (showClearFinanceConfirm) {
    AlertDialog(
      onDismissRequest = { showClearFinanceConfirm = false },
      shape = RoundedCornerShape(10.dp),
      containerColor = scheme.surfaceContainerLowest,
      title = { Text("Reset personal finance ledger?", style = MaterialTheme.typography.titleLarge) },
      text = {
        Text(
          "This removes all personal finance transactions, 50/30/20 budgets, recurring schedules, and custom accounts on this device."
        )
      },
      confirmButton = {
        TextButton(
          colors = ButtonDefaults.textButtonColors(contentColor = scheme.error),
          modifier = Modifier.testTag("confirm_clear_finance_button"),
          onClick = {
            onClearFinanceData()
            showClearFinanceConfirm = false
          },
        ) {
          Text("Reset Finance")
        }
      },
      dismissButton = {
        TextButton(onClick = { showClearFinanceConfirm = false }) { Text("Cancel") }
      },
    )
  }

  if (showClearConfirm) {
    AlertDialog(
      onDismissRequest = { showClearConfirm = false },
      shape = RoundedCornerShape(10.dp),
      containerColor = scheme.surfaceContainerLowest,
      title = { Text("Reset all local data?", style = MaterialTheme.typography.titleLarge) },
      text = {
        Text(
          "This permanently deletes all inventory items, sales history, and stock movements from this device. Export a JSON backup first if you want to keep a copy."
        )
      },
      confirmButton = {
        TextButton(
          colors = ButtonDefaults.textButtonColors(contentColor = scheme.error),
          modifier = Modifier.testTag("confirm_clear_all_button"),
          onClick = {
            onClearAllData()
            showClearConfirm = false
          },
        ) {
          Text("Delete Everything")
        }
      },
      dismissButton = {
        TextButton(onClick = { showClearConfirm = false }) { Text("Cancel") }
      },
    )
  }
}
