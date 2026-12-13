package com.example.data.backup

import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class StockSaleBackup(
  val schemaVersion: Int = 1,
  val exportedAt: Long = System.currentTimeMillis(),
  val settings: BackupSettings = BackupSettings(),
  val items: List<BackupItem> = emptyList(),
  val sales: List<BackupSale> = emptyList(),
  val movements: List<BackupMovement> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class BackupSettings(
  val currencyCode: String = "ZMW",
  val showTaxBreakdown: Boolean = false,
  val taxRateBps: Int = 1600,
  val taxInclusive: Boolean = true,
  val businessName: String = "Katundu Store",
  val businessPhone: String = "",
  val businessAddress: String = "",
  val businessTaxId: String = "",
  val receiptFooter: String = "Thank you for your business!",
)

@JsonClass(generateAdapter = true)
data class BackupItem(
  val id: Long,
  val name: String,
  val sku: String,
  val category: String,
  val quantity: Int,
  val reorderLevel: Int,
  val costCents: Long,
  val sellPriceCents: Long,
  val notes: String,
  val createdAt: Long,
  val updatedAt: Long,
)

@JsonClass(generateAdapter = true)
data class BackupSale(
  val id: Long,
  val saleNumber: String,
  val paymentMethod: String,
  val subtotalCents: Long,
  val discountCents: Long,
  val totalCents: Long,
  val totalCostCents: Long,
  val note: String,
  val customerName: String = "",
  val customerContact: String = "",
  val cashTenderedCents: Long? = null,
  val isVoided: Boolean,
  val voidedAt: Long?,
  val createdAt: Long,
  val lineItems: List<BackupSaleLine>,
)

@JsonClass(generateAdapter = true)
data class BackupSaleLine(
  val id: Long,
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

@JsonClass(generateAdapter = true)
data class BackupMovement(
  val id: Long,
  val itemId: Long,
  val itemNameSnapshot: String,
  val deltaQuantity: Int,
  val quantityBefore: Int,
  val quantityAfter: Int,
  val reason: String,
  val unitCostCents: Long?,
  val referenceId: Long?,
  val note: String,
  val createdAt: Long,
)
