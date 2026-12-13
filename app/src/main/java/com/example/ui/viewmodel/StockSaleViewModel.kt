package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.AppDatabase
import com.example.data.local.InventoryItemEntity
import com.example.data.local.SaleWithLineItems
import com.example.data.local.SettingsStore
import com.example.data.local.StockMovementEntity
import com.example.data.repository.StockSaleRepository
import com.example.domain.model.AppSettings
import com.example.domain.model.CartLine
import com.example.domain.model.CurrencyOption
import com.example.domain.model.DocumentKind
import com.example.domain.model.FeedbackTone
import com.example.domain.model.InventorySortOption
import com.example.domain.model.MoneyFormat
import com.example.domain.model.MovementReason
import com.example.domain.model.PaymentBreakdown
import com.example.domain.model.PaymentMethod
import com.example.domain.model.PriceRoundingRule
import com.example.domain.model.PricingCalculator
import com.example.domain.model.PricingCalculatorInput
import com.example.domain.model.PricingCalculatorResult
import com.example.domain.model.PricingMode
import com.example.domain.model.ProfitSnapshot
import com.example.domain.model.SnapshotPeriod
import com.example.domain.model.StockStatus
import com.example.domain.model.ThemePreference
import com.example.domain.model.TopItemStat
import com.example.domain.model.TrendBucket
import com.example.domain.model.TrendGranularity
import com.example.domain.model.UiFeedback
import java.util.Calendar
import kotlin.math.abs
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class InventoryUiState(
  val items: List<InventoryItemEntity> = emptyList(),
  val categories: List<String> = emptyList(),
  val searchQuery: String = "",
  val selectedCategory: String? = null,
  val selectedStatus: StockStatus? = null,
  val sortOption: InventorySortOption = InventorySortOption.RECENT,
  val totalUnits: Int = 0,
  val totalCostCents: Long = 0L,
  val totalRetailCents: Long = 0L,
)

data class SellUiState(
  val cartLines: List<CartLine> = emptyList(),
  val discountInput: String = "",
  val cashTenderedInput: String = "",
  val paymentMethod: PaymentMethod = PaymentMethod.CASH,
  val note: String = "",
  val customerName: String = "",
  val customerContact: String = "",
  val documentKind: DocumentKind = DocumentKind.RECEIPT,
  val searchQuery: String = "",
  val isSubmitting: Boolean = false,
) {
  val subtotalCents: Long
    get() = cartLines.sumOf { it.lineTotalCents }

  val totalCostCents: Long
    get() = cartLines.sumOf { it.lineCostCents }

  val parsedDiscountCents: Long
    get() = (MoneyFormat.parseCentsOrNull(discountInput) ?: 0L).coerceAtMost(subtotalCents)

  val totalCents: Long
    get() = (subtotalCents - parsedDiscountCents).coerceAtLeast(0L)

  val parsedCashTenderedCents: Long?
    get() = MoneyFormat.parseCentsOrNull(cashTenderedInput)

  val changeDueCents: Long?
    get() = parsedCashTenderedCents?.let { it - totalCents }

  val estimatedProfitCents: Long
    get() = totalCents - totalCostCents

  val estimatedMarginPercent: Double
    get() = MoneyFormat.calculateMarginPercent(totalCents, totalCostCents)

  val totalUnitsInCart: Int
    get() = cartLines.sumOf { it.quantity }
}

data class PricingUiState(
  val linkedItemId: Long? = null,
  val linkedItemName: String? = null,
  val mode: PricingMode = PricingMode.TARGET_MARGIN,
  val unitCostInput: String = "50.00",
  val extraUnitCostInput: String = "",
  val targetPercentInput: String = "35",
  val manualSellPriceInput: String = "80.00",
  val paymentFeePercentInput: String = "0",
  val fixedFeeInput: String = "",
  val includeTax: Boolean = false,
  val roundingRule: PriceRoundingRule = PriceRoundingRule.EXACT,
  val batchUnitsInput: String = "10",
  val batchOverheadInput: String = "",
  val result: PricingCalculatorResult = PricingCalculator.calculate(PricingCalculatorInput()),
)

data class ActiveReceiptDocument(
  val saleWithLines: SaleWithLineItems,
  val kind: DocumentKind,
  val justCompletedSale: Boolean = false,
)

class StockSaleViewModel(application: Application) : AndroidViewModel(application) {
  private val repository: StockSaleRepository

  init {
    val db = AppDatabase.getInstance(application)
    val settingsStore = SettingsStore(application)
    repository = StockSaleRepository(db, settingsStore)
  }

  private val _activeFeedback = MutableStateFlow<UiFeedback?>(null)
  val activeFeedback: StateFlow<UiFeedback?> = _activeFeedback.asStateFlow()
  private val _activeReceiptDocument = MutableStateFlow<ActiveReceiptDocument?>(null)
  val activeReceiptDocument: StateFlow<ActiveReceiptDocument?> = _activeReceiptDocument.asStateFlow()
  private var feedbackDismissJob: Job? = null
  private var feedbackSequence = 0L
  private var pendingFeedbackAction: (() -> Unit)? = null

  private fun showFeedback(
    message: String,
    tone: FeedbackTone = FeedbackTone.INFO,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    durationMs: Long = if (tone == FeedbackTone.ERROR) 3400L else 2000L,
  ) {
    feedbackDismissJob?.cancel()
    val id = ++feedbackSequence
    pendingFeedbackAction = onAction
    _activeFeedback.value =
      UiFeedback(
        id = id,
        message = message,
        tone = tone,
        actionLabel = actionLabel,
      )
    feedbackDismissJob =
      viewModelScope.launch {
        delay(durationMs)
        if (_activeFeedback.value?.id == id) {
          _activeFeedback.value = null
          pendingFeedbackAction = null
        }
      }
  }

  fun dismissFeedback() {
    feedbackDismissJob?.cancel()
    _activeFeedback.value = null
    pendingFeedbackAction = null
  }

  fun triggerFeedbackAction() {
    val action = pendingFeedbackAction
    dismissFeedback()
    action?.invoke()
  }

  val settings: StateFlow<AppSettings> =
    repository.settingsFlow.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5000),
      initialValue = AppSettings(),
    )

  val allItems: StateFlow<List<InventoryItemEntity>> =
    repository.allItems.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5000),
      initialValue = emptyList(),
    )

  val allSales: StateFlow<List<SaleWithLineItems>> =
    repository.allSales.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5000),
      initialValue = emptyList(),
    )

  val allMovements: StateFlow<List<StockMovementEntity>> =
    repository.allMovements.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5000),
      initialValue = emptyList(),
    )

  // Inventory Filters & Sort
  private val _invSearchQuery = MutableStateFlow("")
  private val _invSelectedCategory = MutableStateFlow<String?>(null)
  private val _invSelectedStatus = MutableStateFlow<StockStatus?>(null)
  private val _invSortOption = MutableStateFlow(InventorySortOption.RECENT)

  val inventoryUiState: StateFlow<InventoryUiState> =
    combine(allItems, _invSearchQuery, _invSelectedCategory, _invSelectedStatus, _invSortOption) {
      items,
      query,
      category,
      status,
      sortOption ->
      val categories = items.map { it.category }.distinct().sorted()
      val q = query.trim().lowercase()
      val filtered =
        items.filter { item ->
          val matchesQuery =
            q.isEmpty() ||
              item.name.lowercase().contains(q) ||
              item.sku.lowercase().contains(q) ||
              item.category.lowercase().contains(q)
          val matchesCat = category == null || item.category.equals(category, ignoreCase = true)
          val itemStatus = StockStatus.fromCounts(item.quantity, item.reorderLevel)
          val matchesStatus = status == null || itemStatus == status
          matchesQuery && matchesCat && matchesStatus
        }
      val sorted =
        when (sortOption) {
          InventorySortOption.RECENT -> filtered.sortedByDescending { it.updatedAt }
          InventorySortOption.LOW_STOCK -> filtered.sortedWith(compareBy<InventoryItemEntity> { it.quantity }.thenBy { it.name.lowercase() })
          InventorySortOption.NAME -> filtered.sortedBy { it.name.lowercase() }
          InventorySortOption.VALUE -> filtered.sortedByDescending { it.sellPriceCents * it.quantity }
          InventorySortOption.MARGIN ->
            filtered.sortedByDescending {
              MoneyFormat.calculateMarginPercent(it.sellPriceCents, it.costCents)
            }
        }
      InventoryUiState(
        items = sorted,
        categories = categories,
        searchQuery = query,
        selectedCategory = category,
        selectedStatus = status,
        sortOption = sortOption,
        totalUnits = sorted.sumOf { it.quantity },
        totalCostCents = sorted.sumOf { it.costCents * it.quantity },
        totalRetailCents = sorted.sumOf { it.sellPriceCents * it.quantity },
      )
    }.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5000),
      initialValue = InventoryUiState(),
    )

  // Dashboard / Snapshot State
  private val _snapshotPeriod = MutableStateFlow(SnapshotPeriod.THIRTY_DAYS)
  val snapshotPeriod: StateFlow<SnapshotPeriod> = _snapshotPeriod.asStateFlow()

  private val _trendGranularity = MutableStateFlow(TrendGranularity.DAILY)
  val trendGranularity: StateFlow<TrendGranularity> = _trendGranularity.asStateFlow()

  val profitSnapshot: StateFlow<ProfitSnapshot> =
    combine(allItems, allSales, _snapshotPeriod, _trendGranularity) {
      items,
      sales,
      period,
      granularity ->
      computeSnapshot(items, sales, period, granularity)
    }.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5000),
      initialValue = ProfitSnapshot(),
    )

  val alertItems: StateFlow<List<InventoryItemEntity>> =
    allItems
      .combine(_snapshotPeriod) { items, _ ->
        items
          .filter { StockStatus.fromCounts(it.quantity, it.reorderLevel) != StockStatus.IN_STOCK }
          .sortedWith(compareBy<InventoryItemEntity> { it.quantity }.thenBy { it.name })
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList(),
      )

  // Sell Cart State
  private val _sellState = MutableStateFlow(SellUiState())
  val sellState: StateFlow<SellUiState> =
    combine(_sellState, allItems) { state, items ->
      val itemMap = items.associateBy { it.id }
      val syncedCart =
        state.cartLines.mapNotNull { line ->
          val live = itemMap[line.itemId] ?: return@mapNotNull null
          if (live.quantity <= 0) return@mapNotNull null
          line.copy(
            itemName = live.name,
            itemSku = live.sku,
            unitSellPriceCents = live.sellPriceCents,
            unitCostCents = live.costCents,
            availableQuantity = live.quantity,
            quantity = line.quantity.coerceAtMost(live.quantity),
          )
        }
      state.copy(cartLines = syncedCart)
    }.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5000),
      initialValue = SellUiState(),
    )

  // History Filters
  private val _movementReasonFilter = MutableStateFlow<MovementReason?>(null)
  val movementReasonFilter: StateFlow<MovementReason?> = _movementReasonFilter.asStateFlow()

  private val _historySearchQuery = MutableStateFlow("")
  val historySearchQuery: StateFlow<String> = _historySearchQuery.asStateFlow()

  private val _historyPaymentFilter = MutableStateFlow<PaymentMethod?>(null)
  val historyPaymentFilter: StateFlow<PaymentMethod?> = _historyPaymentFilter.asStateFlow()

  private val _historyShowVoided = MutableStateFlow(true)
  val historyShowVoided: StateFlow<Boolean> = _historyShowVoided.asStateFlow()

  val filteredSales: StateFlow<List<SaleWithLineItems>> =
    combine(allSales, _historySearchQuery, _historyPaymentFilter, _historyShowVoided) {
      sales,
      query,
      paymentFilter,
      showVoided ->
      val q = query.trim().lowercase()
      sales.filter { sw ->
        val s = sw.sale
        val matchesVoid = showVoided || !s.isVoided
        val matchesPayment = paymentFilter == null || s.paymentMethod.equals(paymentFilter.code, ignoreCase = true)
        val matchesQuery =
          q.isEmpty() ||
            s.saleNumber.lowercase().contains(q) ||
            s.customerName.lowercase().contains(q) ||
            s.customerContact.lowercase().contains(q) ||
            s.note.lowercase().contains(q) ||
            sw.lineItems.any { it.itemNameSnapshot.lowercase().contains(q) || it.itemSkuSnapshot.lowercase().contains(q) }
        matchesVoid && matchesPayment && matchesQuery
      }
    }.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5000),
      initialValue = emptyList(),
    )

  val filteredMovements: StateFlow<List<StockMovementEntity>> =
    combine(allMovements, _movementReasonFilter, _historySearchQuery) { movements, reason, query ->
      val q = query.trim().lowercase()
      movements.filter { m ->
        val matchesReason = reason == null || m.reason == reason.code
        val matchesQuery =
          q.isEmpty() ||
            m.itemNameSnapshot.lowercase().contains(q) ||
            m.note.lowercase().contains(q)
        matchesReason && matchesQuery
      }
    }.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5000),
      initialValue = emptyList(),
    )

  // Interactive Pricing Calculator State
  private val _pricingInputState = MutableStateFlow(PricingUiState())
  val pricingUiState: StateFlow<PricingUiState> =
    combine(_pricingInputState, settings, allItems) { state, appSettings, items ->
      val linkedItem = state.linkedItemId?.let { id -> items.firstOrNull { it.id == id } }
      val calcInput =
        PricingCalculatorInput(
          mode = state.mode,
          unitCostCents = MoneyFormat.parseCentsOrNull(state.unitCostInput) ?: 0L,
          extraUnitCostCents = MoneyFormat.parseCentsOrNull(state.extraUnitCostInput) ?: 0L,
          targetPercentBps = MoneyFormat.parseTaxRateBpsOrNull(state.targetPercentInput) ?: 0,
          manualSellPriceCents = MoneyFormat.parseCentsOrNull(state.manualSellPriceInput) ?: 0L,
          paymentFeeBps = MoneyFormat.parseTaxRateBpsOrNull(state.paymentFeePercentInput) ?: 0,
          fixedFeeCents = MoneyFormat.parseCentsOrNull(state.fixedFeeInput) ?: 0L,
          includeTax = state.includeTax,
          taxRateBps = appSettings.taxRateBps,
          taxInclusive = appSettings.taxInclusive,
          roundingRule = state.roundingRule,
          batchUnits = state.batchUnitsInput.toIntOrNull()?.coerceAtLeast(1) ?: 1,
          batchOverheadCents = MoneyFormat.parseCentsOrNull(state.batchOverheadInput) ?: 0L,
        )
      state.copy(
        linkedItemId = linkedItem?.id,
        linkedItemName = linkedItem?.name,
        result = PricingCalculator.calculate(calcInput),
      )
    }.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5000),
      initialValue = PricingUiState(),
    )

  fun observeMovementsForItem(itemId: Long): Flow<List<StockMovementEntity>> =
    repository.observeMovementsForItem(itemId)

  // Inventory Filter Actions
  fun setInventorySearch(query: String) {
    _invSearchQuery.value = query
  }

  fun setInventoryCategory(category: String?) {
    _invSelectedCategory.value = category
  }

  fun setInventoryStatus(status: StockStatus?) {
    _invSelectedStatus.value = status
  }

  fun setInventorySort(sort: InventorySortOption) {
    _invSortOption.value = sort
  }

  // Dashboard Actions
  fun setSnapshotPeriod(period: SnapshotPeriod) {
    _snapshotPeriod.value = period
  }

  fun setTrendGranularity(granularity: TrendGranularity) {
    _trendGranularity.value = granularity
  }

  // History Filter Actions
  fun setMovementReasonFilter(reason: MovementReason?) {
    _movementReasonFilter.value = reason
  }

  fun setHistorySearchQuery(query: String) {
    _historySearchQuery.value = query
  }

  fun setHistoryPaymentFilter(method: PaymentMethod?) {
    _historyPaymentFilter.value = method
  }

  fun setHistoryShowVoided(show: Boolean) {
    _historyShowVoided.value = show
  }

  // Inventory CRUD & Adjustments
  fun addItem(
    name: String,
    sku: String,
    category: String,
    initialQuantity: Int,
    reorderLevel: Int,
    costCents: Long,
    sellPriceCents: Long,
    notes: String,
    quiet: Boolean = false,
  ) {
    viewModelScope.launch {
      runCatching {
        repository.addItem(
          name = name,
          sku = sku,
          category = category,
          initialQuantity = initialQuantity,
          reorderLevel = reorderLevel,
          costCents = costCents,
          sellPriceCents = sellPriceCents,
          notes = notes,
        )
      }.onSuccess {
        if (!quiet) {
          val unitLabel = if (initialQuantity == 1) "1 unit" else "$initialQuantity units"
          showFeedback("Added \"$name\" ($unitLabel)", FeedbackTone.SUCCESS)
        }
      }.onFailure { err ->
        showFeedback(err.message ?: "Could not add item", FeedbackTone.ERROR)
      }
    }
  }

  fun updateItem(
    itemId: Long,
    name: String,
    sku: String,
    category: String,
    reorderLevel: Int,
    costCents: Long,
    sellPriceCents: Long,
    notes: String,
  ) {
    viewModelScope.launch {
      runCatching {
        repository.updateItemDetails(
          itemId = itemId,
          name = name,
          sku = sku,
          category = category,
          reorderLevel = reorderLevel,
          costCents = costCents,
          sellPriceCents = sellPriceCents,
          notes = notes,
        )
      }.onSuccess {
        showFeedback("Updated \"$name\"", FeedbackTone.SUCCESS)
      }.onFailure { err ->
        showFeedback(err.message ?: "Could not update item", FeedbackTone.ERROR)
      }
    }
  }

  fun deleteItem(item: InventoryItemEntity) {
    viewModelScope.launch {
      runCatching { repository.deleteItem(item.id) }
        .onSuccess { showFeedback("Removed \"${item.name}\"", FeedbackTone.INFO) }
        .onFailure { showFeedback(it.message ?: "Could not remove item", FeedbackTone.ERROR) }
    }
  }

  fun adjustStock(
    itemId: Long,
    delta: Int,
    reason: MovementReason,
    note: String = "",
  ) {
    viewModelScope.launch {
      runCatching {
        repository.adjustStock(itemId = itemId, delta = delta, reason = reason, note = note)
      }.onSuccess {
        // Inline +/-1 taps are confirmed directly on the item card without toast popups.
        // Only surface a brief floating confirmation for explicit multi-unit adjustments.
        if (abs(delta) > 1) {
          val sign = if (delta > 0) "+$delta" else "$delta"
          showFeedback("Stock $sign (${reason.label})", FeedbackTone.SUCCESS)
        }
      }.onFailure { err ->
        showFeedback(err.message ?: "Stock adjustment failed", FeedbackTone.ERROR)
      }
    }
  }

  fun restockItem(
    itemId: Long,
    addedQuantity: Int,
    unitCostCents: Long,
    updateReferenceCost: Boolean,
    note: String,
  ) {
    viewModelScope.launch {
      runCatching {
        repository.restockItem(
          itemId = itemId,
          addedQuantity = addedQuantity,
          unitCostCents = unitCostCents,
          updateReferenceCost = updateReferenceCost,
          note = note,
        )
      }.onSuccess {
        showFeedback("Restocked +$addedQuantity units", FeedbackTone.SUCCESS)
      }.onFailure { err ->
        showFeedback(err.message ?: "Restock failed", FeedbackTone.ERROR)
      }
    }
  }

  // Sell Actions
  fun setSellSearchQuery(query: String) {
    _sellState.update { it.copy(searchQuery = query) }
  }

  fun setSellDiscountInput(input: String) {
    _sellState.update { it.copy(discountInput = input) }
  }

  fun setSellPaymentMethod(method: PaymentMethod) {
    _sellState.update { it.copy(paymentMethod = method) }
  }

  fun setSellNote(note: String) {
    _sellState.update { it.copy(note = note) }
  }

  fun setSellCustomerName(name: String) {
    _sellState.update { it.copy(customerName = name) }
  }

  fun setSellCustomerContact(contact: String) {
    _sellState.update { it.copy(customerContact = contact) }
  }

  fun setSellDocumentKind(kind: DocumentKind) {
    _sellState.update { it.copy(documentKind = kind) }
  }

  fun openReceiptDocument(
    saleWithLines: SaleWithLineItems,
    kind: DocumentKind = DocumentKind.RECEIPT,
    justCompletedSale: Boolean = false,
  ) {
    _activeReceiptDocument.value = ActiveReceiptDocument(
      saleWithLines = saleWithLines,
      kind = kind,
      justCompletedSale = justCompletedSale,
    )
  }

  fun dismissReceiptDocument() {
    _activeReceiptDocument.value = null
  }

  fun addItemToCart(item: InventoryItemEntity) {
    if (item.quantity <= 0) {
      showFeedback("${item.name} is out of stock", FeedbackTone.ERROR)
      return
    }
    var blocked = false
    _sellState.update { state ->
      val existing = state.cartLines.firstOrNull { it.itemId == item.id }
      if (existing != null) {
        if (existing.quantity >= item.quantity) {
          blocked = true
          state
        } else {
          state.copy(
            cartLines =
              state.cartLines.map {
                if (it.itemId == item.id) it.copy(quantity = it.quantity + 1) else it
              }
          )
        }
      } else {
        state.copy(
          cartLines =
            state.cartLines +
              CartLine(
                itemId = item.id,
                itemName = item.name,
                itemSku = item.sku,
                unitSellPriceCents = item.sellPriceCents,
                unitCostCents = item.costCents,
                availableQuantity = item.quantity,
                quantity = 1,
              )
        )
      }
    }
    if (blocked) {
      showFeedback("Only ${item.quantity} units available for ${item.name}", FeedbackTone.ERROR)
    }
  }

  fun incrementCartLine(itemId: Long) {
    var blockedMsg: String? = null
    _sellState.update { state ->
      state.copy(
        cartLines =
          state.cartLines.map { line ->
            if (line.itemId == itemId) {
              if (line.quantity >= line.availableQuantity) {
                blockedMsg = "Max available stock reached (${line.availableQuantity}) for ${line.itemName}"
                line
              } else {
                line.copy(quantity = line.quantity + 1)
              }
            } else {
              line
            }
          }
      )
    }
    blockedMsg?.let { showFeedback(it, FeedbackTone.ERROR) }
  }

  fun decrementCartLine(itemId: Long) {
    _sellState.update { state ->
      val updated =
        state.cartLines.mapNotNull { line ->
          if (line.itemId == itemId) {
            if (line.quantity <= 1) null else line.copy(quantity = line.quantity - 1)
          } else {
            line
          }
        }
      state.copy(cartLines = updated)
    }
  }

  fun setCartLineQuantity(itemId: Long, targetQuantity: Int) {
    var message: String? = null
    _sellState.update { state ->
      val updated =
        state.cartLines.mapNotNull { line ->
          if (line.itemId != itemId) {
            line
          } else if (targetQuantity <= 0) {
            null
          } else if (targetQuantity > line.availableQuantity) {
            message = "Max available stock is ${line.availableQuantity} for ${line.itemName}"
            line.copy(quantity = line.availableQuantity)
          } else {
            line.copy(quantity = targetQuantity)
          }
        }
      state.copy(cartLines = updated)
    }
    message?.let { showFeedback(it, FeedbackTone.ERROR) }
  }

  fun setSellCashTenderedInput(input: String) {
    _sellState.update { it.copy(cashTenderedInput = input) }
  }

  fun clearCart() {
    _sellState.update {
      it.copy(
        cartLines = emptyList(),
        discountInput = "",
        cashTenderedInput = "",
        note = "",
        customerName = "",
        customerContact = "",
      )
    }
  }

  fun completeSale() {
    val current = sellState.value
    if (current.cartLines.isEmpty() || current.isSubmitting) return

    val rawDiscount = MoneyFormat.parseCentsOrNull(current.discountInput)
    if (current.discountInput.isNotBlank() && rawDiscount == null) {
      showFeedback("Enter a valid discount amount", FeedbackTone.ERROR)
      return
    }
    val discount = rawDiscount ?: 0L
    if (discount > current.subtotalCents) {
      showFeedback("Discount cannot exceed subtotal", FeedbackTone.ERROR)
      return
    }
    val cashTendered =
      if (current.paymentMethod == PaymentMethod.CASH) current.parsedCashTenderedCents else null
    val chosenDocKind = current.documentKind

    viewModelScope.launch {
      _sellState.update { it.copy(isSubmitting = true) }
      runCatching {
        val saleId =
          repository.recordSale(
            lines = current.cartLines,
            discountCents = discount,
            paymentMethod = current.paymentMethod,
            note = current.note,
            customerName = current.customerName,
            customerContact = current.customerContact,
            cashTenderedCents = cashTendered,
          )
        saleId to repository.getSaleWithLinesById(saleId)
      }.onSuccess { (saleId, saleWithLines) ->
        _sellState.update {
          it.copy(
            cartLines = emptyList(),
            discountInput = "",
            cashTenderedInput = "",
            note = "",
            customerName = "",
            customerContact = "",
            isSubmitting = false,
          )
        }
        if (saleWithLines != null) {
          openReceiptDocument(
            saleWithLines = saleWithLines,
            kind = chosenDocKind,
            justCompletedSale = true,
          )
        }
        showFeedback(
          message = "Sale recorded & ${chosenDocKind.label.lowercase()} ready",
          tone = FeedbackTone.SUCCESS,
          actionLabel = "Undo",
          onAction = {
            dismissReceiptDocument()
            voidSale(saleId)
          },
          durationMs = 3200L,
        )
      }.onFailure { err ->
        _sellState.update { it.copy(isSubmitting = false) }
        showFeedback(err.message ?: "Failed to record sale", FeedbackTone.ERROR)
      }
    }
  }

  fun voidSale(saleId: Long) {
    viewModelScope.launch {
      runCatching { repository.voidSale(saleId) }
        .onSuccess { showFeedback("Sale voided & stock restored", FeedbackTone.INFO) }
        .onFailure { showFeedback(it.message ?: "Could not void sale", FeedbackTone.ERROR) }
    }
  }

  // Settings & Data Management
  fun updateCurrency(currency: CurrencyOption) {
    viewModelScope.launch { repository.updateCurrency(currency) }
  }

  fun updateTaxSettings(showTax: Boolean, rateBps: Int, inclusive: Boolean) {
    viewModelScope.launch { repository.updateTaxSettings(showTax, rateBps, inclusive) }
  }

  fun updateBusinessProfile(
    name: String,
    phone: String,
    address: String,
    taxId: String,
    footer: String,
  ) {
    viewModelScope.launch {
      repository.updateBusinessProfile(name, phone, address, taxId, footer)
      showFeedback("Business profile saved", FeedbackTone.SUCCESS)
    }
  }

  fun updateDynamicColor(enabled: Boolean) {
    viewModelScope.launch { repository.updateDynamicColor(enabled) }
  }

  fun updateThemePreference(preference: ThemePreference) {
    viewModelScope.launch { repository.updateThemePreference(preference) }
  }

  fun setOnboardingDismissed(dismissed: Boolean) {
    viewModelScope.launch { repository.updateOnboardingDismissed(dismissed) }
  }

  fun loadSampleCatalog() {
    viewModelScope.launch {
      runCatching { repository.loadSampleCatalog() }
        .onSuccess { showFeedback("Sample catalog & sales loaded", FeedbackTone.SUCCESS) }
        .onFailure { showFeedback(it.message ?: "Could not load sample catalog", FeedbackTone.ERROR) }
    }
  }

  fun clearAllData() {
    viewModelScope.launch {
      runCatching { repository.clearAllData() }
        .onSuccess {
          clearCart()
          unlinkPricingItem()
          showFeedback("All local records cleared", FeedbackTone.INFO)
        }
        .onFailure { showFeedback(it.message ?: "Failed to clear data", FeedbackTone.ERROR) }
    }
  }

  // Export & Import
  suspend fun buildJsonBackup(): String = repository.exportJsonBackup()

  suspend fun buildInventoryCsv(): String = repository.exportInventoryCsv()

  suspend fun buildSalesCsv(): String = repository.exportSalesCsv()

  suspend fun buildMovementsCsv(): String = repository.exportMovementsCsv()

  fun restoreJsonBackup(jsonText: String) {
    viewModelScope.launch {
      runCatching { repository.importJsonBackup(jsonText) }
        .onSuccess { (items, sales, movements) ->
          showFeedback("Restored $items items, $sales sales, $movements movements", FeedbackTone.SUCCESS)
        }
        .onFailure { err ->
          showFeedback("Backup import failed: ${err.message ?: "Invalid file"}", FeedbackTone.ERROR)
        }
    }
  }

  fun importInventoryCsv(csvText: String) {
    viewModelScope.launch {
      runCatching { repository.importInventoryCsv(csvText) }
        .onSuccess { count ->
          showFeedback("Imported $count inventory items from CSV", FeedbackTone.SUCCESS)
        }
        .onFailure { err ->
          showFeedback("CSV import failed: ${err.message ?: "Invalid CSV"}", FeedbackTone.ERROR)
        }
    }
  }

  fun emitMessage(message: String, isError: Boolean = false) {
    showFeedback(message, if (isError) FeedbackTone.ERROR else FeedbackTone.SUCCESS)
  }

  // Interactive Pricing Calculator Actions
  fun setPricingMode(mode: PricingMode) {
    _pricingInputState.update { state ->
      val nextTarget =
        if (mode == PricingMode.TARGET_MARKUP && state.mode == PricingMode.TARGET_MARGIN) {
          val pct = state.result.markupPercent.coerceIn(0.0, 300.0)
          if (pct > 0) String.format(java.util.Locale.US, "%.0f", pct) else state.targetPercentInput
        } else if (mode == PricingMode.TARGET_MARGIN && state.mode == PricingMode.TARGET_MARKUP) {
          val pct = state.result.grossMarginPercent.coerceIn(0.0, 95.0)
          if (pct > 0) String.format(java.util.Locale.US, "%.0f", pct) else state.targetPercentInput
        } else {
          state.targetPercentInput
        }
      val nextManualPrice =
        if (mode == PricingMode.FROM_PRICE) {
          MoneyFormat.formatCentsPlain(state.result.recommendedSellPriceCents)
        } else {
          state.manualSellPriceInput
        }
      state.copy(mode = mode, targetPercentInput = nextTarget, manualSellPriceInput = nextManualPrice)
    }
  }

  fun setPricingUnitCost(input: String) {
    _pricingInputState.update { it.copy(unitCostInput = input) }
  }

  fun setPricingExtraCost(input: String) {
    _pricingInputState.update { it.copy(extraUnitCostInput = input) }
  }

  fun setPricingTargetPercent(input: String) {
    _pricingInputState.update { it.copy(targetPercentInput = input) }
  }

  fun setPricingManualSellPrice(input: String) {
    _pricingInputState.update { it.copy(manualSellPriceInput = input) }
  }

  fun setPricingPaymentFeePercent(input: String) {
    _pricingInputState.update { it.copy(paymentFeePercentInput = input) }
  }

  fun setPricingFixedFee(input: String) {
    _pricingInputState.update { it.copy(fixedFeeInput = input) }
  }

  fun setPricingIncludeTax(include: Boolean) {
    _pricingInputState.update { it.copy(includeTax = include) }
  }

  fun setPricingRoundingRule(rule: PriceRoundingRule) {
    _pricingInputState.update { it.copy(roundingRule = rule) }
  }

  fun setPricingBatchUnits(input: String) {
    _pricingInputState.update { it.copy(batchUnitsInput = input) }
  }

  fun setPricingBatchOverhead(input: String) {
    _pricingInputState.update { it.copy(batchOverheadInput = input) }
  }

  fun loadItemIntoPricing(item: InventoryItemEntity) {
    val marginPct = MoneyFormat.calculateMarginPercent(item.sellPriceCents, item.costCents)
    val initialPercent =
      if (item.sellPriceCents > 0L && marginPct > 0.0) {
        String.format(java.util.Locale.US, "%.0f", marginPct.coerceIn(1.0, 90.0))
      } else {
        "35"
      }
    _pricingInputState.update {
      it.copy(
        linkedItemId = item.id,
        linkedItemName = item.name,
        unitCostInput = MoneyFormat.formatCentsPlain(item.costCents),
        manualSellPriceInput = MoneyFormat.formatCentsPlain(item.sellPriceCents),
        targetPercentInput = initialPercent,
        mode = if (item.sellPriceCents > 0L) PricingMode.FROM_PRICE else PricingMode.TARGET_MARGIN,
      )
    }
  }

  fun unlinkPricingItem() {
    _pricingInputState.update { it.copy(linkedItemId = null, linkedItemName = null) }
  }

  fun applyCalculatedPriceToLinkedItem() {
    val current = pricingUiState.value
    val itemId = current.linkedItemId ?: return
    val newSellCents = current.result.recommendedSellPriceCents
    val newCostCents = MoneyFormat.parseCentsOrNull(current.unitCostInput) ?: 0L
    viewModelScope.launch {
      val existing = allItems.value.firstOrNull { it.id == itemId }
      if (existing == null) {
        showFeedback("Linked item no longer exists", FeedbackTone.ERROR)
        return@launch
      }
      runCatching {
        repository.updateItemDetails(
          itemId = existing.id,
          name = existing.name,
          sku = existing.sku,
          category = existing.category,
          reorderLevel = existing.reorderLevel,
          costCents = newCostCents,
          sellPriceCents = newSellCents,
          notes = existing.notes,
        )
      }.onSuccess {
        showFeedback("Updated price for \"${existing.name}\"", FeedbackTone.SUCCESS)
      }.onFailure { err ->
        showFeedback(err.message ?: "Failed to update item price", FeedbackTone.ERROR)
      }
    }
  }

  private fun computeSnapshot(
    items: List<InventoryItemEntity>,
    sales: List<SaleWithLineItems>,
    period: SnapshotPeriod,
    granularity: TrendGranularity,
  ): ProfitSnapshot {
    var totalUnits = 0
    var costValue = 0L
    var retailValue = 0L
    var inCount = 0
    var lowCount = 0
    var outCount = 0

    for (item in items) {
      totalUnits += item.quantity
      costValue += item.costCents * item.quantity
      retailValue += item.sellPriceCents * item.quantity
      when (StockStatus.fromCounts(item.quantity, item.reorderLevel)) {
        StockStatus.IN_STOCK -> inCount++
        StockStatus.LOW_STOCK -> lowCount++
        StockStatus.OUT_OF_STOCK -> outCount++
      }
    }

    val cutoffMillis =
      period.days?.let { days ->
        val cal = Calendar.getInstance()
        if (days == 1) {
          cal.set(Calendar.HOUR_OF_DAY, 0)
          cal.set(Calendar.MINUTE, 0)
          cal.set(Calendar.SECOND, 0)
          cal.set(Calendar.MILLISECOND, 0)
        } else {
          cal.add(Calendar.DAY_OF_YEAR, -(days - 1))
          cal.set(Calendar.HOUR_OF_DAY, 0)
          cal.set(Calendar.MINUTE, 0)
          cal.set(Calendar.SECOND, 0)
          cal.set(Calendar.MILLISECOND, 0)
        }
        cal.timeInMillis
      } ?: 0L

    val salesInPeriod = sales.filter { it.sale.createdAt >= cutoffMillis }
    val activeSales = salesInPeriod.filter { !it.sale.isVoided }
    val voidedSalesCount = salesInPeriod.count { it.sale.isVoided }

    val revenue = activeSales.sumOf { it.sale.totalCents }
    val cogs = activeSales.sumOf { it.sale.totalCostCents }
    val profit = revenue - cogs
    val margin = MoneyFormat.calculateMarginPercent(revenue, cogs)

    // Top performing items in period
    val itemAgg = mutableMapOf<String, Triple<Int, Long, Long>>() // name -> (units, rev, cost)
    for (sw in activeSales) {
      val s = sw.sale
      // Allocate sale-level discount proportionally across line items when computing item net revenue
      val discountRatio =
        if (s.subtotalCents > 0L && s.discountCents > 0L) {
          (s.totalCents.toDouble() / s.subtotalCents.toDouble())
        } else {
          1.0
        }
      for (line in sw.lineItems) {
        val adjRev = (line.lineTotalCents * discountRatio).toLong()
        val prev = itemAgg[line.itemNameSnapshot] ?: Triple(0, 0L, 0L)
        itemAgg[line.itemNameSnapshot] =
          Triple(
            prev.first + line.quantity,
            prev.second + adjRev,
            prev.third + line.lineCostCents,
          )
      }
    }
    val topItems =
      itemAgg.entries
        .map { (name, agg) ->
          TopItemStat(
            itemName = name,
            unitsSold = agg.first,
            revenueCents = agg.second,
            profitCents = agg.second - agg.third,
          )
        }
        .sortedByDescending { it.profitCents }
        .take(4)

    // Payment method mix in period
    val paymentBreakdown =
      PaymentMethod.entries
        .map { method ->
          val matching = activeSales.filter { it.sale.paymentMethod == method.code }
          PaymentBreakdown(
            method = method,
            totalCents = matching.sumOf { it.sale.totalCents },
            count = matching.size,
          )
        }
        .filter { it.count > 0 }
        .sortedByDescending { it.totalCents }

    val allActiveSales = sales.filter { !it.sale.isVoided }
    val buckets =
      when (granularity) {
        TrendGranularity.DAILY -> buildDailyBuckets(allActiveSales, numDays = 7)
        TrendGranularity.MONTHLY -> buildMonthlyBuckets(allActiveSales, numMonths = 6)
      }

    return ProfitSnapshot(
      totalInventoryUnits = totalUnits,
      totalSkuCount = items.size,
      inventoryValueAtCostCents = costValue,
      inventoryValueAtRetailCents = retailValue,
      potentialProfitCents = retailValue - costValue,
      revenueCents = revenue,
      cogsCents = cogs,
      grossProfitCents = profit,
      marginPercent = margin,
      salesCount = activeSales.size,
      voidedCount = voidedSalesCount,
      inStockCount = inCount,
      lowStockCount = lowCount,
      outOfStockCount = outCount,
      trendBuckets = buckets,
      topItems = topItems,
      paymentBreakdown = paymentBreakdown,
    )
  }

  private fun buildDailyBuckets(
    activeSales: List<SaleWithLineItems>,
    numDays: Int,
  ): List<TrendBucket> {
    val result = mutableListOf<TrendBucket>()
    val cal = Calendar.getInstance()
    cal.set(Calendar.HOUR_OF_DAY, 0)
    cal.set(Calendar.MINUTE, 0)
    cal.set(Calendar.SECOND, 0)
    cal.set(Calendar.MILLISECOND, 0)
    cal.add(Calendar.DAY_OF_YEAR, -(numDays - 1))

    repeat(numDays) {
      val dayStart = cal.timeInMillis
      val nextCal = (cal.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, 1) }
      val dayEnd = nextCal.timeInMillis
      val daySales = activeSales.filter { it.sale.createdAt in dayStart until dayEnd }
      val rev = daySales.sumOf { it.sale.totalCents }
      val cogs = daySales.sumOf { it.sale.totalCostCents }
      result.add(
        TrendBucket(
          label = MoneyFormat.formatShortDate(dayStart),
          revenueCents = rev,
          profitCents = rev - cogs,
          saleCount = daySales.size,
        )
      )
      cal.add(Calendar.DAY_OF_YEAR, 1)
    }
    return result
  }

  private fun buildMonthlyBuckets(
    activeSales: List<SaleWithLineItems>,
    numMonths: Int,
  ): List<TrendBucket> {
    val result = mutableListOf<TrendBucket>()
    val cal = Calendar.getInstance()
    cal.set(Calendar.DAY_OF_MONTH, 1)
    cal.set(Calendar.HOUR_OF_DAY, 0)
    cal.set(Calendar.MINUTE, 0)
    cal.set(Calendar.SECOND, 0)
    cal.set(Calendar.MILLISECOND, 0)
    cal.add(Calendar.MONTH, -(numMonths - 1))

    repeat(numMonths) {
      val monthStart = cal.timeInMillis
      val nextCal = (cal.clone() as Calendar).apply { add(Calendar.MONTH, 1) }
      val monthEnd = nextCal.timeInMillis
      val monthSales = activeSales.filter { it.sale.createdAt in monthStart until monthEnd }
      val rev = monthSales.sumOf { it.sale.totalCents }
      val cogs = monthSales.sumOf { it.sale.totalCostCents }
      result.add(
        TrendBucket(
          label = MoneyFormat.formatMonthLabel(monthStart),
          revenueCents = rev,
          profitCents = rev - cogs,
          saleCount = monthSales.size,
        )
      )
      cal.add(Calendar.MONTH, 1)
    }
    return result
  }
}
