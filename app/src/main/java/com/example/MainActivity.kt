package com.example

import android.content.Context
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.PointOfSale
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.PointOfSale
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.InventoryScreen
import com.example.ui.screens.SellScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.LedgerNumberSmall
import com.example.ui.theme.StockSaleTheme
import com.example.ui.viewmodel.StockSaleViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

object Routes {
  const val SNAPSHOT = "snapshot"
  const val INVENTORY = "inventory"
  const val SELL = "sell"
  const val HISTORY = "history"
  const val SETTINGS = "settings"
}

private data class NavDestinationItem(
  val route: String,
  val label: String,
  val selectedIcon: ImageVector,
  val unselectedIcon: ImageVector,
  val testTag: String,
)

private val TopNavItems =
  listOf(
    NavDestinationItem(
      route = Routes.SNAPSHOT,
      label = "Snapshot",
      selectedIcon = Icons.Rounded.Analytics,
      unselectedIcon = Icons.Outlined.Analytics,
      testTag = "nav_snapshot",
    ),
    NavDestinationItem(
      route = Routes.INVENTORY,
      label = "Stock",
      selectedIcon = Icons.Rounded.Inventory2,
      unselectedIcon = Icons.Outlined.Inventory2,
      testTag = "nav_stock",
    ),
    NavDestinationItem(
      route = Routes.SELL,
      label = "Sell",
      selectedIcon = Icons.Rounded.PointOfSale,
      unselectedIcon = Icons.Outlined.PointOfSale,
      testTag = "nav_sell",
    ),
    NavDestinationItem(
      route = Routes.HISTORY,
      label = "History",
      selectedIcon = Icons.Rounded.History,
      unselectedIcon = Icons.Outlined.History,
      testTag = "nav_history",
    ),
  )

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    setContent { StockSaleApp() }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StockSaleApp(viewModel: StockSaleViewModel = viewModel()) {
  val settings by viewModel.settings.collectAsStateWithLifecycle()
  val inventoryUiState by viewModel.inventoryUiState.collectAsStateWithLifecycle()
  val allItems by viewModel.allItems.collectAsStateWithLifecycle()
  val allSales by viewModel.allSales.collectAsStateWithLifecycle()
  val filteredMovements by viewModel.filteredMovements.collectAsStateWithLifecycle()
  val movementReasonFilter by viewModel.movementReasonFilter.collectAsStateWithLifecycle()
  val snapshot by viewModel.profitSnapshot.collectAsStateWithLifecycle()
  val alertItems by viewModel.alertItems.collectAsStateWithLifecycle()
  val period by viewModel.snapshotPeriod.collectAsStateWithLifecycle()
  val granularity by viewModel.trendGranularity.collectAsStateWithLifecycle()
  val sellState by viewModel.sellState.collectAsStateWithLifecycle()

  val snackbarHostState = remember { SnackbarHostState() }
  val navController = rememberNavController()
  val backStackEntry by navController.currentBackStackEntryAsState()
  val currentRoute = backStackEntry?.destination?.route ?: Routes.SNAPSHOT
  val context = LocalContext.current
  val scope = rememberCoroutineScope()

  LaunchedEffect(Unit) {
    viewModel.messages.collect { message ->
      snackbarHostState.showSnackbar(message)
    }
  }

  // SAF Document Launchers (Zero Storage Permissions Required)
  val exportJsonLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
      if (uri != null) {
        scope.launch {
          runCatching {
            val content = viewModel.buildJsonBackup()
            writeUriText(context, uri, content)
          }.onSuccess {
            viewModel.emitMessage("JSON backup saved")
          }.onFailure {
            viewModel.emitMessage("Failed to save JSON backup")
          }
        }
      }
    }

  val importJsonLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
      if (uri != null) {
        scope.launch {
          runCatching { readUriText(context, uri) }
            .onSuccess { viewModel.restoreJsonBackup(it) }
            .onFailure { viewModel.emitMessage("Could not read backup file") }
        }
      }
    }

  val exportInventoryCsvLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
      if (uri != null) {
        scope.launch {
          runCatching {
            val content = viewModel.buildInventoryCsv()
            writeUriText(context, uri, content)
          }.onSuccess {
            viewModel.emitMessage("Inventory CSV exported")
          }.onFailure {
            viewModel.emitMessage("Failed to export inventory CSV")
          }
        }
      }
    }

  val exportSalesCsvLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
      if (uri != null) {
        scope.launch {
          runCatching {
            val content = viewModel.buildSalesCsv()
            writeUriText(context, uri, content)
          }.onSuccess {
            viewModel.emitMessage("Sales CSV exported")
          }.onFailure {
            viewModel.emitMessage("Failed to export sales CSV")
          }
        }
      }
    }

  val exportMovementsCsvLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
      if (uri != null) {
        scope.launch {
          runCatching {
            val content = viewModel.buildMovementsCsv()
            writeUriText(context, uri, content)
          }.onSuccess {
            viewModel.emitMessage("Movements CSV exported")
          }.onFailure {
            viewModel.emitMessage("Failed to export movements CSV")
          }
        }
      }
    }

  val importInventoryCsvLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
      if (uri != null) {
        scope.launch {
          runCatching { readUriText(context, uri) }
            .onSuccess { viewModel.importInventoryCsv(it) }
            .onFailure { viewModel.emitMessage("Could not read CSV file") }
        }
      }
    }

  val navigateTab: (String) -> Unit = { route ->
    navController.navigate(route) {
      popUpTo(navController.graph.findStartDestination().id) { saveState = true }
      launchSingleTop = true
      restoreState = true
    }
  }

  StockSaleTheme(dynamicColor = settings.useDynamicColor) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
      val useNavRail = maxWidth >= 600.dp

      Scaffold(
        modifier = Modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
          TopAppBar(
            colors =
              TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.background,
                titleContentColor = MaterialTheme.colorScheme.onBackground,
              ),
            navigationIcon = {
              if (currentRoute == Routes.SETTINGS) {
                IconButton(onClick = { navController.popBackStack() }) {
                  Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                }
              }
            },
            title = {
              Text(
                text =
                  if (currentRoute == Routes.SETTINGS) "Settings"
                  else stringResource(R.string.app_name),
                style = MaterialTheme.typography.titleLarge,
              )
            },
            actions = {
              Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.padding(end = 4.dp),
              ) {
                Text(
                  text = "${settings.currency.code} · ${settings.currency.symbol}",
                  style = LedgerNumberSmall,
                  color = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                )
              }
              if (currentRoute != Routes.SETTINGS) {
                IconButton(
                  onClick = { navController.navigate(Routes.SETTINGS) { launchSingleTop = true } },
                  modifier = Modifier.testTag("open_settings_button"),
                ) {
                  Icon(Icons.Rounded.Settings, contentDescription = "Settings and Backups")
                }
              }
            },
          )
        },
        bottomBar = {
          if (!useNavRail && currentRoute != Routes.SETTINGS) {
            NavigationBar(windowInsets = WindowInsets.navigationBars) {
              TopNavItems.forEach { item ->
                val selected = currentRoute == item.route
                val badgeCount =
                  when (item.route) {
                    Routes.SELL -> sellState.totalUnitsInCart
                    Routes.SNAPSHOT -> alertItems.size
                    else -> 0
                  }
                NavigationBarItem(
                  selected = selected,
                  onClick = { navigateTab(item.route) },
                  icon = {
                    NavBadgeIcon(
                      icon = if (selected) item.selectedIcon else item.unselectedIcon,
                      contentDescription = item.label,
                      badgeCount = badgeCount,
                    )
                  },
                  label = { Text(item.label) },
                  modifier = Modifier.testTag(item.testTag),
                )
              }
            }
          }
        },
      ) { innerPadding ->
        Row(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
          if (useNavRail && currentRoute != Routes.SETTINGS) {
            NavigationRail {
              TopNavItems.forEach { item ->
                val selected = currentRoute == item.route
                val badgeCount =
                  when (item.route) {
                    Routes.SELL -> sellState.totalUnitsInCart
                    Routes.SNAPSHOT -> alertItems.size
                    else -> 0
                  }
                NavigationRailItem(
                  selected = selected,
                  onClick = { navigateTab(item.route) },
                  icon = {
                    NavBadgeIcon(
                      icon = if (selected) item.selectedIcon else item.unselectedIcon,
                      contentDescription = item.label,
                      badgeCount = badgeCount,
                    )
                  },
                  label = { Text(item.label) },
                  modifier = Modifier.testTag(item.testTag),
                )
              }
            }
          }

          NavHost(
            navController = navController,
            startDestination = Routes.SNAPSHOT,
            modifier = Modifier.weight(1f).fillMaxSize(),
          ) {
            composable(Routes.SNAPSHOT) {
              DashboardScreen(
                snapshot = snapshot,
                alertItems = alertItems,
                period = period,
                granularity = granularity,
                settings = settings,
                onSelectPeriod = viewModel::setSnapshotPeriod,
                onSelectGranularity = viewModel::setTrendGranularity,
                onNavigateToInventory = { navigateTab(Routes.INVENTORY) },
                onNavigateToSell = { navigateTab(Routes.SELL) },
                onRestockItem = viewModel::restockItem,
              )
            }

            composable(Routes.INVENTORY) {
              InventoryScreen(
                uiState = inventoryUiState,
                settings = settings,
                observeItemMovements = viewModel::observeMovementsForItem,
                onSearchChange = viewModel::setInventorySearch,
                onCategorySelect = viewModel::setInventoryCategory,
                onStatusSelect = viewModel::setInventoryStatus,
                onAddItem = viewModel::addItem,
                onUpdateItem = viewModel::updateItem,
                onDeleteItem = viewModel::deleteItem,
                onAdjustStock = viewModel::adjustStock,
                onRestockItem = viewModel::restockItem,
              )
            }

            composable(Routes.SELL) {
              SellScreen(
                allItems = allItems,
                sellState = sellState,
                settings = settings,
                onSearchChange = viewModel::setSellSearchQuery,
                onAddItem = viewModel::addItemToCart,
                onIncrementLine = viewModel::incrementCartLine,
                onDecrementLine = viewModel::decrementCartLine,
                onClearCart = viewModel::clearCart,
                onDiscountChange = viewModel::setSellDiscountInput,
                onPaymentMethodSelect = viewModel::setSellPaymentMethod,
                onNoteChange = viewModel::setSellNote,
                onCompleteSale = viewModel::completeSale,
                onNavigateToInventory = { navigateTab(Routes.INVENTORY) },
              )
            }

            composable(Routes.HISTORY) {
              HistoryScreen(
                sales = allSales,
                movements = filteredMovements,
                movementReasonFilter = movementReasonFilter,
                settings = settings,
                onMovementReasonFilterSelect = viewModel::setMovementReasonFilter,
                onVoidSale = viewModel::voidSale,
              )
            }

            composable(Routes.SETTINGS) {
              val dateTag = remember { SimpleDateFormat("yyyyMMdd", Locale.US).format(Date()) }
              SettingsScreen(
                settings = settings,
                onSelectCurrency = viewModel::updateCurrency,
                onUpdateTaxSettings = viewModel::updateTaxSettings,
                onUpdateDynamicColor = viewModel::updateDynamicColor,
                onExportJsonBackup = { exportJsonLauncher.launch("stock_sale_backup_$dateTag.json") },
                onImportJsonBackup = { importJsonLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
                onExportInventoryCsv = { exportInventoryCsvLauncher.launch("stock_items_$dateTag.csv") },
                onExportSalesCsv = { exportSalesCsvLauncher.launch("stock_sales_$dateTag.csv") },
                onExportMovementsCsv = { exportMovementsCsvLauncher.launch("stock_movements_$dateTag.csv") },
                onImportInventoryCsv = { importInventoryCsvLauncher.launch(arrayOf("text/csv", "text/comma-separated-values", "text/plain", "*/*")) },
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun NavBadgeIcon(
  icon: ImageVector,
  contentDescription: String,
  badgeCount: Int,
) {
  if (badgeCount > 0) {
    BadgedBox(badge = { Badge { Text(badgeCount.toString()) } }) {
      Icon(icon, contentDescription = contentDescription)
    }
  } else {
    Icon(icon, contentDescription = contentDescription)
  }
}

private suspend fun writeUriText(context: Context, uri: Uri, content: String) {
  withContext(Dispatchers.IO) {
    context.contentResolver.openOutputStream(uri)?.use { out ->
      out.write(content.toByteArray(Charsets.UTF_8))
      out.flush()
    } ?: throw IllegalStateException("Unable to open destination file.")
  }
}

private suspend fun readUriText(context: Context, uri: Uri): String {
  return withContext(Dispatchers.IO) {
    context.contentResolver.openInputStream(uri)?.use { input ->
      input.bufferedReader(Charsets.UTF_8).readText()
    } ?: throw IllegalStateException("Unable to read selected file.")
  }
}
