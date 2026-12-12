package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
import com.example.data.local.SettingsStore
import com.example.data.repository.StockSaleRepository
import com.example.domain.model.CartLine
import com.example.domain.model.MovementReason
import com.example.domain.model.PaymentMethod
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  private lateinit var context: Context
  private lateinit var db: AppDatabase
  private lateinit var repository: StockSaleRepository

  @Before
  fun setup() {
    context = ApplicationProvider.getApplicationContext()
    db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
      .allowMainThreadQueries()
      .build()
    repository = StockSaleRepository(db, SettingsStore(context))
  }

  @After
  fun teardown() {
    db.close()
  }

  @Test
  fun `app name matches Katundu`() {
    assertEquals("Katundu", context.getString(R.string.app_name))
  }

  @Test
  fun `sale locks unit cost, blocks oversell, and void restores stock`() = runTest {
    val itemId =
      repository.addItem(
        name = "Arabica Beans 250g",
        sku = "COF-250",
        category = "Coffee",
        initialQuantity = 5,
        reorderLevel = 2,
        costCents = 4000L,
        sellPriceCents = 7500L,
        notes = "",
      )

    // Attempt oversell -> must fail
    val oversellResult = runCatching {
      repository.recordSale(
        lines =
          listOf(
            CartLine(
              itemId = itemId,
              itemName = "Arabica Beans 250g",
              itemSku = "COF-250",
              unitSellPriceCents = 7500L,
              unitCostCents = 4000L,
              availableQuantity = 5,
              quantity = 6,
            )
          ),
        discountCents = 0L,
        paymentMethod = PaymentMethod.MOBILE_MONEY,
        note = "",
      )
    }
    assertTrue(oversellResult.isFailure)

    // Valid sale of 3 units
    val saleId =
      repository.recordSale(
        lines =
          listOf(
            CartLine(
              itemId = itemId,
              itemName = "Arabica Beans 250g",
              itemSku = "COF-250",
              unitSellPriceCents = 7500L,
              unitCostCents = 4000L,
              availableQuantity = 5,
              quantity = 3,
            )
          ),
        discountCents = 500L,
        paymentMethod = PaymentMethod.CASH,
        note = "Counter sale",
      )

    val itemAfterSale = repository.allItems.first().first { it.id == itemId }
    assertEquals(2, itemAfterSale.quantity)

    // Restock at higher unit cost and update reference cost
    repository.restockItem(
      itemId = itemId,
      addedQuantity = 8,
      unitCostCents = 5000L,
      updateReferenceCost = true,
      note = "New batch",
    )
    val itemAfterRestock = repository.allItems.first().first { it.id == itemId }
    assertEquals(10, itemAfterRestock.quantity)
    assertEquals(5000L, itemAfterRestock.costCents)

    // Prior sale must still have locked-in unitCostCentsAtSale = 4000L
    val recordedSale = repository.allSales.first().first { it.sale.id == saleId }
    assertEquals(12000L, recordedSale.sale.totalCostCents)
    assertEquals(22000L, recordedSale.sale.totalCents)
    assertEquals(4000L, recordedSale.lineItems.first().unitCostCentsAtSale)

    // Void sale restores the 3 sold units (10 + 3 = 13) and logs RETURN movement
    repository.voidSale(saleId)
    val itemAfterVoid = repository.allItems.first().first { it.id == itemId }
    assertEquals(13, itemAfterVoid.quantity)

    val movements = repository.allMovements.first()
    assertTrue(movements.any { it.reason == MovementReason.RETURN.code && it.deltaQuantity == 3 })
  }

  @Test
  fun `json backup and csv inventory roundtrip preserves exact values`() = runTest {
    repository.addItem(
      name = "Canvas Tote",
      sku = "BAG-01",
      category = "Bags",
      initialQuantity = 4,
      reorderLevel = 2,
      costCents = 1550L,
      sellPriceCents = 3000L,
      notes = "Natural",
    )

    val json = repository.exportJsonBackup()
    val csv = repository.exportInventoryCsv()

    // Wipe via restoring empty-ish or re-importing JSON
    val (itemsCount, _, _) = repository.importJsonBackup(json)
    assertEquals(1, itemsCount)

    val importedCsvCount = repository.importInventoryCsv(csv)
    assertEquals(1, importedCsvCount)
    val item = repository.allItems.first().first()
    assertEquals("Canvas Tote", item.name)
    assertEquals(1550L, item.costCents)
    assertEquals(3000L, item.sellPriceCents)
  }

  @Test
  fun `loadSampleCatalog seeds items and sales only on empty store, and clearAllData wipes cleanly`() = runTest {
    repository.loadSampleCatalog()

    val seededItems = repository.allItems.first()
    val seededSales = repository.allSales.first()
    val seededMovements = repository.allMovements.first()
    assertEquals(4, seededItems.size)
    assertEquals(2, seededSales.size)
    assertTrue(seededMovements.isNotEmpty())

    // Calling loadSampleCatalog again when inventory is non-empty should fail gracefully
    val secondLoad = runCatching { repository.loadSampleCatalog() }
    assertTrue(secondLoad.isFailure)

    // Clear all local data wipes items, sales, and movements
    repository.clearAllData()
    assertEquals(0, repository.allItems.first().size)
    assertEquals(0, repository.allSales.first().size)
    assertEquals(0, repository.allMovements.first().size)
  }

  @Test
  fun `onboarding dismissed state persists in settingsFlow`() = runTest {
    assertEquals(false, repository.settingsFlow.first().hasDismissedOnboarding)
    repository.updateOnboardingDismissed(true)
    assertEquals(true, repository.settingsFlow.first().hasDismissedOnboarding)
  }
}
