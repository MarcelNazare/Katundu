package com.example

import android.content.Context
import android.content.Intent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.backup.ReceiptInvoiceGenerator
import com.example.data.local.AppDatabase
import com.example.data.local.SettingsStore
import com.example.data.remote.AppUpdateChecker
import com.example.data.repository.FinanceRepository
import com.example.data.repository.StockSaleRepository
import com.example.domain.model.AccountType
import com.example.domain.model.BudgetBucket
import com.example.domain.model.CartLine
import com.example.domain.model.DocumentKind
import com.example.domain.model.FinanceTxType
import com.example.domain.model.MovementReason
import com.example.domain.model.PaymentMethod
import com.example.domain.model.RecurrenceFrequency
import java.io.File
import java.util.Calendar
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import com.google.firebase.FirebaseApp
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  private lateinit var context: Context
  private lateinit var db: AppDatabase
  private lateinit var settingsStore: SettingsStore
  private lateinit var repository: StockSaleRepository
  private lateinit var financeRepository: FinanceRepository

  @Before
  fun setup() {
    context = ApplicationProvider.getApplicationContext()
    db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
      .allowMainThreadQueries()
      .build()
    settingsStore = SettingsStore(context)
    repository = StockSaleRepository(db, settingsStore)
    financeRepository = FinanceRepository(db, settingsStore, cloudRepository = null)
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

    val secondLoad = runCatching { repository.loadSampleCatalog() }
    assertTrue(secondLoad.isFailure)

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

  @Test
  fun `finance ledger income, expense, transfer, edit, and delete update account balances atomically`() = runTest {
    val checkingId =
      financeRepository.upsertAccount(
        name = "Bank Checking",
        accountType = AccountType.BANK,
        balanceCents = 100_000L,
      )
    val savingsId =
      financeRepository.upsertAccount(
        name = "Savings Vault",
        accountType = AccountType.SAVINGS_VAULT,
        balanceCents = 50_000L,
      )

    val now = System.currentTimeMillis()
    val incomeTxId =
      financeRepository.logTransaction(
        amountCents = 40_000L,
        dateMillis = now,
        txType = FinanceTxType.INCOME,
        category = "Salary",
        bucket = BudgetBucket.INCOME,
        accountId = checkingId,
      )
    assertEquals(140_000L, db.financeAccountDao().getAccountById(checkingId)!!.balanceCents)

    val expenseTxId =
      financeRepository.logTransaction(
        amountCents = 15_000L,
        dateMillis = now,
        txType = FinanceTxType.EXPENSE,
        category = "Groceries",
        bucket = BudgetBucket.NEEDS,
        accountId = checkingId,
      )
    assertEquals(125_000L, db.financeAccountDao().getAccountById(checkingId)!!.balanceCents)

    val transferTxId =
      financeRepository.logTransaction(
        amountCents = 25_000L,
        dateMillis = now,
        txType = FinanceTxType.TRANSFER,
        category = "Savings Deposit",
        bucket = BudgetBucket.SAVINGS,
        accountId = checkingId,
        toAccountId = savingsId,
      )
    assertEquals(100_000L, db.financeAccountDao().getAccountById(checkingId)!!.balanceCents)
    assertEquals(75_000L, db.financeAccountDao().getAccountById(savingsId)!!.balanceCents)

    // Edit expense from 15,000 -> 20,000 reduces checking by 5,000
    financeRepository.updateTransaction(
      txId = expenseTxId,
      amountCents = 20_000L,
      dateMillis = now,
      txType = FinanceTxType.EXPENSE,
      category = "Groceries",
      bucket = BudgetBucket.NEEDS,
      accountId = checkingId,
    )
    assertEquals(95_000L, db.financeAccountDao().getAccountById(checkingId)!!.balanceCents)

    // Delete transfer reverses both accounts cleanly
    financeRepository.deleteTransaction(transferTxId)
    assertEquals(120_000L, db.financeAccountDao().getAccountById(checkingId)!!.balanceCents)
    assertEquals(50_000L, db.financeAccountDao().getAccountById(savingsId)!!.balanceCents)

    // Delete income reverses balance
    financeRepository.deleteTransaction(incomeTxId)
    assertEquals(80_000L, db.financeAccountDao().getAccountById(checkingId)!!.balanceCents)
  }

  @Test
  fun `recurring rules auto-post due occurrences without duplicating across repeated runs`() = runTest {
    val bankId =
      financeRepository.upsertAccount(
        name = "Bank",
        accountType = AccountType.BANK,
        balanceCents = 200_000L,
      )
    val cal =
      Calendar.getInstance().apply {
        add(Calendar.DAY_OF_YEAR, -8)
      }
    val eightDaysAgo = cal.timeInMillis
    val now = System.currentTimeMillis()

    financeRepository.saveRecurringRule(
      title = "Weekly Transit Pass",
      amountCents = 10_000L,
      txType = FinanceTxType.EXPENSE,
      category = "Transport & Fuel",
      bucket = BudgetBucket.NEEDS,
      accountId = bankId,
      frequency = RecurrenceFrequency.WEEKLY,
      nextDueDateMillis = eightDaysAgo,
      active = true,
    )

    // 8 days ago + 1 day ago (two weekly occurrences due up to today)
    val txsAfterFirstRun = financeRepository.allTransactions.first()
    assertEquals(2, txsAfterFirstRun.size)
    assertEquals(180_000L, db.financeAccountDao().getAccountById(bankId)!!.balanceCents)

    // Re-running processDueRecurring on the same day must post 0 new entries
    val secondPosted = financeRepository.processDueRecurring(now)
    assertEquals(0, secondPosted)
    assertEquals(2, financeRepository.allTransactions.first().size)
  }

  @Test
  fun `migration 1 to 2 adds finance tables while preserving existing v1 rows`() {
    val dbName = "migration_test.db"
    context.deleteDatabase(dbName)
    val v1Helper =
      FrameworkSQLiteOpenHelperFactory().create(
        SupportSQLiteOpenHelper.Configuration.builder(context)
          .name(dbName)
          .callback(
            object : SupportSQLiteOpenHelper.Callback(1) {
              override fun onCreate(db: SupportSQLiteDatabase) {
                db.execSQL(
                  "CREATE TABLE IF NOT EXISTS `inventory_items` (" +
                    "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, " +
                    "`sku` TEXT NOT NULL, `category` TEXT NOT NULL, `quantity` INTEGER NOT NULL, " +
                    "`reorderLevel` INTEGER NOT NULL, `costCents` INTEGER NOT NULL, " +
                    "`sellPriceCents` INTEGER NOT NULL, `notes` TEXT NOT NULL, " +
                    "`createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL)"
                )
                db.execSQL(
                  "CREATE TABLE IF NOT EXISTS `sales` (" +
                    "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `saleNumber` TEXT NOT NULL, " +
                    "`paymentMethod` TEXT NOT NULL, `subtotalCents` INTEGER NOT NULL, " +
                    "`discountCents` INTEGER NOT NULL, `totalCents` INTEGER NOT NULL, " +
                    "`totalCostCents` INTEGER NOT NULL, `note` TEXT NOT NULL, " +
                    "`isVoided` INTEGER NOT NULL, `voidedAt` INTEGER, `createdAt` INTEGER NOT NULL)"
                )
                db.execSQL(
                  "CREATE TABLE IF NOT EXISTS `sale_line_items` (" +
                    "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `saleId` INTEGER NOT NULL, " +
                    "`itemId` INTEGER NOT NULL, `itemNameSnapshot` TEXT NOT NULL, " +
                    "`itemSkuSnapshot` TEXT NOT NULL, `quantity` INTEGER NOT NULL, " +
                    "`unitSellPriceCents` INTEGER NOT NULL, `unitCostCentsAtSale` INTEGER NOT NULL, " +
                    "`lineTotalCents` INTEGER NOT NULL, `lineCostCents` INTEGER NOT NULL, " +
                    "FOREIGN KEY(`saleId`) REFERENCES `sales`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE)"
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_sale_line_items_saleId` ON `sale_line_items` (`saleId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_sale_line_items_itemId` ON `sale_line_items` (`itemId`)")
                db.execSQL(
                  "CREATE TABLE IF NOT EXISTS `stock_movements` (" +
                    "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `itemId` INTEGER NOT NULL, " +
                    "`itemNameSnapshot` TEXT NOT NULL, `deltaQuantity` INTEGER NOT NULL, " +
                    "`quantityBefore` INTEGER NOT NULL, `quantityAfter` INTEGER NOT NULL, " +
                    "`reason` TEXT NOT NULL, `unitCostCents` INTEGER, `referenceId` INTEGER, " +
                    "`note` TEXT NOT NULL, `createdAt` INTEGER NOT NULL)"
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_stock_movements_itemId` ON `stock_movements` (`itemId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_stock_movements_createdAt` ON `stock_movements` (`createdAt`)")
                db.execSQL(
                  "INSERT INTO `inventory_items` (name, sku, category, quantity, reorderLevel, costCents, sellPriceCents, notes, createdAt, updatedAt) " +
                    "VALUES ('Soap', 'SOP-1', 'Home', 10, 2, 500, 900, '', 1000, 1000)"
                )
              }

              override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {}
            }
          )
          .build()
      )
    v1Helper.writableDatabase.close()
    v1Helper.close()

    val migratedDb =
      Room.databaseBuilder(context, AppDatabase::class.java, dbName)
        .addMigrations(AppDatabase.MIGRATION_1_2, AppDatabase.MIGRATION_2_3)
        .allowMainThreadQueries()
        .build()

    val items = migratedDb.inventoryDao().let {
      val cursor = migratedDb.openHelper.readableDatabase.query("SELECT name FROM inventory_items")
      val names = mutableListOf<String>()
      while (cursor.moveToNext()) names.add(cursor.getString(0))
      cursor.close()
      names
    }
    assertEquals(listOf("Soap"), items)

    // Verify new v2 finance tables exist and are queryable
    val financeCursor = migratedDb.openHelper.readableDatabase.query("SELECT count(*) FROM finance_accounts")
    assertTrue(financeCursor.moveToFirst())
    assertEquals(0, financeCursor.getInt(0))
    financeCursor.close()

    migratedDb.close()
    context.deleteDatabase(dbName)
  }

  @Test
  fun `migration 2 to 3 adds POS customer and cash tendered columns while preserving v2 sales`() {
    val dbName = "migration_2_3_test.db"
    context.deleteDatabase(dbName)
    val v2Helper =
      FrameworkSQLiteOpenHelperFactory().create(
        SupportSQLiteOpenHelper.Configuration.builder(context)
          .name(dbName)
          .callback(
            object : SupportSQLiteOpenHelper.Callback(2) {
              override fun onCreate(db: SupportSQLiteDatabase) {
                db.execSQL(
                  "CREATE TABLE IF NOT EXISTS `inventory_items` (" +
                    "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, " +
                    "`sku` TEXT NOT NULL, `category` TEXT NOT NULL, `quantity` INTEGER NOT NULL, " +
                    "`reorderLevel` INTEGER NOT NULL, `costCents` INTEGER NOT NULL, " +
                    "`sellPriceCents` INTEGER NOT NULL, `notes` TEXT NOT NULL, " +
                    "`createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL)"
                )
                db.execSQL(
                  "CREATE TABLE IF NOT EXISTS `sales` (" +
                    "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `saleNumber` TEXT NOT NULL, " +
                    "`paymentMethod` TEXT NOT NULL, `subtotalCents` INTEGER NOT NULL, " +
                    "`discountCents` INTEGER NOT NULL, `totalCents` INTEGER NOT NULL, " +
                    "`totalCostCents` INTEGER NOT NULL, `note` TEXT NOT NULL, " +
                    "`isVoided` INTEGER NOT NULL, `voidedAt` INTEGER, `createdAt` INTEGER NOT NULL)"
                )
                db.execSQL(
                  "CREATE TABLE IF NOT EXISTS `sale_line_items` (" +
                    "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `saleId` INTEGER NOT NULL, " +
                    "`itemId` INTEGER NOT NULL, `itemNameSnapshot` TEXT NOT NULL, " +
                    "`itemSkuSnapshot` TEXT NOT NULL, `quantity` INTEGER NOT NULL, " +
                    "`unitSellPriceCents` INTEGER NOT NULL, `unitCostCentsAtSale` INTEGER NOT NULL, " +
                    "`lineTotalCents` INTEGER NOT NULL, `lineCostCents` INTEGER NOT NULL, " +
                    "FOREIGN KEY(`saleId`) REFERENCES `sales`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE)"
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_sale_line_items_saleId` ON `sale_line_items` (`saleId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_sale_line_items_itemId` ON `sale_line_items` (`itemId`)")
                db.execSQL(
                  "CREATE TABLE IF NOT EXISTS `stock_movements` (" +
                    "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `itemId` INTEGER NOT NULL, " +
                    "`itemNameSnapshot` TEXT NOT NULL, `deltaQuantity` INTEGER NOT NULL, " +
                    "`quantityBefore` INTEGER NOT NULL, `quantityAfter` INTEGER NOT NULL, " +
                    "`reason` TEXT NOT NULL, `unitCostCents` INTEGER, `referenceId` INTEGER, " +
                    "`note` TEXT NOT NULL, `createdAt` INTEGER NOT NULL)"
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_stock_movements_itemId` ON `stock_movements` (`itemId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_stock_movements_createdAt` ON `stock_movements` (`createdAt`)")
                AppDatabase.MIGRATION_1_2.migrate(db)
                db.execSQL(
                  "INSERT INTO `sales` (saleNumber, paymentMethod, subtotalCents, discountCents, totalCents, totalCostCents, note, isVoided, voidedAt, createdAt) " +
                    "VALUES ('S-LEGACY-01', 'cash', 1500, 0, 1500, 900, 'Legacy sale', 0, NULL, 1000)"
                )
              }

              override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {}
            }
          )
          .build()
      )
    v2Helper.writableDatabase.close()
    v2Helper.close()

    val migratedDb =
      Room.databaseBuilder(context, AppDatabase::class.java, dbName)
        .addMigrations(AppDatabase.MIGRATION_1_2, AppDatabase.MIGRATION_2_3)
        .allowMainThreadQueries()
        .build()

    val cursor =
      migratedDb.openHelper.readableDatabase.query(
        "SELECT saleNumber, customerName, customerContact, cashTenderedCents FROM sales"
      )
    assertTrue(cursor.moveToFirst())
    assertEquals("S-LEGACY-01", cursor.getString(0))
    assertEquals("", cursor.getString(1))
    assertEquals("", cursor.getString(2))
    assertTrue(cursor.isNull(3))
    cursor.close()

    migratedDb.close()
    context.deleteDatabase(dbName)
  }

  @Test
  fun `digital receipt and invoice share intents, FileProvider URI, and backup roundtrip preserve POS fields`() = runTest {
    repository.updateBusinessProfile(
      name = "Katundu Hardware",
      phone = "+260 97 555 0199",
      address = "Great East Rd",
      taxId = "TPIN-889900",
      footer = "Goods once sold are warranted for 7 days.",
    )
    val itemId =
      repository.addItem(
        name = "Brass Padlock 50mm",
        sku = "HW-50",
        category = "Hardware",
        initialQuantity = 10,
        reorderLevel = 2,
        costCents = 3000L,
        sellPriceCents = 5500L,
        notes = "",
      )
    val saleId =
      repository.recordSale(
        lines =
          listOf(
            CartLine(
              itemId = itemId,
              itemName = "Brass Padlock 50mm",
              itemSku = "HW-50",
              unitSellPriceCents = 5500L,
              unitCostCents = 3000L,
              availableQuantity = 10,
              quantity = 2,
            )
          ),
        discountCents = 500L,
        paymentMethod = PaymentMethod.CASH,
        note = "Invoice requested",
        customerName = "Banda Builders",
        customerContact = "accounts@banda.zm",
        cashTenderedCents = 12000L,
      )

    val saleWithLines = repository.getSaleWithLinesById(saleId)!!
    assertEquals("Banda Builders", saleWithLines.sale.customerName)
    assertEquals("accounts@banda.zm", saleWithLines.sale.customerContact)
    assertEquals(12000L, saleWithLines.sale.cashTenderedCents)

    val currentSettings = repository.settingsFlow.first()
    assertEquals("Katundu Hardware", currentSettings.businessName)

    val shareText = ReceiptInvoiceGenerator.buildShareText(saleWithLines, currentSettings, DocumentKind.INVOICE)
    assertTrue(shareText.contains("KATUNDU HARDWARE"))
    assertTrue(shareText.contains("Banda Builders"))
    val textIntent = ReceiptInvoiceGenerator.createShareTextIntent(shareText, saleWithLines.sale.saleNumber, DocumentKind.INVOICE)
    assertEquals(Intent.ACTION_CHOOSER, textIntent.action)

    val sharedDir = File(context.cacheDir, "shared_docs").apply { mkdirs() }
    val pdfFile = File(sharedDir, ReceiptInvoiceGenerator.suggestedPdfFilename(saleWithLines.sale.saleNumber, DocumentKind.INVOICE))
    pdfFile.writeBytes("%PDF-1.4\n".toByteArray())
    val uri = ReceiptInvoiceGenerator.getShareablePdfUri(context, pdfFile)
    assertTrue(uri.toString().contains("fileprovider"))
    val pdfIntent = ReceiptInvoiceGenerator.createSharePdfIntent(context, pdfFile, saleWithLines.sale.saleNumber, DocumentKind.INVOICE)
    assertEquals(Intent.ACTION_CHOOSER, pdfIntent.action)

    val json = repository.exportJsonBackup()
    repository.clearAllData()
    repository.importJsonBackup(json)
    val restoredSale = repository.allSales.first().first()
    assertEquals("Banda Builders", restoredSale.sale.customerName)
    assertEquals(12000L, restoredSale.sale.cashTenderedCents)
  }

  @Test
  fun `app update checker parses GitHub release JSON preferring signed APK and creates view intent`() {
    val sampleJson =
      """
      {
        "tag_name": "v1.2.0",
        "name": "Katundu Release v1.2.0",
        "body": "Adds digital invoices and easier APK updates.",
        "html_url": "https://github.com/MarcelNazare/Katundu/releases/tag/v1.2.0",
        "published_at": "2026-12-13T12:00:00Z",
        "assets": [
          {
            "name": "Katundu-v1.2.0-unsigned.apk",
            "browser_download_url": "https://github.com/MarcelNazare/Katundu/releases/download/v1.2.0/Katundu-v1.2.0-unsigned.apk",
            "size": 10000000
          },
          {
            "name": "Katundu-v1.2.0.apk",
            "browser_download_url": "https://github.com/MarcelNazare/Katundu/releases/download/v1.2.0/Katundu-v1.2.0.apk",
            "size": 12582912
          }
        ]
      }
      """.trimIndent()

    val info = AppUpdateChecker.parseReleaseJson(sampleJson)
    assertEquals("v1.2.0", info.tagName)
    assertEquals("Katundu Release v1.2.0", info.releaseName)
    assertEquals("Adds digital invoices and easier APK updates.", info.releaseNotes)
    assertEquals("Katundu-v1.2.0.apk", info.apkAsset?.name)
    assertEquals(12582912L, info.apkAsset?.sizeBytes)

    val viewIntent = AppUpdateChecker.openExternalUrlIntent(info.apkAsset!!.downloadUrl)
    assertEquals(Intent.ACTION_VIEW, viewIntent.action)
    assertEquals(info.apkAsset.downloadUrl, viewIntent.dataString)
  }

  @Test
  fun `main activity launches and renders splash and home screen without crashing`() {
    val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
    val activity = controller.get()
    assertTrue(!activity.isFinishing)
    controller.pause().stop().destroy()
  }
}
