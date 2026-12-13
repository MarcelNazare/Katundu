package com.example

import android.content.Context
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.Calculate
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.PieChart
import androidx.compose.material.icons.outlined.PointOfSale
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.PieChart
import androidx.compose.material.icons.rounded.PointOfSale
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.local.FinanceTransactionEntity
import com.example.domain.model.FeedbackTone
import com.example.domain.model.ThemePreference
import com.example.domain.model.UiFeedback
import com.example.ui.components.CloudSyncCard
import com.example.ui.components.FinanceExportDialog
import com.example.ui.components.QuickAddTransactionDialog
import com.example.ui.components.ReceiptInvoiceDialog
import com.example.ui.components.attemptSilentGoogleSignIn
import com.example.ui.components.firebaseAuthOrNull
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.FinanceBudgetScreen
import com.example.ui.screens.FinanceLedgerScreen
import com.example.ui.screens.FinanceRecurringScreen
import com.example.ui.screens.FinanceSummaryScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.InventoryScreen
import com.example.ui.screens.PricingScreen
import com.example.ui.screens.SellScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.LedgerNumberSmall
import com.example.ui.theme.LocalSemanticColors
import com.example.ui.theme.StockSaleTheme
import com.example.ui.viewmodel.FinanceViewModel
import com.example.ui.viewmodel.StockSaleViewModel
import com.google.firebase.auth.FirebaseAuth
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

object Routes {
  const val SNAPSHOT = "snapshot"
  const val INVENTORY = "inventory"
  const val SELL = "sell"
  const val PRICING = "pricing"
  const val HISTORY = "history"
  const val SETTINGS = "settings"

  const val FINANCE_SUMMARY = "finance_summary"
  const val FINANCE_BUDGET = "finance_budget"
  const val FINANCE_LEDGER = "finance_ledger"
  const val FINANCE_RECURRING = "finance_recurring"
}

private val FinanceRouteSet =
  setOf(
    Routes.FINANCE_SUMMARY,
    Routes.FINANCE_BUDGET,
    Routes.FINANCE_LEDGER,
    Routes.FINANCE_RECURRING,
  )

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
      label = "Overview",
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
      route = Routes.PRICING,
      label = "Pricing",
      selectedIcon = Icons.Rounded.Calculate,
      unselectedIcon = Icons.Outlined.Calculate,
      testTag = "nav_pricing",
    ),
    NavDestinationItem(
      route = Routes.HISTORY,
      label = "History",
      selectedIcon = Icons.Rounded.History,
      unselectedIcon = Icons.Outlined.History,
      testTag = "nav_history",
    ),
  )

private val FinanceNavItems =
  listOf(
    NavDestinationItem(
      route = Routes.FINANCE_SUMMARY,
      label = "Summary",
      selectedIcon = Icons.Rounded.PieChart,
      unselectedIcon = Icons.Outlined.PieChart,
      testTag = "nav_finance_summary",
    ),
    NavDestinationItem(
      route = Routes.FINANCE_BUDGET,
      label = "Budget",
      selectedIcon = Icons.Rounded.Tune,
      unselectedIcon = Icons.Outlined.Tune,
      testTag = "nav_finance_budget",
    ),
    NavDestinationItem(
      route = Routes.FINANCE_LEDGER,
      label = "Ledger",
      selectedIcon = Icons.Rounded.AccountBalanceWallet,
      unselectedIcon = Icons.Outlined.AccountBalanceWallet,
      testTag = "nav_finance_ledger",
    ),
    NavDestinationItem(
      route = Routes.FINANCE_RECURRING,
      label = "Recurring",
      selectedIcon = Icons.Rounded.Repeat,
      unselectedIcon = Icons.Outlined.Repeat,
      testTag = "nav_finance_recurring",
    ),
  )

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    setContent {
      var showSplash by remember { mutableStateOf(true) }
      LaunchedEffect(Unit) {
        delay(1200L)
        showSplash = false
      }

      Box(modifier = Modifier.fillMaxSize()) {
        StockSaleApp()
        AnimatedVisibility(
          visible = showSplash,
          enter = fadeIn(),
          exit = fadeOut(animationSpec = tween(400)),
        ) {
          CustomSplashScreen()
        }
      }
    }
  }
}

@Composable
fun CustomSplashScreen() {
  var startAnim by remember { mutableStateOf(false) }
  LaunchedEffect(Unit) {
    startAnim = true
  }

  val scale by animateFloatAsState(
    targetValue = if (startAnim) 1f else 0.82f,
    animationSpec = tween(durationMillis = 800, easing = FastOutSlowInEasing),
    label = "splash_scale",
  )
  val alpha by animateFloatAsState(
    targetValue = if (startAnim) 1f else 0f,
    animationSpec = tween(durationMillis = 600),
    label = "splash_alpha",
  )

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(MaterialTheme.colorScheme.background),
    contentAlignment = Alignment.Center,
  ) {
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(16.dp),
      modifier = Modifier
        .scale(scale)
        .alpha(alpha)
        .padding(24.dp),
    ) {
      Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, LocalSemanticColors.current.cardBorder),
        shadowElevation = 8.dp,
      ) {
        Image(
          painter = painterResource(id = R.drawable.katundu_launcher_icon_1797100721694),
          contentDescription = "Katundu Logo",
          modifier = Modifier
            .size(110.dp)
            .clip(RoundedCornerShape(24.dp))
            .padding(12.dp),
        )
      }
      Text(
        text = "KATUNDU",
        style = MaterialTheme.typography.headlineMedium,
        fontWeight = FontWeight.Bold,
        letterSpacing = 1.5.sp,
        color = MaterialTheme.colorScheme.onBackground,
      )
      Text(
        text = "Dual-Workspace Commerce & Finance",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StockSaleApp(
  viewModel: StockSaleViewModel = viewModel(),
  financeViewModel: FinanceViewModel = viewModel(),
) {
  val settings by viewModel.settings.collectAsStateWithLifecycle()
  val inventoryUiState by viewModel.inventoryUiState.collectAsStateWithLifecycle()
  val allItems by viewModel.allItems.collectAsStateWithLifecycle()
  val filteredSales by viewModel.filteredSales.collectAsStateWithLifecycle()
  val filteredMovements by viewModel.filteredMovements.collectAsStateWithLifecycle()
  val historySearchQuery by viewModel.historySearchQuery.collectAsStateWithLifecycle()
  val historyPaymentFilter by viewModel.historyPaymentFilter.collectAsStateWithLifecycle()
  val historyShowVoided by viewModel.historyShowVoided.collectAsStateWithLifecycle()
  val movementReasonFilter by viewModel.movementReasonFilter.collectAsStateWithLifecycle()
  val snapshot by viewModel.profitSnapshot.collectAsStateWithLifecycle()
  val alertItems by viewModel.alertItems.collectAsStateWithLifecycle()
  val period by viewModel.snapshotPeriod.collectAsStateWithLifecycle()
  val granularity by viewModel.trendGranularity.collectAsStateWithLifecycle()
  val sellState by viewModel.sellState.collectAsStateWithLifecycle()
  val pricingUiState by viewModel.pricingUiState.collectAsStateWithLifecycle()

  // Personal Finance state
  val selectedMonthKey by financeViewModel.selectedMonthKey.collectAsStateWithLifecycle()
  val financeAccounts by financeViewModel.accounts.collectAsStateWithLifecycle()
  val financeMonthSummary by financeViewModel.monthSummary.collectAsStateWithLifecycle()
  val financeBudgetAllocation by financeViewModel.budgetAllocation.collectAsStateWithLifecycle()
  val financeCashFlowSeries by financeViewModel.cashFlowSeries.collectAsStateWithLifecycle()
  val financeFilteredTxs by financeViewModel.filteredTransactions.collectAsStateWithLifecycle()
  val financeLedgerFilters by financeViewModel.ledgerFilters.collectAsStateWithLifecycle()
  val financeRecurringRules by financeViewModel.recurringRules.collectAsStateWithLifecycle()
  val financeSyncState by financeViewModel.syncState.collectAsStateWithLifecycle()
  val financeFeedback by financeViewModel.feedbackEvent.collectAsStateWithLifecycle()

  LaunchedEffect(financeFeedback) {
    financeFeedback?.let { (message, isError) ->
      viewModel.emitMessage(message, isError = isError)
      financeViewModel.clearFeedbackEvent()
    }
  }

  val activeFeedback by viewModel.activeFeedback.collectAsStateWithLifecycle()
  val activeReceiptDocument by viewModel.activeReceiptDocument.collectAsStateWithLifecycle()
  val navController = rememberNavController()
  val backStackEntry by navController.currentBackStackEntryAsState()
  val currentRoute = backStackEntry?.destination?.route ?: Routes.SNAPSHOT
  val isFinanceMode = currentRoute in FinanceRouteSet
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val credentialManager = remember(context) { CredentialManager.create(context) }

  val firebaseAuth = remember(context) { firebaseAuthOrNull(context) }
  var currentUser by remember { mutableStateOf(firebaseAuth?.currentUser) }
  DisposableEffect(firebaseAuth) {
    if (firebaseAuth == null) {
      currentUser = null
      onDispose {}
    } else {
      val listener = FirebaseAuth.AuthStateListener { auth -> currentUser = auth.currentUser }
      firebaseAuth.addAuthStateListener(listener)
      onDispose { firebaseAuth.removeAuthStateListener(listener) }
    }
  }

  // Silent sign-in only if user previously opted into Cloud Sync
  LaunchedEffect(settings.cloudSyncEnabled, firebaseAuth) {
    if (firebaseAuth != null && settings.cloudSyncEnabled && firebaseAuth.currentUser == null) {
      attemptSilentGoogleSignIn(
        context = context,
        credentialManager = credentialManager,
        scope = scope,
        onSuccess = {},
      )
    }
  }

  // Scope remote Firestore observer tightly to signed-in user + sync toggle
  LaunchedEffect(currentUser?.uid, settings.cloudSyncEnabled) {
    val uid = currentUser?.uid
    if (uid != null && settings.cloudSyncEnabled) {
      financeViewModel.startScopedCloudObserver(uid)
      financeViewModel.syncNow()
    } else {
      financeViewModel.startScopedCloudObserver(null)
    }
  }

  var showQuickAddTx by remember { mutableStateOf(false) }
  var editingTx by remember { mutableStateOf<FinanceTransactionEntity?>(null) }
  var showFinanceExportDialog by remember { mutableStateOf(false) }
  var showCloudSyncDialog by remember { mutableStateOf(false) }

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
            viewModel.emitMessage("Failed to save JSON backup", isError = true)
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
            .onFailure { viewModel.emitMessage("Could not read backup file", isError = true) }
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
            viewModel.emitMessage("Failed to export inventory CSV", isError = true)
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
            viewModel.emitMessage("Failed to export sales CSV", isError = true)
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
            viewModel.emitMessage("Failed to export movements CSV", isError = true)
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
            .onFailure { viewModel.emitMessage("Could not read CSV file", isError = true) }
        }
      }
    }

  val exportFinanceTxCsvLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
      if (uri != null) {
        scope.launch {
          runCatching {
            val content = financeViewModel.buildFilteredTransactionsCsv(settings.currency)
            writeUriText(context, uri, content)
          }.onSuccess {
            viewModel.emitMessage("Transactions CSV exported")
          }.onFailure {
            viewModel.emitMessage("Failed to export transactions CSV", isError = true)
          }
        }
      }
    }

  val exportFinanceSummaryCsvLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
      if (uri != null) {
        scope.launch {
          runCatching {
            val content = financeViewModel.buildMonthlySummaryCsv(settings.currency)
            writeUriText(context, uri, content)
          }.onSuccess {
            viewModel.emitMessage("Monthly summary CSV exported")
          }.onFailure {
            viewModel.emitMessage("Failed to export monthly summary CSV", isError = true)
          }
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

  val activeNavItems = if (isFinanceMode) FinanceNavItems else TopNavItems

  val darkTheme =
    when (settings.themePreference) {
      ThemePreference.SYSTEM -> isSystemInDarkTheme()
      ThemePreference.LIGHT -> false
      ThemePreference.DARK -> true
    }

  StockSaleTheme(darkTheme = darkTheme, dynamicColor = settings.useDynamicColor) {
    val semantic = LocalSemanticColors.current
    val scheme = MaterialTheme.colorScheme

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
      val useNavRail = maxWidth >= 600.dp

      Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = scheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
          Column {
            TopAppBar(
              colors =
                TopAppBarDefaults.topAppBarColors(
                  containerColor = scheme.surfaceContainerLowest,
                  titleContentColor = scheme.onSurface,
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
                  shape = RoundedCornerShape(6.dp),
                  color = semantic.mutedSurface,
                  border = BorderStroke(1.dp, semantic.cardBorder),
                  modifier = Modifier.padding(end = 4.dp),
                ) {
                  Text(
                    text = "${settings.currency.code} · ${settings.currency.symbol}",
                    style = LedgerNumberSmall,
                    color = scheme.onSurface,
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
            if (currentRoute != Routes.SETTINGS) {
              WorkspaceSwitcherStrip(
                isFinanceMode = isFinanceMode,
                onSelectShop = {
                  if (isFinanceMode) navigateTab(Routes.SNAPSHOT)
                },
                onSelectFinance = {
                  if (!isFinanceMode) navigateTab(Routes.FINANCE_SUMMARY)
                },
              )
            }
            HorizontalDivider(color = semantic.cardBorder)
          }
        },
        floatingActionButton = {
          if (isFinanceMode && currentRoute != Routes.SETTINGS) {
            FloatingActionButton(
              onClick = {
                editingTx = null
                showQuickAddTx = true
              },
              shape = CircleShape,
              containerColor = scheme.primary,
              contentColor = scheme.onPrimary,
              modifier = Modifier.testTag("finance_quick_add_fab"),
            ) {
              Icon(Icons.Rounded.Add, contentDescription = "Quick Add Transaction")
            }
          }
        },
        bottomBar = {
          if (!useNavRail && currentRoute != Routes.SETTINGS) {
            Column {
              HorizontalDivider(color = semantic.cardBorder)
              NavigationBar(
                containerColor = scheme.surfaceContainerLowest,
                tonalElevation = 0.dp,
                windowInsets = WindowInsets.navigationBars,
              ) {
                activeNavItems.forEach { item ->
                  val selected = currentRoute == item.route
                  val badgeCount =
                    when (item.route) {
                      Routes.SELL -> sellState.totalUnitsInCart
                      Routes.SNAPSHOT -> alertItems.size
                      Routes.FINANCE_RECURRING -> financeRecurringRules.count { it.active }
                      else -> 0
                    }
                  NavigationBarItem(
                    selected = selected,
                    onClick = { navigateTab(item.route) },
                    colors =
                      NavigationBarItemDefaults.colors(
                        selectedIconColor = scheme.onSurface,
                        selectedTextColor = scheme.onSurface,
                        indicatorColor = semantic.mutedSurface,
                        unselectedIconColor = scheme.onSurfaceVariant,
                        unselectedTextColor = scheme.onSurfaceVariant,
                      ),
                    icon = {
                      NavBadgeIcon(
                        icon = if (selected) item.selectedIcon else item.unselectedIcon,
                        contentDescription = item.label,
                        badgeCount = badgeCount,
                      )
                    },
                    label = { Text(item.label, maxLines = 1) },
                    modifier = Modifier.testTag(item.testTag),
                  )
                }
              }
            }
          }
        },
      ) { innerPadding ->
        Row(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
          if (useNavRail && currentRoute != Routes.SETTINGS) {
            NavigationRail(
              containerColor = scheme.surfaceContainerLowest,
            ) {
              activeNavItems.forEach { item ->
                val selected = currentRoute == item.route
                val badgeCount =
                  when (item.route) {
                    Routes.SELL -> sellState.totalUnitsInCart
                    Routes.SNAPSHOT -> alertItems.size
                    Routes.FINANCE_RECURRING -> financeRecurringRules.count { it.active }
                    else -> 0
                  }
                NavigationRailItem(
                  selected = selected,
                  onClick = { navigateTab(item.route) },
                  colors =
                    NavigationRailItemDefaults.colors(
                      selectedIconColor = scheme.onSurface,
                      selectedTextColor = scheme.onSurface,
                      indicatorColor = semantic.mutedSurface,
                      unselectedIconColor = scheme.onSurfaceVariant,
                      unselectedTextColor = scheme.onSurfaceVariant,
                    ),
                  icon = {
                    NavBadgeIcon(
                      icon = if (selected) item.selectedIcon else item.unselectedIcon,
                      contentDescription = item.label,
                      badgeCount = badgeCount,
                    )
                  },
                  label = { Text(item.label, maxLines = 1) },
                  modifier = Modifier.testTag(item.testTag),
                )
              }
            }
          }

          Box(modifier = Modifier.weight(1f).fillMaxSize()) {
            NavHost(
              navController = navController,
              startDestination = Routes.SNAPSHOT,
              modifier = Modifier.fillMaxSize(),
            ) {
              composable(Routes.SNAPSHOT) {
                DashboardScreen(
                  snapshot = snapshot,
                  alertItems = alertItems,
                  existingCategories = inventoryUiState.categories,
                  period = period,
                  granularity = granularity,
                  settings = settings,
                  onSelectPeriod = viewModel::setSnapshotPeriod,
                  onSelectGranularity = viewModel::setTrendGranularity,
                  onSelectCurrency = viewModel::updateCurrency,
                  onAddItem = viewModel::addItem,
                  onDismissOnboarding = { viewModel.setOnboardingDismissed(true) },
                  onNavigateToInventoryWithStatus = { status ->
                    viewModel.setInventoryStatus(status)
                    navigateTab(Routes.INVENTORY)
                  },
                  onNavigateToSell = { navigateTab(Routes.SELL) },
                  onNavigateToPricing = { navigateTab(Routes.PRICING) },
                  onLoadSampleCatalog = viewModel::loadSampleCatalog,
                  onRestockItem = viewModel::restockItem,
                  onNavigateToFinance = { navigateTab(Routes.FINANCE_SUMMARY) },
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
                  onSortSelect = viewModel::setInventorySort,
                  onAddItem = viewModel::addItem,
                  onUpdateItem = viewModel::updateItem,
                  onDeleteItem = viewModel::deleteItem,
                  onAdjustStock = viewModel::adjustStock,
                  onRestockItem = viewModel::restockItem,
                  onOpenPricingForItem = { item ->
                    viewModel.loadItemIntoPricing(item)
                    navigateTab(Routes.PRICING)
                  },
                  onQuickSellItem = { item ->
                    viewModel.addItemToCart(item)
                    navigateTab(Routes.SELL)
                  },
                  onLoadSampleCatalog = viewModel::loadSampleCatalog,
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
                  onSetLineQuantity = viewModel::setCartLineQuantity,
                  onClearCart = viewModel::clearCart,
                  onDiscountChange = viewModel::setSellDiscountInput,
                  onCashTenderedChange = viewModel::setSellCashTenderedInput,
                  onPaymentMethodSelect = viewModel::setSellPaymentMethod,
                  onNoteChange = viewModel::setSellNote,
                  onCustomerNameChange = viewModel::setSellCustomerName,
                  onCustomerContactChange = viewModel::setSellCustomerContact,
                  onDocumentKindSelect = viewModel::setSellDocumentKind,
                  onCompleteSale = viewModel::completeSale,
                  onNavigateToInventory = { navigateTab(Routes.INVENTORY) },
                )
              }

              composable(Routes.PRICING) {
                PricingScreen(
                  uiState = pricingUiState,
                  allItems = allItems,
                  existingCategories = inventoryUiState.categories,
                  settings = settings,
                  onModeSelect = viewModel::setPricingMode,
                  onUnitCostChange = viewModel::setPricingUnitCost,
                  onExtraCostChange = viewModel::setPricingExtraCost,
                  onTargetPercentChange = viewModel::setPricingTargetPercent,
                  onManualSellPriceChange = viewModel::setPricingManualSellPrice,
                  onPaymentFeePercentChange = viewModel::setPricingPaymentFeePercent,
                  onFixedFeeChange = viewModel::setPricingFixedFee,
                  onIncludeTaxChange = viewModel::setPricingIncludeTax,
                  onRoundingRuleSelect = viewModel::setPricingRoundingRule,
                  onBatchUnitsChange = viewModel::setPricingBatchUnits,
                  onBatchOverheadChange = viewModel::setPricingBatchOverhead,
                  onSelectInventoryItem = viewModel::loadItemIntoPricing,
                  onUnlinkItem = viewModel::unlinkPricingItem,
                  onApplyToLinkedItem = viewModel::applyCalculatedPriceToLinkedItem,
                  onSaveAsNewItem = { name, sku, category, qty, reorder, cost, sell, notes ->
                    viewModel.addItem(name, sku, category, qty, reorder, cost, sell, notes)
                  },
                )
              }

              composable(Routes.HISTORY) {
                HistoryScreen(
                  sales = filteredSales,
                  movements = filteredMovements,
                  searchQuery = historySearchQuery,
                  paymentFilter = historyPaymentFilter,
                  showVoided = historyShowVoided,
                  movementReasonFilter = movementReasonFilter,
                  settings = settings,
                  onSearchQueryChange = viewModel::setHistorySearchQuery,
                  onPaymentFilterSelect = viewModel::setHistoryPaymentFilter,
                  onShowVoidedChange = viewModel::setHistoryShowVoided,
                  onMovementReasonFilterSelect = viewModel::setMovementReasonFilter,
                  onVoidSale = viewModel::voidSale,
                  onOpenDocument = { sale, kind -> viewModel.openReceiptDocument(sale, kind) },
                )
              }

              composable(Routes.FINANCE_SUMMARY) {
                FinanceSummaryScreen(
                  summary = financeMonthSummary,
                  budgetAllocation = financeBudgetAllocation,
                  cashFlowSeries = financeCashFlowSeries,
                  currency = settings.currency,
                  isSignedIn = currentUser != null,
                  isSyncing = financeSyncState.isSyncing,
                  onPreviousMonth = { financeViewModel.shiftMonth(-1) },
                  onNextMonth = { financeViewModel.shiftMonth(1) },
                  onOpenQuickAdd = {
                    editingTx = null
                    showQuickAddTx = true
                  },
                  onLoadSampleData = financeViewModel::loadSampleFinanceData,
                  onNavigateToBudget = { navigateTab(Routes.FINANCE_BUDGET) },
                  onOpenExportDialog = { showFinanceExportDialog = true },
                  onOpenCloudSync = { showCloudSyncDialog = true },
                )
              }

              composable(Routes.FINANCE_BUDGET) {
                FinanceBudgetScreen(
                  allocation = financeBudgetAllocation,
                  currency = settings.currency,
                  onPreviousMonth = { financeViewModel.shiftMonth(-1) },
                  onNextMonth = { financeViewModel.shiftMonth(1) },
                  onSaveBudget = financeViewModel::saveMonthlyBudget,
                )
              }

              composable(Routes.FINANCE_LEDGER) {
                FinanceLedgerScreen(
                  monthKey = selectedMonthKey,
                  accounts = financeAccounts,
                  transactions = financeFilteredTxs,
                  filters = financeLedgerFilters,
                  currency = settings.currency,
                  onPreviousMonth = { financeViewModel.shiftMonth(-1) },
                  onNextMonth = { financeViewModel.shiftMonth(1) },
                  onSearchChange = financeViewModel::setSearchQuery,
                  onSelectTypeFilter = financeViewModel::setTypeFilter,
                  onSelectBucketFilter = financeViewModel::setBucketFilter,
                  onSelectAccountFilter = financeViewModel::setAccountFilter,
                  onToggleMonthScope = financeViewModel::setMonthScopedFilter,
                  onSaveAccount = { accId, name, type, balance ->
                    financeViewModel.upsertAccount(accId, name, type, balance)
                  },
                  onDeleteAccount = financeViewModel::deleteAccount,
                  onEditTransaction = { tx ->
                    editingTx = tx
                    showQuickAddTx = true
                  },
                  onOpenQuickAdd = {
                    editingTx = null
                    showQuickAddTx = true
                  },
                  onOpenExportDialog = { showFinanceExportDialog = true },
                )
              }

              composable(Routes.FINANCE_RECURRING) {
                FinanceRecurringScreen(
                  rules = financeRecurringRules,
                  accounts = financeAccounts,
                  currency = settings.currency,
                  onProcessDueNow = financeViewModel::processDueRecurringNow,
                  onSaveRule = { ruleId, title, amt, type, cat, bucket, accId, toAccId, freq, due, notes ->
                    financeViewModel.saveRecurringRule(
                      ruleId = ruleId,
                      title = title,
                      amountCents = amt,
                      txType = type,
                      category = cat,
                      bucket = bucket,
                      accountId = accId,
                      toAccountId = toAccId,
                      frequency = freq,
                      nextDueDateMillis = due,
                      notes = notes,
                    )
                  },
                  onToggleActive = financeViewModel::toggleRecurringActive,
                  onDeleteRule = financeViewModel::deleteRecurringRule,
                )
              }

              composable(Routes.SETTINGS) {
                val dateTag = remember { SimpleDateFormat("yyyyMMdd", Locale.US).format(Date()) }
                SettingsScreen(
                  settings = settings,
                  onSelectCurrency = viewModel::updateCurrency,
                  onUpdateTaxSettings = viewModel::updateTaxSettings,
                  onUpdateDynamicColor = viewModel::updateDynamicColor,
                  onSelectThemePreference = viewModel::updateThemePreference,
                  onExportJsonBackup = { exportJsonLauncher.launch("katundu_backup_$dateTag.json") },
                  onImportJsonBackup = { importJsonLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
                  onExportInventoryCsv = { exportInventoryCsvLauncher.launch("katundu_items_$dateTag.csv") },
                  onExportSalesCsv = { exportSalesCsvLauncher.launch("katundu_sales_$dateTag.csv") },
                  onExportMovementsCsv = { exportMovementsCsvLauncher.launch("katundu_movements_$dateTag.csv") },
                  onImportInventoryCsv = { importInventoryCsvLauncher.launch(arrayOf("text/csv", "text/comma-separated-values", "text/plain", "*/*")) },
                  onLoadSampleCatalog = viewModel::loadSampleCatalog,
                  onClearAllData = viewModel::clearAllData,
                  signedInEmail = currentUser?.email ?: currentUser?.displayName,
                  isCloudSyncing = financeSyncState.isSyncing,
                  onSyncNow = financeViewModel::syncNow,
                  onToggleCloudSync = financeViewModel::setCloudSyncEnabled,
                  onAuthSuccess = {
                    financeViewModel.setCloudSyncEnabled(true)
                    viewModel.emitMessage("Signed in to Google Cloud Sync")
                  },
                  onAuthError = { msg -> viewModel.emitMessage(msg, isError = true) },
                  onSignOutComplete = {
                    financeViewModel.stopCloudObserverBeforeSignOut()
                    viewModel.emitMessage("Signed out of Cloud Sync")
                  },
                  onClearFinanceData = financeViewModel::clearAllFinanceData,
                  onUpdateBusinessProfile = viewModel::updateBusinessProfile,
                )
              }
            }

            if (showQuickAddTx) {
              QuickAddTransactionDialog(
                accounts = financeAccounts,
                currency = settings.currency,
                existingTx = editingTx,
                onDismiss = {
                  showQuickAddTx = false
                  editingTx = null
                },
                onSave = { amt, date, type, cat, bucket, accId, toAccId, notes, receipt, repeatFreq ->
                  val existing = editingTx
                  if (existing == null) {
                    financeViewModel.logTransaction(
                      amountCents = amt,
                      dateMillis = date,
                      txType = type,
                      category = cat,
                      bucket = bucket,
                      accountId = accId,
                      toAccountId = toAccId,
                      notes = notes,
                      receiptPath = receipt,
                      alsoCreateRecurringFrequency = repeatFreq,
                      onSuccessCallback = { showQuickAddTx = false },
                    )
                  } else {
                    financeViewModel.updateTransaction(
                      txId = existing.id,
                      amountCents = amt,
                      dateMillis = date,
                      txType = type,
                      category = cat,
                      bucket = bucket,
                      accountId = accId,
                      toAccountId = toAccId,
                      notes = notes,
                      receiptPath = receipt,
                      onSuccessCallback = {
                        showQuickAddTx = false
                        editingTx = null
                      },
                    )
                  }
                },
                onDelete =
                  editingTx?.let { existing ->
                    {
                      financeViewModel.deleteTransaction(existing.id)
                      showQuickAddTx = false
                      editingTx = null
                    }
                  },
              )
            }

            if (showFinanceExportDialog) {
              val dateTag = remember { SimpleDateFormat("yyyyMMdd", Locale.US).format(Date()) }
              FinanceExportDialog(
                monthLabel = financeMonthSummary.monthLabel,
                filteredCount = financeFilteredTxs.size,
                onDismiss = { showFinanceExportDialog = false },
                onExportFilteredTransactions = {
                  exportFinanceTxCsvLauncher.launch("katundu_finance_tx_$dateTag.csv")
                },
                onExportMonthlySummary = {
                  exportFinanceSummaryCsvLauncher.launch("katundu_finance_summary_$selectedMonthKey.csv")
                },
              )
            }

            if (showCloudSyncDialog) {
              AlertDialog(
                onDismissRequest = { showCloudSyncDialog = false },
                shape = RoundedCornerShape(12.dp),
                containerColor = scheme.surfaceContainerLowest,
                title = { Text("Cloud Sync & Backup", style = MaterialTheme.typography.titleLarge) },
                text = {
                  CloudSyncCard(
                    signedInEmail = currentUser?.email ?: currentUser?.displayName,
                    cloudSyncEnabled = settings.cloudSyncEnabled,
                    isSyncing = financeSyncState.isSyncing,
                    lastSyncedAtMillis = settings.lastSyncedAtMillis,
                    onSyncNow = financeViewModel::syncNow,
                    onToggleCloudSync = financeViewModel::setCloudSyncEnabled,
                    onAuthSuccess = {
                      financeViewModel.setCloudSyncEnabled(true)
                      viewModel.emitMessage("Signed in to Google Cloud Sync")
                    },
                    onAuthError = { msg -> viewModel.emitMessage(msg, isError = true) },
                    onSignOutComplete = {
                      financeViewModel.stopCloudObserverBeforeSignOut()
                      viewModel.emitMessage("Signed out of Cloud Sync")
                    },
                  )
                },
                confirmButton = {
                  TextButton(onClick = { showCloudSyncDialog = false }) { Text("Done") }
                },
              )
            }

            activeReceiptDocument?.let { doc ->
              ReceiptInvoiceDialog(
                saleWithLines = doc.saleWithLines,
                settings = settings,
                initialKind = doc.kind,
                justCompletedSale = doc.justCompletedSale,
                onSaveBusinessProfile = viewModel::updateBusinessProfile,
                onNotify = viewModel::emitMessage,
                onDismiss = viewModel::dismissReceiptDocument,
              )
            }

            androidx.compose.animation.AnimatedVisibility(
              visible = activeFeedback != null,
              enter = slideInVertically { -it } + fadeIn(),
              exit = slideOutVertically { -it } + fadeOut(),
              modifier =
                Modifier.align(Alignment.TopCenter)
                  .padding(horizontal = 16.dp, vertical = 10.dp)
                  .widthIn(max = 520.dp),
            ) {
              activeFeedback?.let { feedback ->
                ShadcnFloatingToast(
                  feedback = feedback,
                  onAction = viewModel::triggerFeedbackAction,
                  onDismiss = viewModel::dismissFeedback,
                )
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun WorkspaceSwitcherStrip(
  isFinanceMode: Boolean,
  onSelectShop: () -> Unit,
  onSelectFinance: () -> Unit,
) {
  val scheme = MaterialTheme.colorScheme
  val semantic = LocalSemanticColors.current
  Surface(
    color = scheme.surfaceContainerLowest,
    modifier = Modifier.fillMaxWidth(),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      WorkspaceModePill(
        label = "Shop & Stock",
        icon = Icons.Rounded.Storefront,
        selected = !isFinanceMode,
        onClick = onSelectShop,
        modifier = Modifier.weight(1f).testTag("workspace_shop_button"),
      )
      WorkspaceModePill(
        label = "Personal Finance",
        icon = Icons.Rounded.AccountBalanceWallet,
        selected = isFinanceMode,
        onClick = onSelectFinance,
        modifier = Modifier.weight(1f).testTag("workspace_finance_button"),
      )
    }
  }
}

@Composable
private fun WorkspaceModePill(
  label: String,
  icon: ImageVector,
  selected: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val scheme = MaterialTheme.colorScheme
  val semantic = LocalSemanticColors.current
  Surface(
    onClick = onClick,
    modifier = modifier,
    shape = RoundedCornerShape(8.dp),
    color = if (selected) scheme.primary else semantic.mutedSurface,
    border = BorderStroke(1.dp, if (selected) scheme.primary else semantic.cardBorder),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
      horizontalArrangement = Arrangement.Center,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = if (selected) scheme.onPrimary else scheme.onSurfaceVariant,
        modifier = Modifier.size(16.dp),
      )
      Spacer(Modifier.width(6.dp))
      Text(
        text = label,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
        color = if (selected) scheme.onPrimary else scheme.onSurfaceVariant,
        maxLines = 1,
      )
    }
  }
}

@Composable
private fun ShadcnFloatingToast(
  feedback: UiFeedback,
  onAction: () -> Unit,
  onDismiss: () -> Unit,
) {
  val scheme = MaterialTheme.colorScheme
  val semantic = LocalSemanticColors.current
  val (container, border, iconTint, icon) =
    when (feedback.tone) {
      FeedbackTone.SUCCESS ->
        Quadruple(scheme.surfaceContainerLowest, semantic.inStockBorder, semantic.inStock, Icons.Rounded.CheckCircle)
      FeedbackTone.ERROR ->
        Quadruple(semantic.outOfStockContainer, semantic.outOfStockBorder, semantic.outOfStock, Icons.Rounded.ErrorOutline)
      FeedbackTone.INFO ->
        Quadruple(scheme.surfaceContainerLowest, semantic.cardBorder, scheme.onSurfaceVariant, Icons.Rounded.Info)
    }

  Surface(
    shape = RoundedCornerShape(10.dp),
    color = container,
    border = BorderStroke(1.dp, border),
    shadowElevation = 2.dp,
    modifier = Modifier.fillMaxWidth().testTag("floating_toast_banner"),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = iconTint,
        modifier = Modifier.size(18.dp),
      )
      Text(
        text = feedback.message,
        style = MaterialTheme.typography.bodyMedium,
        fontWeight = FontWeight.Medium,
        color = scheme.onSurface,
        modifier = Modifier.weight(1f),
      )
      if (feedback.actionLabel != null) {
        TextButton(
          onClick = onAction,
          modifier = Modifier.testTag("floating_toast_action"),
        ) {
          Text(feedback.actionLabel, fontWeight = FontWeight.SemiBold)
        }
      }
      IconButton(
        onClick = onDismiss,
        modifier = Modifier.size(36.dp).testTag("floating_toast_dismiss"),
      ) {
        Icon(
          imageVector = Icons.Rounded.Close,
          contentDescription = "Dismiss notification",
          tint = scheme.onSurfaceVariant,
          modifier = Modifier.size(16.dp),
        )
      }
    }
  }
}

private data class Quadruple<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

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
