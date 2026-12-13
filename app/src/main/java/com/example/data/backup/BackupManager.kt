package com.example.data.backup

import com.example.data.local.InventoryItemEntity
import com.example.data.local.SaleEntity
import com.example.data.local.SaleLineItemEntity
import com.example.data.local.SaleWithLineItems
import com.example.data.local.StockMovementEntity
import com.example.domain.model.AppSettings
import com.example.domain.model.MoneyFormat
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory

class BackupManager {
  private val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
  private val backupAdapter = moshi.adapter(StockSaleBackup::class.java).indent("  ")

  fun serializeBackupJson(
    settings: AppSettings,
    items: List<InventoryItemEntity>,
    sales: List<SaleWithLineItems>,
    movements: List<StockMovementEntity>,
  ): String {
    val dto =
      StockSaleBackup(
        schemaVersion = 1,
        exportedAt = System.currentTimeMillis(),
        settings =
          BackupSettings(
            currencyCode = settings.currency.code,
            showTaxBreakdown = settings.showTaxBreakdown,
            taxRateBps = settings.taxRateBps,
            taxInclusive = settings.taxInclusive,
            businessName = settings.businessName,
            businessPhone = settings.businessPhone,
            businessAddress = settings.businessAddress,
            businessTaxId = settings.businessTaxId,
            receiptFooter = settings.receiptFooter,
          ),
        items =
          items.map {
            BackupItem(
              id = it.id,
              name = it.name,
              sku = it.sku,
              category = it.category,
              quantity = it.quantity,
              reorderLevel = it.reorderLevel,
              costCents = it.costCents,
              sellPriceCents = it.sellPriceCents,
              notes = it.notes,
              createdAt = it.createdAt,
              updatedAt = it.updatedAt,
            )
          },
        sales =
          sales.map { sw ->
            val s = sw.sale
            BackupSale(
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
              lineItems =
                sw.lineItems.map { line ->
                  BackupSaleLine(
                    id = line.id,
                    saleId = line.saleId,
                    itemId = line.itemId,
                    itemNameSnapshot = line.itemNameSnapshot,
                    itemSkuSnapshot = line.itemSkuSnapshot,
                    quantity = line.quantity,
                    unitSellPriceCents = line.unitSellPriceCents,
                    unitCostCentsAtSale = line.unitCostCentsAtSale,
                    lineTotalCents = line.lineTotalCents,
                    lineCostCents = line.lineCostCents,
                  )
                },
            )
          },
        movements =
          movements.map { m ->
            BackupMovement(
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
          },
      )
    return backupAdapter.toJson(dto)
  }

  fun parseBackupJson(json: String): StockSaleBackup {
    val parsed = backupAdapter.fromJson(json) ?: throw IllegalArgumentException("Invalid JSON backup file.")
    return parsed
  }

  fun exportInventoryCsv(items: List<InventoryItemEntity>): String {
    val sb = StringBuilder()
    sb.appendLine("id,name,sku,category,quantity,reorder_level,cost_cents,sell_price_cents,cost,sell_price,notes")
    for (item in items) {
      sb.appendLine(
        listOf(
          item.id.toString(),
          csvEscape(item.name),
          csvEscape(item.sku),
          csvEscape(item.category),
          item.quantity.toString(),
          item.reorderLevel.toString(),
          item.costCents.toString(),
          item.sellPriceCents.toString(),
          MoneyFormat.formatCentsPlain(item.costCents),
          MoneyFormat.formatCentsPlain(item.sellPriceCents),
          csvEscape(item.notes),
        ).joinToString(",")
      )
    }
    return sb.toString()
  }

  fun exportSalesCsv(sales: List<SaleWithLineItems>): String {
    val sb = StringBuilder()
    sb.appendLine(
      "sale_id,sale_number,created_at,payment_method,status,subtotal_cents,discount_cents,total_cents,total_cost_cents,gross_profit_cents,items_summary,note"
    )
    for (sw in sales) {
      val s = sw.sale
      val profit = s.totalCents - s.totalCostCents
      val summary = sw.lineItems.joinToString(" | ") { "${it.quantity}x ${it.itemNameSnapshot}" }
      sb.appendLine(
        listOf(
          s.id.toString(),
          csvEscape(s.saleNumber),
          MoneyFormat.formatTimestamp(s.createdAt),
          csvEscape(s.paymentMethod),
          if (s.isVoided) "VOIDED" else "COMPLETED",
          s.subtotalCents.toString(),
          s.discountCents.toString(),
          s.totalCents.toString(),
          s.totalCostCents.toString(),
          profit.toString(),
          csvEscape(summary),
          csvEscape(s.note),
        ).joinToString(",")
      )
    }
    return sb.toString()
  }

  fun exportMovementsCsv(movements: List<StockMovementEntity>): String {
    val sb = StringBuilder()
    sb.appendLine(
      "id,created_at,item_id,item_name,reason,delta_quantity,quantity_before,quantity_after,unit_cost_cents,reference_id,note"
    )
    for (m in movements) {
      sb.appendLine(
        listOf(
          m.id.toString(),
          MoneyFormat.formatTimestamp(m.createdAt),
          m.itemId.toString(),
          csvEscape(m.itemNameSnapshot),
          csvEscape(m.reason),
          m.deltaQuantity.toString(),
          m.quantityBefore.toString(),
          m.quantityAfter.toString(),
          m.unitCostCents?.toString().orEmpty(),
          m.referenceId?.toString().orEmpty(),
          csvEscape(m.note),
        ).joinToString(",")
      )
    }
    return sb.toString()
  }

  fun parseInventoryCsv(csvText: String): List<InventoryItemEntity> {
    val rows = parseCsvRows(csvText).filter { row -> row.any { it.isNotBlank() } }
    if (rows.size < 2) {
      throw IllegalArgumentException("CSV file must contain a header row and at least one item row.")
    }
    val headers = rows.first().map { it.trim().lowercase() }
    val idxName = headers.indexOfFirst { it == "name" || it == "item" || it == "item_name" }
    if (idxName < 0) {
      throw IllegalArgumentException("CSV header must include a 'name' column.")
    }
    val idxSku = headers.indexOfFirst { it == "sku" || it == "barcode" }
    val idxCat = headers.indexOfFirst { it == "category" }
    val idxQty = headers.indexOfFirst { it == "quantity" || it == "qty" || it == "stock" }
    val idxReorder = headers.indexOfFirst { it == "reorder_level" || it == "reorder" || it == "min_stock" }
    val idxCostCents = headers.indexOfFirst { it == "cost_cents" }
    val idxCost = headers.indexOfFirst { it == "cost" || it == "unit_cost" }
    val idxSellCents = headers.indexOfFirst { it == "sell_price_cents" || it == "price_cents" }
    val idxSell = headers.indexOfFirst { it == "sell_price" || it == "price" || it == "retail_price" }
    val idxNotes = headers.indexOfFirst { it == "notes" || it == "note" }

    val now = System.currentTimeMillis()
    val result = mutableListOf<InventoryItemEntity>()

    for (row in rows.drop(1)) {
      val name = row.getOrNull(idxName)?.trim().orEmpty()
      if (name.isEmpty()) continue
      val sku = if (idxSku >= 0) row.getOrNull(idxSku)?.trim().orEmpty() else ""
      val category = if (idxCat >= 0) row.getOrNull(idxCat)?.trim().orEmpty().ifBlank { "General" } else "General"
      val qty = if (idxQty >= 0) row.getOrNull(idxQty)?.trim()?.toIntOrNull()?.coerceAtLeast(0) ?: 0 else 0
      val reorder = if (idxReorder >= 0) row.getOrNull(idxReorder)?.trim()?.toIntOrNull()?.coerceAtLeast(0) ?: 5 else 5

      val costCents =
        when {
          idxCostCents >= 0 && !row.getOrNull(idxCostCents).isNullOrBlank() ->
            row.getOrNull(idxCostCents)!!.trim().toLongOrNull()?.coerceAtLeast(0L) ?: 0L
          idxCost >= 0 && !row.getOrNull(idxCost).isNullOrBlank() ->
            MoneyFormat.parseCentsOrNull(row.getOrNull(idxCost)!!) ?: 0L
          else -> 0L
        }

      val sellCents =
        when {
          idxSellCents >= 0 && !row.getOrNull(idxSellCents).isNullOrBlank() ->
            row.getOrNull(idxSellCents)!!.trim().toLongOrNull()?.coerceAtLeast(0L) ?: 0L
          idxSell >= 0 && !row.getOrNull(idxSell).isNullOrBlank() ->
            MoneyFormat.parseCentsOrNull(row.getOrNull(idxSell)!!) ?: 0L
          else -> 0L
        }

      val notes = if (idxNotes >= 0) row.getOrNull(idxNotes)?.trim().orEmpty() else ""

      result.add(
        InventoryItemEntity(
          name = name,
          sku = sku,
          category = category,
          quantity = qty,
          reorderLevel = reorder,
          costCents = costCents,
          sellPriceCents = sellCents,
          notes = notes,
          createdAt = now,
          updatedAt = now,
        )
      )
    }
    if (result.isEmpty()) {
      throw IllegalArgumentException("No valid inventory items found in CSV.")
    }
    return result
  }

  private fun csvEscape(value: String): String {
    val needsQuotes = value.contains(',') || value.contains('"') || value.contains('\n') || value.contains('\r')
    return if (needsQuotes) "\"${value.replace("\"", "\"\"")}\"" else value
  }

  private fun parseCsvRows(input: String): List<List<String>> {
    val rows = mutableListOf<List<String>>()
    val currentRow = mutableListOf<String>()
    val currentField = StringBuilder()
    var inQuotes = false
    var i = 0
    while (i < input.length) {
      val ch = input[i]
      when {
        inQuotes -> {
          if (ch == '"') {
            if (i + 1 < input.length && input[i + 1] == '"') {
              currentField.append('"')
              i++
            } else {
              inQuotes = false
            }
          } else {
            currentField.append(ch)
          }
        }
        ch == '"' -> inQuotes = true
        ch == ',' -> {
          currentRow.add(currentField.toString())
          currentField.setLength(0)
        }
        ch == '\n' || ch == '\r' -> {
          if (ch == '\r' && i + 1 < input.length && input[i + 1] == '\n') {
            i++
          }
          currentRow.add(currentField.toString())
          currentField.setLength(0)
          rows.add(currentRow.toList())
          currentRow.clear()
        }
        else -> currentField.append(ch)
      }
      i++
    }
    if (currentField.isNotEmpty() || currentRow.isNotEmpty()) {
      currentRow.add(currentField.toString())
      rows.add(currentRow.toList())
    }
    return rows
  }
}
