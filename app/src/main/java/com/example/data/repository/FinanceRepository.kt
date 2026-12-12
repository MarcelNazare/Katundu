package com.example.data.repository

import com.example.data.backup.FinanceCsvExporter
import com.example.data.backup.ReceiptPhotoStorage
import com.example.data.local.AppDatabase
import com.example.data.local.FinanceAccountEntity
import com.example.data.local.FinanceTransactionEntity
import com.example.data.local.MonthlyBudgetEntity
import com.example.data.local.RecurringTransactionEntity
import com.example.data.local.SettingsStore
import com.example.data.remote.CloudSyncSummary
import com.example.data.remote.FinanceCloudRepository
import com.example.domain.model.AccountType
import com.example.domain.model.BudgetAllocationSummary
import com.example.domain.model.BudgetAllocatorEngine
import com.example.domain.model.BudgetBucket
import com.example.domain.model.CurrencyOption
import com.example.domain.model.FinanceDateHelper
import com.example.domain.model.FinanceMonthSummary
import com.example.domain.model.FinanceTxType
import com.example.domain.model.MonthlyCashFlowPoint
import com.example.domain.model.RecurrenceFrequency
import java.util.Calendar
import java.util.UUID
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

class FinanceRepository(
  private val db: AppDatabase,
  private val settingsStore: SettingsStore,
  private val cloudRepository: FinanceCloudRepository? = null,
) {
  private val accountDao = db.financeAccountDao()
  private val budgetDao = db.monthlyBudgetDao()
  private val txDao = db.financeTransactionDao()
  private val recurringDao = db.recurringTransactionDao()
  private val ledgerTxDao = db.financeLedgerTransactionDao()

  val allAccounts: Flow<List<FinanceAccountEntity>> = accountDao.observeAllAccounts()
  val allBudgets: Flow<List<MonthlyBudgetEntity>> = budgetDao.observeAllBudgets()
  val allTransactions: Flow<List<FinanceTransactionEntity>> = txDao.observeAllTransactions()
  val allRecurringRules: Flow<List<RecurringTransactionEntity>> = recurringDao.observeAllRecurring()

  suspend fun ensureStarterAccountsSeeded() {
    val settings = settingsStore.settingsFlow.first()
    val existing = accountDao.getAllAccountsOnce()
    if (!settings.hasSeededFinanceAccounts && existing.isEmpty()) {
      val now = System.currentTimeMillis()
      accountDao.insertAccount(
        FinanceAccountEntity(
          syncId = UUID.randomUUID().toString(),
          name = "Cash Wallet",
          accountType = AccountType.CASH.name,
          balanceCents = 0L,
          createdAt = now,
          updatedAt = now,
        )
      )
      accountDao.insertAccount(
        FinanceAccountEntity(
          syncId = UUID.randomUUID().toString(),
          name = "Mobile Money",
          accountType = AccountType.MOBILE_MONEY.name,
          balanceCents = 0L,
          createdAt = now + 1,
          updatedAt = now + 1,
        )
      )
      accountDao.insertAccount(
        FinanceAccountEntity(
          syncId = UUID.randomUUID().toString(),
          name = "Bank Checking",
          accountType = AccountType.BANK.name,
          balanceCents = 0L,
          createdAt = now + 2,
          updatedAt = now + 2,
        )
      )
      settingsStore.markFinanceAccountsSeeded(true)
    } else if (!settings.hasSeededFinanceAccounts && existing.isNotEmpty()) {
      settingsStore.markFinanceAccountsSeeded(true)
    }
  }

  suspend fun processDueRecurring(nowMillis: Long = System.currentTimeMillis()): Int {
    return ledgerTxDao.processDueRecurringRules(
      accountDao = accountDao,
      txDao = txDao,
      recurringDao = recurringDao,
      nowMillis = nowMillis,
    )
  }

  suspend fun upsertAccount(
    accountId: Long? = null,
    name: String,
    accountType: AccountType,
    balanceCents: Long,
    archived: Boolean = false,
  ): Long {
    val cleanName = name.trim().take(60)
    require(cleanName.isNotEmpty()) { "Account name is required." }
    val now = System.currentTimeMillis()
    return if (accountId == null) {
      accountDao.insertAccount(
        FinanceAccountEntity(
          syncId = UUID.randomUUID().toString(),
          name = cleanName,
          accountType = accountType.name,
          balanceCents = balanceCents,
          archived = archived,
          createdAt = now,
          updatedAt = now,
        )
      )
    } else {
      val existing =
        accountDao.getAccountById(accountId) ?: throw IllegalArgumentException("Account not found.")
      accountDao.updateAccount(
        existing.copy(
          name = cleanName,
          accountType = accountType.name,
          balanceCents = balanceCents,
          archived = archived,
          updatedAt = now,
        )
      )
      accountId
    }
  }

  suspend fun deleteAccount(account: FinanceAccountEntity) {
    val txs = txDao.getAllTransactionsOnce()
    if (txs.any { it.accountId == account.id || it.toAccountId == account.id }) {
      accountDao.updateAccount(
        account.copy(archived = true, updatedAt = System.currentTimeMillis())
      )
    } else {
      accountDao.deleteAccountById(account.id)
      cloudRepository?.deleteRemoteDocumentIfSignedIn("financeAccounts", account.syncId)
    }
  }

  suspend fun saveMonthlyBudget(
    monthKey: String,
    monthlyIncomeCents: Long,
    needsPercent: Int,
    wantsPercent: Int,
    savingsPercent: Int,
  ) {
    require(monthlyIncomeCents >= 0L) { "Monthly income cannot be negative." }
    val normalized =
      BudgetAllocatorEngine.normalizePercentages(needsPercent, wantsPercent, savingsPercent)
    budgetDao.upsertBudget(
      MonthlyBudgetEntity(
        monthKey = monthKey,
        monthlyIncomeCents = monthlyIncomeCents,
        needsPercent = normalized.first,
        wantsPercent = normalized.second,
        savingsPercent = normalized.third,
        updatedAt = System.currentTimeMillis(),
      )
    )
  }

  suspend fun logTransaction(
    amountCents: Long,
    dateMillis: Long,
    txType: FinanceTxType,
    category: String,
    bucket: BudgetBucket,
    accountId: Long,
    toAccountId: Long? = null,
    notes: String = "",
    receiptPath: String? = null,
    recurringRuleSyncId: String? = null,
  ): Long {
    val cleanCategory = category.trim().take(60).ifBlank { "Other" }
    val normalizedBucket =
      when (txType) {
        FinanceTxType.INCOME -> BudgetBucket.INCOME
        FinanceTxType.TRANSFER ->
          if (bucket == BudgetBucket.SAVINGS) BudgetBucket.SAVINGS else BudgetBucket.TRANSFER
        FinanceTxType.EXPENSE ->
          if (bucket in BudgetBucket.ruleBuckets) bucket else BudgetBucket.WANTS
      }
    return ledgerTxDao.recordFinanceTransaction(
      accountDao = accountDao,
      txDao = txDao,
      tx =
        FinanceTransactionEntity(
          syncId = UUID.randomUUID().toString(),
          amountCents = amountCents,
          dateMillis = dateMillis,
          txType = txType.name,
          category = cleanCategory,
          bucket = normalizedBucket.name,
          accountId = accountId,
          accountSyncId = "",
          toAccountId = toAccountId,
          toAccountSyncId = null,
          notes = notes.trim().take(300),
          receiptPath = receiptPath,
          recurringRuleSyncId = recurringRuleSyncId,
        ),
    )
  }

  suspend fun updateTransaction(
    txId: Long,
    amountCents: Long,
    dateMillis: Long,
    txType: FinanceTxType,
    category: String,
    bucket: BudgetBucket,
    accountId: Long,
    toAccountId: Long? = null,
    notes: String = "",
    receiptPath: String? = null,
  ) {
    val existing =
      txDao.getTransactionById(txId) ?: throw IllegalArgumentException("Transaction not found.")
    if (existing.receiptPath != null && existing.receiptPath != receiptPath) {
      ReceiptPhotoStorage.deleteReceiptFile(existing.receiptPath)
    }
    val cleanCategory = category.trim().take(60).ifBlank { "Other" }
    val normalizedBucket =
      when (txType) {
        FinanceTxType.INCOME -> BudgetBucket.INCOME
        FinanceTxType.TRANSFER ->
          if (bucket == BudgetBucket.SAVINGS) BudgetBucket.SAVINGS else BudgetBucket.TRANSFER
        FinanceTxType.EXPENSE ->
          if (bucket in BudgetBucket.ruleBuckets) bucket else BudgetBucket.WANTS
      }
    ledgerTxDao.updateFinanceTransaction(
      accountDao = accountDao,
      txDao = txDao,
      updatedTx =
        existing.copy(
          amountCents = amountCents,
          dateMillis = dateMillis,
          txType = txType.name,
          category = cleanCategory,
          bucket = normalizedBucket.name,
          accountId = accountId,
          toAccountId = toAccountId,
          notes = notes.trim().take(300),
          receiptPath = receiptPath,
        ),
    )
  }

  suspend fun deleteTransaction(txId: Long) {
    val deleted =
      ledgerTxDao.deleteFinanceTransaction(
        accountDao = accountDao,
        txDao = txDao,
        txId = txId,
      )
    if (deleted != null) {
      ReceiptPhotoStorage.deleteReceiptFile(deleted.receiptPath)
      cloudRepository?.deleteRemoteDocumentIfSignedIn("financeTransactions", deleted.syncId)
    }
  }

  suspend fun saveRecurringRule(
    ruleId: Long? = null,
    title: String,
    amountCents: Long,
    txType: FinanceTxType,
    category: String,
    bucket: BudgetBucket,
    accountId: Long,
    toAccountId: Long? = null,
    frequency: RecurrenceFrequency,
    nextDueDateMillis: Long,
    active: Boolean = true,
    notes: String = "",
  ): Long {
    val cleanTitle = title.trim().take(80)
    require(cleanTitle.isNotEmpty()) { "Title is required." }
    require(amountCents > 0L) { "Amount must be greater than zero." }
    val source =
      accountDao.getAccountById(accountId) ?: throw IllegalArgumentException("Account not found.")
    val dest =
      if (txType == FinanceTxType.TRANSFER) {
        val toId = toAccountId ?: throw IllegalArgumentException("Destination account is required.")
        require(toId != accountId) { "Source and destination accounts must differ." }
        accountDao.getAccountById(toId) ?: throw IllegalArgumentException("Destination account not found.")
      } else {
        null
      }

    val normalizedBucket =
      when (txType) {
        FinanceTxType.INCOME -> BudgetBucket.INCOME
        FinanceTxType.TRANSFER ->
          if (bucket == BudgetBucket.SAVINGS) BudgetBucket.SAVINGS else BudgetBucket.TRANSFER
        FinanceTxType.EXPENSE ->
          if (bucket in BudgetBucket.ruleBuckets) bucket else BudgetBucket.WANTS
      }
    val cleanCategory = category.trim().take(60).ifBlank { "Other" }
    val now = System.currentTimeMillis()

    val savedId =
      if (ruleId == null) {
        recurringDao.insertRecurring(
          RecurringTransactionEntity(
            syncId = UUID.randomUUID().toString(),
            title = cleanTitle,
            amountCents = amountCents,
            txType = txType.name,
            category = cleanCategory,
            bucket = normalizedBucket.name,
            accountId = source.id,
            accountSyncId = source.syncId,
            toAccountId = dest?.id,
            toAccountSyncId = dest?.syncId,
            frequency = frequency.name,
            nextDueDateMillis = nextDueDateMillis,
            active = active,
            notes = notes.trim().take(300),
            createdAt = now,
            updatedAt = now,
          )
        )
      } else {
        val existing =
          recurringDao.getRecurringById(ruleId) ?: throw IllegalArgumentException("Rule not found.")
        recurringDao.updateRecurring(
          existing.copy(
            title = cleanTitle,
            amountCents = amountCents,
            txType = txType.name,
            category = cleanCategory,
            bucket = normalizedBucket.name,
            accountId = source.id,
            accountSyncId = source.syncId,
            toAccountId = dest?.id,
            toAccountSyncId = dest?.syncId,
            frequency = frequency.name,
            nextDueDateMillis = nextDueDateMillis,
            active = active,
            notes = notes.trim().take(300),
            updatedAt = now,
          )
        )
        ruleId
      }

    if (active && nextDueDateMillis <= FinanceDateHelper.endOfDayMillis(now)) {
      processDueRecurring(now)
    }
    return savedId
  }

  suspend fun toggleRecurringActive(rule: RecurringTransactionEntity, active: Boolean) {
    recurringDao.updateRecurring(
      rule.copy(active = active, updatedAt = System.currentTimeMillis())
    )
    if (active) {
      processDueRecurring()
    }
  }

  suspend fun deleteRecurringRule(rule: RecurringTransactionEntity) {
    recurringDao.deleteRecurringById(rule.id)
    cloudRepository?.deleteRemoteDocumentIfSignedIn("financeRecurring", rule.syncId)
  }

  suspend fun loadSampleFinanceData() {
    val existingTxs = txDao.getAllTransactionsOnce()
    if (existingTxs.isNotEmpty()) {
      throw IllegalStateException("Clear existing finance records before loading sample data.")
    }
    ensureStarterAccountsSeeded()
    val accounts = accountDao.getAllAccountsOnce()
    val cash = accounts.firstOrNull { it.accountType == AccountType.CASH.name } ?: accounts.first()
    val momo = accounts.firstOrNull { it.accountType == AccountType.MOBILE_MONEY.name } ?: accounts.first()
    val bank = accounts.firstOrNull { it.accountType == AccountType.BANK.name } ?: accounts.first()
    val savingsVaultId =
      accounts.firstOrNull { it.accountType == AccountType.SAVINGS_VAULT.name }?.id
        ?: upsertAccount(
          name = "Emergency Vault",
          accountType = AccountType.SAVINGS_VAULT,
          balanceCents = 0L,
        )

    val now = System.currentTimeMillis()
    val monthKey = FinanceDateHelper.monthKeyFromMillis(now)
    saveMonthlyBudget(
      monthKey = monthKey,
      monthlyIncomeCents = 1_500_000L, // 15,000.00
      needsPercent = 50,
      wantsPercent = 30,
      savingsPercent = 20,
    )

    fun daysAgo(days: Int): Long {
      val cal = Calendar.getInstance().apply {
        timeInMillis = now
        add(Calendar.DAY_OF_YEAR, -days)
      }
      return cal.timeInMillis
    }

    // Seed current month realistic transactions
    logTransaction(
      amountCents = 1_500_000L,
      dateMillis = daysAgo(12),
      txType = FinanceTxType.INCOME,
      category = "Salary",
      bucket = BudgetBucket.INCOME,
      accountId = bank.id,
      notes = "Monthly net paycheck",
    )
    logTransaction(
      amountCents = 420_000L,
      dateMillis = daysAgo(10),
      txType = FinanceTxType.EXPENSE,
      category = "Rent & Housing",
      bucket = BudgetBucket.NEEDS,
      accountId = bank.id,
      notes = "Apartment rent",
    )
    logTransaction(
      amountCents = 185_000L,
      dateMillis = daysAgo(7),
      txType = FinanceTxType.EXPENSE,
      category = "Groceries",
      bucket = BudgetBucket.NEEDS,
      accountId = momo.id,
      notes = "Fresh produce & staples",
    )
    logTransaction(
      amountCents = 65_000L,
      dateMillis = daysAgo(5),
      txType = FinanceTxType.EXPENSE,
      category = "Utilities & Bills",
      bucket = BudgetBucket.NEEDS,
      accountId = momo.id,
      notes = "Power & fiber internet",
    )
    logTransaction(
      amountCents = 92_000L,
      dateMillis = daysAgo(4),
      txType = FinanceTxType.EXPENSE,
      category = "Dining Out",
      bucket = BudgetBucket.WANTS,
      accountId = cash.id,
      notes = "Weekend dinner",
    )
    logTransaction(
      amountCents = 45_000L,
      dateMillis = daysAgo(3),
      txType = FinanceTxType.EXPENSE,
      category = "Subscriptions",
      bucket = BudgetBucket.WANTS,
      accountId = bank.id,
      notes = "Music & cloud plans",
    )
    logTransaction(
      amountCents = 250_000L,
      dateMillis = daysAgo(2),
      txType = FinanceTxType.TRANSFER,
      category = "Savings Deposit",
      bucket = BudgetBucket.SAVINGS,
      accountId = bank.id,
      toAccountId = savingsVaultId,
      notes = "Monthly emergency fund transfer",
    )

    // Seed 2 prior months so the Cash Flow trend chart immediately tells a story
    logTransaction(
      amountCents = 1_420_000L,
      dateMillis = daysAgo(40),
      txType = FinanceTxType.INCOME,
      category = "Salary",
      bucket = BudgetBucket.INCOME,
      accountId = bank.id,
      notes = "Prior month salary",
    )
    logTransaction(
      amountCents = 890_000L,
      dateMillis = daysAgo(36),
      txType = FinanceTxType.EXPENSE,
      category = "Rent & Housing",
      bucket = BudgetBucket.NEEDS,
      accountId = bank.id,
      notes = "Rent + utilities + market",
    )
    logTransaction(
      amountCents = 1_380_000L,
      dateMillis = daysAgo(70),
      txType = FinanceTxType.INCOME,
      category = "Salary",
      bucket = BudgetBucket.INCOME,
      accountId = bank.id,
      notes = "Two months ago salary",
    )
    logTransaction(
      amountCents = 940_000L,
      dateMillis = daysAgo(66),
      txType = FinanceTxType.EXPENSE,
      category = "Groceries",
      bucket = BudgetBucket.NEEDS,
      accountId = momo.id,
      notes = "Living expenses",
    )

    val nextMonthStart = FinanceDateHelper.advanceDueDate(daysAgo(0), RecurrenceFrequency.MONTHLY)
    saveRecurringRule(
      title = "Monthly Rent",
      amountCents = 420_000L,
      txType = FinanceTxType.EXPENSE,
      category = "Rent & Housing",
      bucket = BudgetBucket.NEEDS,
      accountId = bank.id,
      frequency = RecurrenceFrequency.MONTHLY,
      nextDueDateMillis = nextMonthStart,
      active = true,
      notes = "1st of each month",
    )
    saveRecurringRule(
      title = "Net Salary",
      amountCents = 1_500_000L,
      txType = FinanceTxType.INCOME,
      category = "Salary",
      bucket = BudgetBucket.INCOME,
      accountId = bank.id,
      frequency = RecurrenceFrequency.MONTHLY,
      nextDueDateMillis = nextMonthStart,
      active = true,
      notes = "Auto paycheck credit",
    )
  }

  suspend fun clearAllFinanceData() {
    val allTxs = txDao.getAllTransactionsOnce()
    for (tx in allTxs) {
      ReceiptPhotoStorage.deleteReceiptFile(tx.receiptPath)
    }
    ledgerTxDao.clearAllFinanceData(
      accountDao = accountDao,
      budgetDao = budgetDao,
      txDao = txDao,
      recurringDao = recurringDao,
    )
    settingsStore.markFinanceAccountsSeeded(false)
  }

  suspend fun syncWithCloud(): Result<CloudSyncSummary> {
    val cloud = cloudRepository
      ?: return Result.failure(IllegalStateException("Cloud sync is unavailable in this environment."))
    val result = cloud.syncBidirectional(db)
    result.onSuccess { summary ->
      settingsStore.updateLastSyncedAt(summary.syncedAtMillis)
    }
    return result
  }

  suspend fun setCloudSyncEnabled(enabled: Boolean) {
    settingsStore.updateCloudSyncEnabled(enabled)
  }

  fun observeRemoteTransactionCount(uid: String): Flow<Int>? =
    cloudRepository?.observeRemoteTransactionCount(uid)

  fun buildTransactionsCsv(
    transactions: List<FinanceTransactionEntity>,
    accounts: List<FinanceAccountEntity>,
    currency: CurrencyOption,
  ): String {
    val names = accounts.associate { it.id to it.name }
    return FinanceCsvExporter.exportTransactionsCsv(transactions, names, currency)
  }

  fun buildMonthlySummaryCsv(
    summary: FinanceMonthSummary,
    budget: BudgetAllocationSummary,
    accounts: List<FinanceAccountEntity>,
    cashFlowSeries: List<MonthlyCashFlowPoint>,
    currency: CurrencyOption,
  ): String =
    FinanceCsvExporter.exportMonthlySummaryCsv(
      summary = summary,
      budget = budget,
      accounts = accounts,
      cashFlowSeries = cashFlowSeries,
      currency = currency,
    )
}
