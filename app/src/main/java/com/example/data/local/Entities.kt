package com.example.data.local

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation

@Entity(tableName = "inventory_items")
data class InventoryItemEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val name: String,
  val sku: String,
  val category: String,
  val quantity: Int,
  val reorderLevel: Int,
  val costCents: Long,
  val sellPriceCents: Long,
  val notes: String = "",
  val createdAt: Long = System.currentTimeMillis(),
  val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "sales")
data class SaleEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val saleNumber: String,
  val paymentMethod: String,
  val subtotalCents: Long,
  val discountCents: Long,
  val totalCents: Long,
  val totalCostCents: Long,
  val note: String = "",
  val customerName: String = "",
  val customerContact: String = "",
  val cashTenderedCents: Long? = null,
  val isVoided: Boolean = false,
  val voidedAt: Long? = null,
  val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
  tableName = "sale_line_items",
  foreignKeys = [
    ForeignKey(
      entity = SaleEntity::class,
      parentColumns = ["id"],
      childColumns = ["saleId"],
      onDelete = ForeignKey.CASCADE,
    )
  ],
  indices = [Index("saleId"), Index("itemId")],
)
data class SaleLineItemEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val saleId: Long,
  val itemId: Long,
  val itemNameSnapshot: String,
  val itemSkuSnapshot: String,
  val quantity: Int,
  val unitSellPriceCents: Long,
  val unitCostCentsAtSale: Long,
  val lineTotalCents: Long,
  val lineCostCents: Long,
)

data class SaleWithLineItems(
  @Embedded val sale: SaleEntity,
  @Relation(parentColumn = "id", entityColumn = "saleId")
  val lineItems: List<SaleLineItemEntity>,
)

@Entity(
  tableName = "stock_movements",
  indices = [Index("itemId"), Index("createdAt")],
)
data class StockMovementEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val itemId: Long,
  val itemNameSnapshot: String,
  val deltaQuantity: Int,
  val quantityBefore: Int,
  val quantityAfter: Int,
  val reason: String,
  val unitCostCents: Long? = null,
  val referenceId: Long? = null,
  val note: String = "",
  val createdAt: Long = System.currentTimeMillis(),
)
