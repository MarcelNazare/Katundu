package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
  entities = [
    InventoryItemEntity::class,
    SaleEntity::class,
    SaleLineItemEntity::class,
    StockMovementEntity::class,
    FinanceAccountEntity::class,
    MonthlyBudgetEntity::class,
    FinanceTransactionEntity::class,
    RecurringTransactionEntity::class,
  ],
  version = 3,
  exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {
  abstract fun inventoryDao(): InventoryDao
  abstract fun saleDao(): SaleDao
  abstract fun movementDao(): MovementDao
  abstract fun stockTransactionDao(): StockTransactionDao

  abstract fun financeAccountDao(): FinanceAccountDao
  abstract fun monthlyBudgetDao(): MonthlyBudgetDao
  abstract fun financeTransactionDao(): FinanceTransactionDao
  abstract fun recurringTransactionDao(): RecurringTransactionDao
  abstract fun financeLedgerTransactionDao(): FinanceLedgerTransactionDao

  companion object {
    @Volatile
    private var INSTANCE: AppDatabase? = null

    val MIGRATION_1_2 =
      object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
          db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `finance_accounts` (
              `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
              `syncId` TEXT NOT NULL,
              `name` TEXT NOT NULL,
              `accountType` TEXT NOT NULL,
              `balanceCents` INTEGER NOT NULL,
              `archived` INTEGER NOT NULL,
              `createdAt` INTEGER NOT NULL,
              `updatedAt` INTEGER NOT NULL
            )
            """.trimIndent()
          )
          db.execSQL(
            "CREATE UNIQUE INDEX IF NOT EXISTS `index_finance_accounts_syncId` ON `finance_accounts` (`syncId`)"
          )

          db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `finance_budgets` (
              `monthKey` TEXT NOT NULL,
              `monthlyIncomeCents` INTEGER NOT NULL,
              `needsPercent` INTEGER NOT NULL,
              `wantsPercent` INTEGER NOT NULL,
              `savingsPercent` INTEGER NOT NULL,
              `updatedAt` INTEGER NOT NULL,
              PRIMARY KEY(`monthKey`)
            )
            """.trimIndent()
          )

          db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `finance_transactions` (
              `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
              `syncId` TEXT NOT NULL,
              `amountCents` INTEGER NOT NULL,
              `dateMillis` INTEGER NOT NULL,
              `txType` TEXT NOT NULL,
              `category` TEXT NOT NULL,
              `bucket` TEXT NOT NULL,
              `accountId` INTEGER NOT NULL,
              `accountSyncId` TEXT NOT NULL,
              `toAccountId` INTEGER,
              `toAccountSyncId` TEXT,
              `notes` TEXT NOT NULL,
              `receiptPath` TEXT,
              `recurringRuleSyncId` TEXT,
              `createdAt` INTEGER NOT NULL,
              `updatedAt` INTEGER NOT NULL
            )
            """.trimIndent()
          )
          db.execSQL(
            "CREATE UNIQUE INDEX IF NOT EXISTS `index_finance_transactions_syncId` ON `finance_transactions` (`syncId`)"
          )
          db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_finance_transactions_dateMillis` ON `finance_transactions` (`dateMillis`)"
          )
          db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_finance_transactions_accountId` ON `finance_transactions` (`accountId`)"
          )
          db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_finance_transactions_bucket` ON `finance_transactions` (`bucket`)"
          )

          db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `finance_recurring_rules` (
              `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
              `syncId` TEXT NOT NULL,
              `title` TEXT NOT NULL,
              `amountCents` INTEGER NOT NULL,
              `txType` TEXT NOT NULL,
              `category` TEXT NOT NULL,
              `bucket` TEXT NOT NULL,
              `accountId` INTEGER NOT NULL,
              `accountSyncId` TEXT NOT NULL,
              `toAccountId` INTEGER,
              `toAccountSyncId` TEXT,
              `frequency` TEXT NOT NULL,
              `nextDueDateMillis` INTEGER NOT NULL,
              `lastGeneratedMillis` INTEGER,
              `active` INTEGER NOT NULL,
              `notes` TEXT NOT NULL,
              `createdAt` INTEGER NOT NULL,
              `updatedAt` INTEGER NOT NULL
            )
            """.trimIndent()
          )
          db.execSQL(
            "CREATE UNIQUE INDEX IF NOT EXISTS `index_finance_recurring_rules_syncId` ON `finance_recurring_rules` (`syncId`)"
          )
          db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_finance_recurring_rules_nextDueDateMillis` ON `finance_recurring_rules` (`nextDueDateMillis`)"
          )
        }
      }

    val MIGRATION_2_3 =
      object : Migration(2, 3) {
        override fun migrate(db: SupportSQLiteDatabase) {
          db.execSQL("ALTER TABLE `sales` ADD COLUMN `customerName` TEXT NOT NULL DEFAULT ''")
          db.execSQL("ALTER TABLE `sales` ADD COLUMN `customerContact` TEXT NOT NULL DEFAULT ''")
          db.execSQL("ALTER TABLE `sales` ADD COLUMN `cashTenderedCents` INTEGER")
        }
      }

    fun getInstance(context: Context): AppDatabase {
      return INSTANCE ?: synchronized(this) {
        val instance =
          Room.databaseBuilder(
            context.applicationContext,
            AppDatabase::class.java,
            "stock_and_sale.db",
          )
            .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
            .fallbackToDestructiveMigrationOnDowngrade(dropAllTables = true)
            .build()
        INSTANCE = instance
        instance
      }
    }
  }
}
