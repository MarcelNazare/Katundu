package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
  entities = [
    InventoryItemEntity::class,
    SaleEntity::class,
    SaleLineItemEntity::class,
    StockMovementEntity::class,
  ],
  version = 1,
  exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {
  abstract fun inventoryDao(): InventoryDao
  abstract fun saleDao(): SaleDao
  abstract fun movementDao(): MovementDao
  abstract fun stockTransactionDao(): StockTransactionDao

  companion object {
    @Volatile
    private var INSTANCE: AppDatabase? = null

    fun getInstance(context: Context): AppDatabase {
      return INSTANCE ?: synchronized(this) {
        val instance =
          Room.databaseBuilder(
            context.applicationContext,
            AppDatabase::class.java,
            "stock_and_sale.db",
          ).build()
        INSTANCE = instance
        instance
      }
    }
  }
}
