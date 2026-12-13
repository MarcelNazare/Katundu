package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.example.domain.model.CartLine
import com.example.domain.model.MovementReason
import com.example.domain.model.PaymentMethod
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.flow.Flow

@Dao
interface InventoryDao {
  @Query("SELECT * FROM inventory_items ORDER BY updatedAt DESC, name ASC")
  fun observeAllItems(): Flow<List<InventoryItemEntity>>

  @Query("SELECT * FROM inventory_items ORDER BY name ASC")
  suspend fun getAllItemsOnce(): List<InventoryItemEntity>

  @Query("SELECT * FROM inventory_items WHERE id = :id")
  suspend fun getItemById(id: Long): InventoryItemEntity?

  @Query("SELECT * FROM inventory_items WHERE LOWER(sku) = LOWER(:sku) AND :sku != '' LIMIT 1")
  suspend fun getItemBySku(sku: String): InventoryItemEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertItem(item: InventoryItemEntity): Long

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertItems(items: List<InventoryItemEntity>)

  @Update
  suspend fun updateItem(item: InventoryItemEntity)

  @Query("DELETE FROM inventory_items WHERE id = :id")
  suspend fun deleteItemById(id: Long)

  @Query("DELETE FROM inventory_items")
  suspend fun deleteAllItems()
}

@Dao
interface SaleDao {
  @Transaction
  @Query("SELECT * FROM sales ORDER BY createdAt DESC")
  fun observeSalesWithLines(): Flow<List<SaleWithLineItems>>

  @Transaction
  @Query("SELECT * FROM sales ORDER BY createdAt DESC")
  suspend fun getSalesWithLinesOnce(): List<SaleWithLineItems>

  @Transaction
  @Query("SELECT * FROM sales WHERE id = :saleId")
  suspend fun getSaleWithLinesById(saleId: Long): SaleWithLineItems?

  @Query("SELECT COUNT(*) FROM sales")
  suspend fun getSaleCount(): Int

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertSale(sale: SaleEntity): Long

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertSaleLines(lines: List<SaleLineItemEntity>)

  @Update
  suspend fun updateSale(sale: SaleEntity)

  @Query("DELETE FROM sale_line_items")
  suspend fun deleteAllSaleLines()

  @Query("DELETE FROM sales")
  suspend fun deleteAllSales()
}

@Dao
interface MovementDao {
  @Query("SELECT * FROM stock_movements ORDER BY createdAt DESC, id DESC")
  fun observeAllMovements(): Flow<List<StockMovementEntity>>

  @Query("SELECT * FROM stock_movements WHERE itemId = :itemId ORDER BY createdAt DESC, id DESC")
  fun observeMovementsForItem(itemId: Long): Flow<List<StockMovementEntity>>

  @Query("SELECT * FROM stock_movements ORDER BY createdAt DESC, id DESC")
  suspend fun getAllMovementsOnce(): List<StockMovementEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertMovement(movement: StockMovementEntity): Long

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertMovements(movements: List<StockMovementEntity>)

  @Query("DELETE FROM stock_movements")
  suspend fun deleteAllMovements()
}

@Dao
interface StockTransactionDao {
  @Transaction
  suspend fun addItemWithInitialStock(
    inventoryDao: InventoryDao,
    movementDao: MovementDao,
    item: InventoryItemEntity,
    initialNote: String,
  ): Long {
    val now = System.currentTimeMillis()
    val insertedId = inventoryDao.insertItem(item.copy(createdAt = now, updatedAt = now))
    if (item.quantity > 0) {
      movementDao.insertMovement(
        StockMovementEntity(
          itemId = insertedId,
          itemNameSnapshot = item.name,
          deltaQuantity = item.quantity,
          quantityBefore = 0,
          quantityAfter = item.quantity,
          reason = MovementReason.PURCHASE.code,
          unitCostCents = item.costCents,
          note = initialNote.ifBlank { "Opening stock" },
          createdAt = now,
        )
      )
    }
    return insertedId
  }

  @Transaction
  suspend fun adjustStock(
    inventoryDao: InventoryDao,
    movementDao: MovementDao,
    itemId: Long,
    delta: Int,
    reason: MovementReason,
    note: String,
  ) {
    if (delta == 0) return
    val current =
      inventoryDao.getItemById(itemId)
        ?: throw IllegalArgumentException("Item no longer exists.")
    val nextQty = current.quantity + delta
    if (nextQty < 0) {
      throw IllegalStateException("Stock cannot go below 0 (available: ${current.quantity}).")
    }
    val now = System.currentTimeMillis()
    inventoryDao.updateItem(current.copy(quantity = nextQty, updatedAt = now))
    movementDao.insertMovement(
      StockMovementEntity(
        itemId = current.id,
        itemNameSnapshot = current.name,
        deltaQuantity = delta,
        quantityBefore = current.quantity,
        quantityAfter = nextQty,
        reason = reason.code,
        unitCostCents = if (reason == MovementReason.PURCHASE || reason == MovementReason.SALE) current.costCents else null,
        note = note.trim(),
        createdAt = now,
      )
    )
  }

  @Transaction
  suspend fun restockItem(
    inventoryDao: InventoryDao,
    movementDao: MovementDao,
    itemId: Long,
    addedQuantity: Int,
    unitCostCents: Long,
    updateReferenceCost: Boolean,
    note: String,
  ) {
    require(addedQuantity > 0) { "Restock quantity must be positive." }
    require(unitCostCents >= 0L) { "Unit cost cannot be negative." }
    val current =
      inventoryDao.getItemById(itemId)
        ?: throw IllegalArgumentException("Item no longer exists.")
    val now = System.currentTimeMillis()
    val nextQty = current.quantity + addedQuantity
    val nextCost = if (updateReferenceCost) unitCostCents else current.costCents
    inventoryDao.updateItem(
      current.copy(
        quantity = nextQty,
        costCents = nextCost,
        updatedAt = now,
      )
    )
    movementDao.insertMovement(
      StockMovementEntity(
        itemId = current.id,
        itemNameSnapshot = current.name,
        deltaQuantity = addedQuantity,
        quantityBefore = current.quantity,
        quantityAfter = nextQty,
        reason = MovementReason.PURCHASE.code,
        unitCostCents = unitCostCents,
        note = note.trim().ifBlank { "Restock purchase" },
        createdAt = now,
      )
    )
  }

  @Transaction
  suspend fun recordSale(
    inventoryDao: InventoryDao,
    saleDao: SaleDao,
    movementDao: MovementDao,
    lines: List<CartLine>,
    discountCents: Long,
    paymentMethod: PaymentMethod,
    note: String,
    customerName: String = "",
    customerContact: String = "",
    cashTenderedCents: Long? = null,
  ): Long {
    require(lines.isNotEmpty()) { "Add at least one item to record a sale." }
    require(discountCents >= 0L) { "Discount cannot be negative." }

    val now = System.currentTimeMillis()
    val resolvedItems = mutableListOf<Pair<InventoryItemEntity, CartLine>>()
    var subtotalCents = 0L
    var totalCostCents = 0L

    for (line in lines) {
      require(line.quantity > 0) { "Quantity must be at least 1 for ${line.itemName}." }
      val freshItem =
        inventoryDao.getItemById(line.itemId)
          ?: throw IllegalStateException("${line.itemName} was deleted from inventory.")
      if (freshItem.quantity < line.quantity) {
        throw IllegalStateException(
          "Not enough stock for ${freshItem.name} (requested ${line.quantity}, available ${freshItem.quantity})."
        )
      }
      subtotalCents += freshItem.sellPriceCents * line.quantity
      totalCostCents += freshItem.costCents * line.quantity
      resolvedItems.add(freshItem to line)
    }

    if (discountCents > subtotalCents) {
      throw IllegalStateException("Discount cannot exceed subtotal.")
    }
    val totalCents = subtotalCents - discountCents
    val dateStamp = SimpleDateFormat("yyMMdd", Locale.US).format(Date(now))
    val seq = (saleDao.getSaleCount() + 1).toString().padStart(3, '0')
    val saleNumber = "S-$dateStamp-$seq"

    val saleId =
      saleDao.insertSale(
        SaleEntity(
          saleNumber = saleNumber,
          paymentMethod = paymentMethod.code,
          subtotalCents = subtotalCents,
          discountCents = discountCents,
          totalCents = totalCents,
          totalCostCents = totalCostCents,
          note = note.trim(),
          customerName = customerName.trim(),
          customerContact = customerContact.trim(),
          cashTenderedCents = cashTenderedCents,
          isVoided = false,
          voidedAt = null,
          createdAt = now,
        )
      )

    val saleLineEntities = mutableListOf<SaleLineItemEntity>()
    val movements = mutableListOf<StockMovementEntity>()

    for ((freshItem, cartLine) in resolvedItems) {
      val qtyAfter = freshItem.quantity - cartLine.quantity
      inventoryDao.updateItem(freshItem.copy(quantity = qtyAfter, updatedAt = now))

      saleLineEntities.add(
        SaleLineItemEntity(
          saleId = saleId,
          itemId = freshItem.id,
          itemNameSnapshot = freshItem.name,
          itemSkuSnapshot = freshItem.sku,
          quantity = cartLine.quantity,
          unitSellPriceCents = freshItem.sellPriceCents,
          unitCostCentsAtSale = freshItem.costCents,
          lineTotalCents = freshItem.sellPriceCents * cartLine.quantity,
          lineCostCents = freshItem.costCents * cartLine.quantity,
        )
      )

      movements.add(
        StockMovementEntity(
          itemId = freshItem.id,
          itemNameSnapshot = freshItem.name,
          deltaQuantity = -cartLine.quantity,
          quantityBefore = freshItem.quantity,
          quantityAfter = qtyAfter,
          reason = MovementReason.SALE.code,
          unitCostCents = freshItem.costCents,
          referenceId = saleId,
          note = "Sale $saleNumber",
          createdAt = now,
        )
      )
    }

    saleDao.insertSaleLines(saleLineEntities)
    movementDao.insertMovements(movements)
    return saleId
  }

  @Transaction
  suspend fun voidSale(
    inventoryDao: InventoryDao,
    saleDao: SaleDao,
    movementDao: MovementDao,
    saleId: Long,
  ) {
    val saleWithLines =
      saleDao.getSaleWithLinesById(saleId)
        ?: throw IllegalArgumentException("Sale record not found.")
    if (saleWithLines.sale.isVoided) {
      throw IllegalStateException("This sale has already been voided.")
    }
    val now = System.currentTimeMillis()
    saleDao.updateSale(saleWithLines.sale.copy(isVoided = true, voidedAt = now))

    val movements = mutableListOf<StockMovementEntity>()
    for (line in saleWithLines.lineItems) {
      val currentItem = inventoryDao.getItemById(line.itemId)
      if (currentItem != null) {
        val qtyAfter = currentItem.quantity + line.quantity
        inventoryDao.updateItem(currentItem.copy(quantity = qtyAfter, updatedAt = now))
        movements.add(
          StockMovementEntity(
            itemId = currentItem.id,
            itemNameSnapshot = currentItem.name,
            deltaQuantity = line.quantity,
            quantityBefore = currentItem.quantity,
            quantityAfter = qtyAfter,
            reason = MovementReason.RETURN.code,
            unitCostCents = line.unitCostCentsAtSale,
            referenceId = saleId,
            note = "Voided ${saleWithLines.sale.saleNumber}",
            createdAt = now,
          )
        )
      }
    }
    if (movements.isNotEmpty()) {
      movementDao.insertMovements(movements)
    }
  }

  @Transaction
  suspend fun replaceAllFromBackup(
    inventoryDao: InventoryDao,
    saleDao: SaleDao,
    movementDao: MovementDao,
    items: List<InventoryItemEntity>,
    sales: List<Pair<SaleEntity, List<SaleLineItemEntity>>>,
    movements: List<StockMovementEntity>,
  ) {
    movementDao.deleteAllMovements()
    saleDao.deleteAllSaleLines()
    saleDao.deleteAllSales()
    inventoryDao.deleteAllItems()

    if (items.isNotEmpty()) {
      inventoryDao.insertItems(items)
    }
    for ((sale, lines) in sales) {
      saleDao.insertSale(sale)
      if (lines.isNotEmpty()) {
        saleDao.insertSaleLines(lines)
      }
    }
    if (movements.isNotEmpty()) {
      movementDao.insertMovements(movements)
    }
  }

  @Transaction
  suspend fun clearAllData(
    inventoryDao: InventoryDao,
    saleDao: SaleDao,
    movementDao: MovementDao,
  ) {
    movementDao.deleteAllMovements()
    saleDao.deleteAllSaleLines()
    saleDao.deleteAllSales()
    inventoryDao.deleteAllItems()
  }
}
