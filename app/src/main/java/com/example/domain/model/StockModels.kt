package com.example.domain.model

enum class CurrencyOption(
  val code: String,
  val symbol: String,
  val displayName: String,
) {
  ZMW("ZMW", "K", "Zambian Kwacha (K)"),
  USD("USD", "$", "US Dollar ($)"),
  EUR("EUR", "€", "Euro (€)"),
  GBP("GBP", "£", "British Pound (£)"),
  ZAR("ZAR", "R", "South African Rand (R)");

  companion object {
    fun fromCode(code: String): CurrencyOption =
      entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: ZMW
  }
}

enum class ThemePreference(val label: String) {
  SYSTEM("System"),
  LIGHT("Light"),
  DARK("Dark");

  companion object {
    fun fromName(name: String): ThemePreference =
      entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: SYSTEM
  }
}

enum class InventorySortOption(val label: String) {
  RECENT("Recent"),
  LOW_STOCK("Low Stock"),
  NAME("A–Z"),
  VALUE("Value"),
  MARGIN("Margin %"),
}

enum class StockStatus(val label: String) {
  IN_STOCK("In Stock"),
  LOW_STOCK("Low Stock"),
  OUT_OF_STOCK("Out of Stock");

  companion object {
    fun fromCounts(quantity: Int, reorderLevel: Int): StockStatus =
      when {
        quantity <= 0 -> OUT_OF_STOCK
        quantity <= reorderLevel -> LOW_STOCK
        else -> IN_STOCK
      }
  }
}

enum class MovementReason(val code: String, val label: String) {
  PURCHASE("purchase", "Purchase"),
  SALE("sale", "Sale"),
  ADJUSTMENT("adjustment", "Adjustment"),
  RETURN("return", "Return"),
  DAMAGE("damage", "Damage");

  companion object {
    fun fromCode(code: String): MovementReason =
      entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: ADJUSTMENT
  }
}

enum class PaymentMethod(val code: String, val label: String) {
  CASH("cash", "Cash"),
  MOBILE_MONEY("mobile_money", "Mobile Money"),
  CARD("card", "Card"),
  BANK_TRANSFER("bank_transfer", "Bank Transfer");

  companion object {
    fun fromCode(code: String): PaymentMethod =
      entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: CASH
  }
}

enum class SnapshotPeriod(val label: String, val days: Int?) {
  TODAY("Today", 1),
  SEVEN_DAYS("7D", 7),
  THIRTY_DAYS("30D", 30),
  ALL_TIME("All", null),
}

enum class TrendGranularity(val label: String) {
  DAILY("Daily"),
  MONTHLY("Monthly"),
}

enum class DocumentKind(val label: String, val prefix: String) {
  RECEIPT("Receipt", "RCP"),
  INVOICE("Invoice", "INV"),
}

data class AppSettings(
  val currency: CurrencyOption = CurrencyOption.ZMW,
  val showTaxBreakdown: Boolean = false,
  val taxRateBps: Int = 1600, // 16.00%
  val taxInclusive: Boolean = true,
  val useDynamicColor: Boolean = false,
  val themePreference: ThemePreference = ThemePreference.SYSTEM,
  val hasDismissedOnboarding: Boolean = false,
  val hasSeededFinanceAccounts: Boolean = false,
  val cloudSyncEnabled: Boolean = false,
  val lastSyncedAtMillis: Long = 0L,
  val businessName: String = "Katundu Store",
  val businessPhone: String = "",
  val businessAddress: String = "",
  val businessTaxId: String = "",
  val receiptFooter: String = "Thank you for your business!",
)

enum class FeedbackTone {
  SUCCESS,
  INFO,
  ERROR,
}

data class UiFeedback(
  val id: Long,
  val message: String,
  val tone: FeedbackTone = FeedbackTone.INFO,
  val actionLabel: String? = null,
)

data class CartLine(
  val itemId: Long,
  val itemName: String,
  val itemSku: String,
  val unitSellPriceCents: Long,
  val unitCostCents: Long,
  val availableQuantity: Int,
  val quantity: Int,
) {
  val lineTotalCents: Long
    get() = unitSellPriceCents * quantity

  val lineCostCents: Long
    get() = unitCostCents * quantity

  val lineProfitCents: Long
    get() = lineTotalCents - lineCostCents
}

data class TrendBucket(
  val label: String,
  val revenueCents: Long,
  val profitCents: Long,
  val saleCount: Int,
)

data class TopItemStat(
  val itemName: String,
  val unitsSold: Int,
  val revenueCents: Long,
  val profitCents: Long,
) {
  val marginPercent: Double
    get() = if (revenueCents > 0L) (profitCents.toDouble() / revenueCents.toDouble()) * 100.0 else 0.0
}

data class PaymentBreakdown(
  val method: PaymentMethod,
  val totalCents: Long,
  val count: Int,
)

data class ProfitSnapshot(
  val totalInventoryUnits: Int = 0,
  val totalSkuCount: Int = 0,
  val inventoryValueAtCostCents: Long = 0L,
  val inventoryValueAtRetailCents: Long = 0L,
  val potentialProfitCents: Long = 0L,
  val revenueCents: Long = 0L,
  val cogsCents: Long = 0L,
  val grossProfitCents: Long = 0L,
  val marginPercent: Double = 0.0,
  val salesCount: Int = 0,
  val voidedCount: Int = 0,
  val inStockCount: Int = 0,
  val lowStockCount: Int = 0,
  val outOfStockCount: Int = 0,
  val trendBuckets: List<TrendBucket> = emptyList(),
  val topItems: List<TopItemStat> = emptyList(),
  val paymentBreakdown: List<PaymentBreakdown> = emptyList(),
)

data class TaxDisplayInfo(
  val netCents: Long,
  val taxCents: Long,
  val grossCents: Long,
  val ratePercentLabel: String,
  val isInclusive: Boolean,
)
