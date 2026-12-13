package com.example.data.repository

import com.example.data.backup.BackupManager
import com.example.data.local.AppDatabase
import com.example.data.local.InventoryItemEntity
import com.example.data.local.SaleEntity
import com.example.data.local.SaleLineItemEntity
import com.example.data.local.SaleWithLineItems
import com.example.data.local.SettingsStore
import com.example.data.local.StockMovementEntity
import com.example.domain.model.AppSettings
import com.example.domain.model.CartLine
import com.example.domain.model.CurrencyOption
import com.example.domain.model.MovementReason
import com.example.domain.model.PaymentMethod
import com.example.domain.model.ThemePreference
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

class StockSaleRepository(
  private val db: AppDatabase,
  private val settingsStore: SettingsStore,
  private val backupManager: BackupManager = BackupManager(),
) {
  private val inventoryDao = db.inventoryDao()
  private val saleDao = db.saleDao()
  private val movementDao = db.movementDao()
  private val txDao = db.stockTransactionDao()

  val allItems: Flow<List<InventoryItemEntity>> = inventoryDao.observeAllItems()
  val allSales: Flow<List<SaleWithLineItems>> = saleDao.observeSalesWithLines()
  val allMovements: Flow<List<StockMovementEntity>> = movementDao.observeAllMovements()
  val settingsFlow: Flow<AppSettings> = settingsStore.settingsFlow

  fun observeMovementsForItem(itemId: Long): Flow<List<StockMovementEntity>> =
    movementDao.observeMovementsForItem(itemId)

  suspend fun addItem(
    name: String,
    sku: String,
    category: String,
    initialQuantity: Int,
    reorderLevel: Int,
    costCents: Long,
    sellPriceCents: Long,
    notes: String,
  ): Long {
    val cleanName = name.trim()
    require(cleanName.isNotEmpty()) { "Item name is required." }
    require(initialQuantity >= 0) { "Quantity cannot be negative." }
    require(reorderLevel >= 0) { "Reorder level cannot be negative." }
    require(costCents >= 0L && sellPriceCents >= 0L) { "Prices cannot be negative." }

    val entity =
      InventoryItemEntity(
        name = cleanName,
        sku = sku.trim(),
        category = category.trim().ifBlank { "General" },
        quantity = initialQuantity,
        reorderLevel = reorderLevel,
        costCents = costCents,
        sellPriceCents = sellPriceCents,
        notes = notes.trim(),
      )
    return txDao.addItemWithInitialStock(
      inventoryDao = inventoryDao,
      movementDao = movementDao,
      item = entity,
      initialNote = "Opening stock",
    )
  }

  suspend fun updateItemDetails(
    itemId: Long,
    name: String,
    sku: String,
    category: String,
    reorderLevel: Int,
    costCents: Long,
    sellPriceCents: Long,
    notes: String,
  ) {
    val cleanName = name.trim()
    require(cleanName.isNotEmpty()) { "Item name is required." }
    require(reorderLevel >= 0) { "Reorder level cannot be negative." }
    require(costCents >= 0L && sellPriceCents >= 0L) { "Prices cannot be negative." }

    val current =
      inventoryDao.getItemById(itemId) ?: throw IllegalArgumentException("Item not found.")
    inventoryDao.updateItem(
      current.copy(
        name = cleanName,
        sku = sku.trim(),
        category = category.trim().ifBlank { "General" },
        reorderLevel = reorderLevel,
        costCents = costCents,
        sellPriceCents = sellPriceCents,
        notes = notes.trim(),
        updatedAt = System.currentTimeMillis(),
      )
    )
  }

  suspend fun deleteItem(itemId: Long) {
    inventoryDao.deleteItemById(itemId)
  }

  suspend fun adjustStock(
    itemId: Long,
    delta: Int,
    reason: MovementReason,
    note: String,
  ) {
    txDao.adjustStock(
      inventoryDao = inventoryDao,
      movementDao = movementDao,
      itemId = itemId,
      delta = delta,
      reason = reason,
      note = note,
    )
  }

  suspend fun restockItem(
    itemId: Long,
    addedQuantity: Int,
    unitCostCents: Long,
    updateReferenceCost: Boolean,
    note: String,
  ) {
    txDao.restockItem(
      inventoryDao = inventoryDao,
      movementDao = movementDao,
      itemId = itemId,
      addedQuantity = addedQuantity,
      unitCostCents = unitCostCents,
      updateReferenceCost = updateReferenceCost,
      note = note,
    )
  }

  suspend fun getSaleWithLinesById(saleId: Long): SaleWithLineItems? =
    saleDao.getSaleWithLinesById(saleId)

  suspend fun recordSale(
    lines: List<CartLine>,
    discountCents: Long,
    paymentMethod: PaymentMethod,
    note: String,
    customerName: String = "",
    customerContact: String = "",
    cashTenderedCents: Long? = null,
  ): Long {
    return txDao.recordSale(
      inventoryDao = inventoryDao,
      saleDao = saleDao,
      movementDao = movementDao,
      lines = lines,
      discountCents = discountCents,
      paymentMethod = paymentMethod,
      note = note,
      customerName = customerName,
      customerContact = customerContact,
      cashTenderedCents = cashTenderedCents,
    )
  }

  suspend fun voidSale(saleId: Long) {
    txDao.voidSale(
      inventoryDao = inventoryDao,
      saleDao = saleDao,
      movementDao = movementDao,
      saleId = saleId,
    )
  }

  suspend fun updateCurrency(currency: CurrencyOption) {
    settingsStore.updateCurrency(currency)
  }

  suspend fun updateTaxSettings(showTax: Boolean, rateBps: Int, inclusive: Boolean) {
    settingsStore.updateTaxSettings(showTax, rateBps, inclusive)
  }

  suspend fun updateBusinessProfile(
    name: String,
    phone: String,
    address: String,
    taxId: String,
    footer: String,
  ) {
    settingsStore.updateBusinessProfile(name, phone, address, taxId, footer)
  }

  suspend fun updateDynamicColor(enabled: Boolean) {
    settingsStore.updateDynamicColor(enabled)
  }

  suspend fun updateThemePreference(preference: ThemePreference) {
    settingsStore.updateThemePreference(preference)
  }

  suspend fun updateOnboardingDismissed(dismissed: Boolean) {
    settingsStore.updateOnboardingDismissed(dismissed)
  }

  suspend fun clearAllData() {
    txDao.clearAllData(inventoryDao = inventoryDao, saleDao = saleDao, movementDao = movementDao)
  }

  suspend fun loadSampleCatalog() {
    val existing = inventoryDao.getAllItemsOnce()
    if (existing.isNotEmpty()) {
      throw IllegalStateException("Clear existing stock first before loading sample items.")
    }
    val idCoffee =
      addItem(
        name = "Arabica Coffee Beans 250g",
        sku = "COF-250",
        category = "Beverages",
        initialQuantity = 18,
        reorderLevel = 5,
        costCents = 8500L,
        sellPriceCents = 14500L,
        notes = "Medium roast whole bean",
      )
    val idHoney =
      addItem(
        name = "Wildflower Honey 500g",
        sku = "HNY-500",
        category = "Pantry",
        initialQuantity = 4,
        reorderLevel = 5,
        costCents = 7000L,
        sellPriceCents = 12000L,
        notes = "Glass jar",
      )
    val idTote =
      addItem(
        name = "Heavy Canvas Tote",
        sku = "BAG-01",
        category = "Accessories",
        initialQuantity = 12,
        reorderLevel = 4,
        costCents = 4500L,
        sellPriceCents = 9500L,
        notes = "Natural cotton",
      )
    addItem(
      name = "Ceramic Pour-Over Dripper",
      sku = "DRP-02",
      category = "Accessories",
      initialQuantity = 0,
      reorderLevel = 3,
      costCents = 11000L,
      sellPriceCents = 19500L,
      notes = "Out of stock sample",
    )

    // Record two realistic sample sales so Overview trends and History populate immediately
    val coffeeItem = inventoryDao.getItemById(idCoffee)!!
    val honeyItem = inventoryDao.getItemById(idHoney)!!
    val toteItem = inventoryDao.getItemById(idTote)!!

    recordSale(
      lines =
        listOf(
          CartLine(
            itemId = coffeeItem.id,
            itemName = coffeeItem.name,
            itemSku = coffeeItem.sku,
            unitSellPriceCents = coffeeItem.sellPriceCents,
            unitCostCents = coffeeItem.costCents,
            availableQuantity = coffeeItem.quantity,
            quantity = 3,
          ),
          CartLine(
            itemId = toteItem.id,
            itemName = toteItem.name,
            itemSku = toteItem.sku,
            unitSellPriceCents = toteItem.sellPriceCents,
            unitCostCents = toteItem.costCents,
            availableQuantity = toteItem.quantity,
            quantity = 1,
          ),
        ),
      discountCents = 0L,
      paymentMethod = PaymentMethod.MOBILE_MONEY,
      note = "Morning market order",
    )

    recordSale(
      lines =
        listOf(
          CartLine(
            itemId = honeyItem.id,
            itemName = honeyItem.name,
            itemSku = honeyItem.sku,
            unitSellPriceCents = honeyItem.sellPriceCents,
            unitCostCents = honeyItem.costCents,
            availableQuantity = honeyItem.quantity,
            quantity = 1,
          )
        ),
      discountCents = 500L,
      paymentMethod = PaymentMethod.CASH,
      note = "Repeat customer",
    )
  }

  suspend fun exportJsonBackup(): String {
    val settings = settingsStore.settingsFlow.first()
    val items = inventoryDao.getAllItemsOnce()
    val sales = saleDao.getSalesWithLinesOnce()
    val movements = movementDao.getAllMovementsOnce()
    return backupManager.serializeBackupJson(settings, items, sales, movements)
  }

  suspend fun importJsonBackup(jsonText: String): Triple<Int, Int, Int> {
    val backup = backupManager.parseBackupJson(jsonText)
    val items =
      backup.items.map {
        InventoryItemEntity(
          id = it.id,
          name = it.name,
          sku = it.sku,
          category = it.category,
          quantity = it.quantity.coerceAtLeast(0),
          reorderLevel = it.reorderLevel.coerceAtLeast(0),
          costCents = it.costCents.coerceAtLeast(0L),
          sellPriceCents = it.sellPriceCents.coerceAtLeast(0L),
          notes = it.notes,
          createdAt = it.createdAt,
          updatedAt = it.updatedAt,
        )
      }
    val sales =
      backup.sales.map { s ->
        val saleEntity =
          SaleEntity(
            id = s.id,
            saleNumber = s.saleNumber,
            paymentMethod = s.paymentMethod,
            subtotalCents = s.subtotalCents,
            discountCents = s.discountCents,
            totalCents = s.totalCents,
            totalCostCents = s.totalCostCents,
            note = s.note,
            customerName = s.customerName,
            customerContact = s.customerContact,
            cashTenderedCents = s.cashTenderedCents,
            isVoided = s.isVoided,
            voidedAt = s.voidedAt,
            createdAt = s.createdAt,
          )
        val lines =
          s.lineItems.map { l ->
            SaleLineItemEntity(
              id = l.id,
              saleId = l.saleId,
              itemId = l.itemId,
              itemNameSnapshot = l.itemNameSnapshot,
              itemSkuSnapshot = l.itemSkuSnapshot,
              quantity = l.quantity,
              unitSellPriceCents = l.unitSellPriceCents,
              unitCostCentsAtSale = l.unitCostCentsAtSale,
              lineTotalCents = l.lineTotalCents,
              lineCostCents = l.lineCostCents,
            )
          }
        saleEntity to lines
      }
    val movements =
      backup.movements.map { m ->
        StockMovementEntity(
          id = m.id,
          itemId = m.itemId,
          itemNameSnapshot = m.itemNameSnapshot,
          deltaQuantity = m.deltaQuantity,
          quantityBefore = m.quantityBefore,
          quantityAfter = m.quantityAfter,
          reason = m.reason,
          unitCostCents = m.unitCostCents,
          referenceId = m.referenceId,
          note = m.note,
          createdAt = m.createdAt,
        )
      }

    txDao.replaceAllFromBackup(
      inventoryDao = inventoryDao,
      saleDao = saleDao,
      movementDao = movementDao,
      items = items,
      sales = sales,
      movements = movements,
    )

    val currentSettings = settingsStore.settingsFlow.first()
    settingsStore.applySettings(
      currentSettings.copy(
        currency = CurrencyOption.fromCode(backup.settings.currencyCode),
        showTaxBreakdown = backup.settings.showTaxBreakdown,
        taxRateBps = backup.settings.taxRateBps,
        taxInclusive = backup.settings.taxInclusive,
        businessName = backup.settings.businessName,
        businessPhone = backup.settings.businessPhone,
        businessAddress = backup.settings.businessAddress,
        businessTaxId = backup.settings.businessTaxId,
        receiptFooter = backup.settings.receiptFooter,
      )
    )
    return Triple(items.size, sales.size, movements.size)
  }

  suspend fun exportInventoryCsv(): String =
    backupManager.exportInventoryCsv(inventoryDao.getAllItemsOnce())

  suspend fun exportSalesCsv(): String =
    backupManager.exportSalesCsv(saleDao.getSalesWithLinesOnce())

  suspend fun exportMovementsCsv(): String =
    backupManager.exportMovementsCsv(movementDao.getAllMovementsOnce())

  suspend fun importInventoryCsv(csvText: String): Int {
    val parsedItems = backupManager.parseInventoryCsv(csvText)
    var importedCount = 0
    for (item in parsedItems) {
      val existingBySku = if (item.sku.isNotBlank()) inventoryDao.getItemBySku(item.sku) else null
      if (existingBySku != null) {
        val delta = item.quantity - existingBySku.quantity
        inventoryDao.updateItem(
          existingBySku.copy(
            name = item.name,
            category = item.category,
            quantity = item.quantity,
            reorderLevel = item.reorderLevel,
            costCents = item.costCents,
            sellPriceCents = item.sellPriceCents,
            notes = item.notes,
            updatedAt = System.currentTimeMillis(),
          )
        )
        if (delta != 0) {
          movementDao.insertMovement(
            StockMovementEntity(
              itemId = existingBySku.id,
              itemNameSnapshot = item.name,
              deltaQuantity = delta,
              quantityBefore = existingBySku.quantity,
              quantityAfter = item.quantity,
              reason = MovementReason.ADJUSTMENT.code,
              unitCostCents = item.costCents,
              note = "CSV import update",
              createdAt = System.currentTimeMillis(),
            )
          )
        }
      } else {
        txDao.addItemWithInitialStock(
          inventoryDao = inventoryDao,
          movementDao = movementDao,
          item = item,
          initialNote = "CSV import",
        )
      }
      importedCount++
    }
    return importedCount
  }
}
