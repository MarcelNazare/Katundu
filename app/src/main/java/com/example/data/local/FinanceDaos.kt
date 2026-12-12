package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.example.domain.model.FinanceDateHelper
import com.example.domain.model.FinanceTxType
import com.example.domain.model.RecurrenceFrequency
import java.util.UUID
import kotlinx.coroutines.flow.Flow

@Dao
interface FinanceAccountDao {
  @Query("SELECT * FROM finance_accounts ORDER BY archived ASC, createdAt ASC")
  fun observeAllAccounts(): Flow<List<FinanceAccountEntity>>

  @Query("SELECT * FROM finance_accounts ORDER BY archived ASC, createdAt ASC")
  suspend fun getAllAccountsOnce(): List<FinanceAccountEntity>

  @Query("SELECT * FROM finance_accounts WHERE id = :id")
  suspend fun getAccountById(id: Long): FinanceAccountEntity?

  @Query("SELECT * FROM finance_accounts WHERE syncId = :syncId LIMIT 1")
  suspend fun getAccountBySyncId(syncId: String): FinanceAccountEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertAccount(account: FinanceAccountEntity): Long

  @Update
  suspend fun updateAccount(account: FinanceAccountEntity)

  @Query("DELETE FROM finance_accounts WHERE id = :id")
  suspend fun deleteAccountById(id: Long)

  @Query("DELETE FROM finance_accounts")
  suspend fun deleteAllAccounts()
}

@Dao
interface MonthlyBudgetDao {
  @Query("SELECT * FROM finance_budgets ORDER BY monthKey DESC")
  fun observeAllBudgets(): Flow<List<MonthlyBudgetEntity>>

  @Query("SELECT * FROM finance_budgets WHERE monthKey = :monthKey LIMIT 1")
  fun observeBudgetForMonth(monthKey: String): Flow<MonthlyBudgetEntity?>

  @Query("SELECT * FROM finance_budgets")
  suspend fun getAllBudgetsOnce(): List<MonthlyBudgetEntity>

  @Query("SELECT * FROM finance_budgets WHERE monthKey = :monthKey LIMIT 1")
  suspend fun getBudgetForMonthOnce(monthKey: String): MonthlyBudgetEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertBudget(budget: MonthlyBudgetEntity)

  @Query("DELETE FROM finance_budgets")
  suspend fun deleteAllBudgets()
}

@Dao
interface FinanceTransactionDao {
  @Query("SELECT * FROM finance_transactions ORDER BY dateMillis DESC, id DESC")
  fun observeAllTransactions(): Flow<List<FinanceTransactionEntity>>

  @Query("SELECT * FROM finance_transactions ORDER BY dateMillis DESC, id DESC")
  suspend fun getAllTransactionsOnce(): List<FinanceTransactionEntity>

  @Query("SELECT * FROM finance_transactions WHERE id = :id")
  suspend fun getTransactionById(id: Long): FinanceTransactionEntity?

  @Query("SELECT * FROM finance_transactions WHERE syncId = :syncId LIMIT 1")
  suspend fun getTransactionBySyncId(syncId: String): FinanceTransactionEntity?

  @Query(
    "SELECT COUNT(*) FROM finance_transactions WHERE recurringRuleSyncId = :ruleSyncId AND dateMillis = :dueMillis"
  )
  suspend fun countGeneratedOccurrence(ruleSyncId: String, dueMillis: Long): Int

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertTransaction(tx: FinanceTransactionEntity): Long

  @Update
  suspend fun updateTransaction(tx: FinanceTransactionEntity)

  @Query("DELETE FROM finance_transactions WHERE id = :id")
  suspend fun deleteTransactionById(id: Long)

  @Query("DELETE FROM finance_transactions")
  suspend fun deleteAllTransactions()
}

@Dao
interface RecurringTransactionDao {
  @Query("SELECT * FROM finance_recurring_rules ORDER BY active DESC, nextDueDateMillis ASC")
  fun observeAllRecurring(): Flow<List<RecurringTransactionEntity>>

  @Query("SELECT * FROM finance_recurring_rules")
  suspend fun getAllRecurringOnce(): List<RecurringTransactionEntity>

  @Query("SELECT * FROM finance_recurring_rules WHERE id = :id")
  suspend fun getRecurringById(id: Long): RecurringTransactionEntity?

  @Query("SELECT * FROM finance_recurring_rules WHERE syncId = :syncId LIMIT 1")
  suspend fun getRecurringBySyncId(syncId: String): RecurringTransactionEntity?

  @Query("SELECT * FROM finance_recurring_rules WHERE active = 1 AND nextDueDateMillis <= :cutoffMillis")
  suspend fun getDueActiveRules(cutoffMillis: Long): List<RecurringTransactionEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertRecurring(rule: RecurringTransactionEntity): Long

  @Update
  suspend fun updateRecurring(rule: RecurringTransactionEntity)

  @Query("DELETE FROM finance_recurring_rules WHERE id = :id")
  suspend fun deleteRecurringById(id: Long)

  @Query("DELETE FROM finance_recurring_rules")
  suspend fun deleteAllRecurring()
}

@Dao
interface FinanceLedgerTransactionDao {
  @Transaction
  suspend fun recordFinanceTransaction(
    accountDao: FinanceAccountDao,
    txDao: FinanceTransactionDao,
    tx: FinanceTransactionEntity,
  ): Long {
    require(tx.amountCents > 0L) { "Amount must be greater than zero." }
    val source =
      accountDao.getAccountById(tx.accountId)
        ?: throw IllegalArgumentException("Selected account does not exist.")
    val txType = FinanceTxType.fromName(tx.txType)
    val now = System.currentTimeMillis()

    val dest =
      if (txType == FinanceTxType.TRANSFER) {
        val toId = tx.toAccountId ?: throw IllegalArgumentException("Select a destination account for transfer.")
        if (toId == source.id) throw IllegalArgumentException("Source and destination accounts must differ.")
        accountDao.getAccountById(toId) ?: throw IllegalArgumentException("Destination account does not exist.")
      } else {
        null
      }

    when (txType) {
      FinanceTxType.INCOME -> {
        accountDao.updateAccount(
          source.copy(balanceCents = source.balanceCents + tx.amountCents, updatedAt = now)
        )
      }
      FinanceTxType.EXPENSE -> {
        accountDao.updateAccount(
          source.copy(balanceCents = source.balanceCents - tx.amountCents, updatedAt = now)
        )
      }
      FinanceTxType.TRANSFER -> {
        accountDao.updateAccount(
          source.copy(balanceCents = source.balanceCents - tx.amountCents, updatedAt = now)
        )
        dest?.let { d ->
          accountDao.updateAccount(
            d.copy(balanceCents = d.balanceCents + tx.amountCents, updatedAt = now)
          )
        }
      }
    }

    val normalizedTx =
      tx.copy(
        accountSyncId = source.syncId,
        toAccountId = dest?.id,
        toAccountSyncId = dest?.syncId,
        createdAt = now,
        updatedAt = now,
      )
    return txDao.insertTransaction(normalizedTx)
  }

  @Transaction
  suspend fun updateFinanceTransaction(
    accountDao: FinanceAccountDao,
    txDao: FinanceTransactionDao,
    updatedTx: FinanceTransactionEntity,
  ) {
    require(updatedTx.amountCents > 0L) { "Amount must be greater than zero." }
    val existing =
      txDao.getTransactionById(updatedTx.id)
        ?: throw IllegalArgumentException("Transaction not found.")

    // 1. Reverse existing balance effect
    applyBalanceEffect(accountDao, existing, reverse = true)

    // 2. Validate and apply new balance effect
    val source =
      accountDao.getAccountById(updatedTx.accountId)
        ?: throw IllegalArgumentException("Selected account does not exist.")
    val nextType = FinanceTxType.fromName(updatedTx.txType)
    val dest =
      if (nextType == FinanceTxType.TRANSFER) {
        val toId = updatedTx.toAccountId ?: throw IllegalArgumentException("Select a destination account.")
        if (toId == source.id) throw IllegalArgumentException("Source and destination accounts must differ.")
        accountDao.getAccountById(toId) ?: throw IllegalArgumentException("Destination account not found.")
      } else {
        null
      }

    val now = System.currentTimeMillis()
    val finalTx =
      existing.copy(
        amountCents = updatedTx.amountCents,
        dateMillis = updatedTx.dateMillis,
        txType = nextType.name,
        category = updatedTx.category.trim(),
        bucket = updatedTx.bucket,
        accountId = source.id,
        accountSyncId = source.syncId,
        toAccountId = dest?.id,
        toAccountSyncId = dest?.syncId,
        notes = updatedTx.notes.trim(),
        receiptPath = updatedTx.receiptPath,
        updatedAt = now,
      )
    applyBalanceEffect(accountDao, finalTx, reverse = false)
    txDao.updateTransaction(finalTx)
  }

  @Transaction
  suspend fun deleteFinanceTransaction(
    accountDao: FinanceAccountDao,
    txDao: FinanceTransactionDao,
    txId: Long,
  ): FinanceTransactionEntity? {
    val existing = txDao.getTransactionById(txId) ?: return null
    applyBalanceEffect(accountDao, existing, reverse = true)
    txDao.deleteTransactionById(txId)
    return existing
  }

  @Transaction
  suspend fun processDueRecurringRules(
    accountDao: FinanceAccountDao,
    txDao: FinanceTransactionDao,
    recurringDao: RecurringTransactionDao,
    nowMillis: Long,
  ): Int {
    val cutoff = FinanceDateHelper.endOfDayMillis(nowMillis)
    val dueRules = recurringDao.getDueActiveRules(cutoff)
    if (dueRules.isEmpty()) return 0

    var generatedCount = 0
    for (rule in dueRules) {
      var cursorDue = rule.nextDueDateMillis
      var lastGenerated = rule.lastGeneratedMillis
      val freq = RecurrenceFrequency.fromName(rule.frequency)
      var safetyIterations = 0

      // Catch up missed cycles up to today without duplicating already-posted dates
      while (cursorDue <= cutoff && safetyIterations < 36) {
        safetyIterations++
        val alreadyCount = txDao.countGeneratedOccurrence(rule.syncId, cursorDue)
        if (alreadyCount == 0) {
          val source = accountDao.getAccountBySyncId(rule.accountSyncId) ?: accountDao.getAccountById(rule.accountId)
          if (source != null) {
            val txType = FinanceTxType.fromName(rule.txType)
            val dest =
              if (txType == FinanceTxType.TRANSFER) {
                rule.toAccountSyncId?.let { accountDao.getAccountBySyncId(it) }
                  ?: rule.toAccountId?.let { accountDao.getAccountById(it) }
              } else {
                null
              }
            if (txType != FinanceTxType.TRANSFER || (dest != null && dest.id != source.id)) {
              val tx =
                FinanceTransactionEntity(
                  syncId = UUID.randomUUID().toString(),
                  amountCents = rule.amountCents,
                  dateMillis = cursorDue,
                  txType = txType.name,
                  category = rule.category,
                  bucket = rule.bucket,
                  accountId = source.id,
                  accountSyncId = source.syncId,
                  toAccountId = dest?.id,
                  toAccountSyncId = dest?.syncId,
                  notes =
                    if (rule.notes.isBlank()) "Auto: ${rule.title}"
                    else "${rule.title} · ${rule.notes}",
                  receiptPath = null,
                  recurringRuleSyncId = rule.syncId,
                  createdAt = nowMillis,
                  updatedAt = nowMillis,
                )
              applyBalanceEffect(accountDao, tx, reverse = false)
              txDao.insertTransaction(tx)
              lastGenerated = cursorDue
              generatedCount++
            }
          }
        }
        val nextDue = FinanceDateHelper.advanceDueDate(cursorDue, freq)
        if (nextDue <= cursorDue) break
        cursorDue = nextDue
      }

      if (cursorDue != rule.nextDueDateMillis || lastGenerated != rule.lastGeneratedMillis) {
        recurringDao.updateRecurring(
          rule.copy(
            nextDueDateMillis = cursorDue,
            lastGeneratedMillis = lastGenerated,
            updatedAt = nowMillis,
          )
        )
      }
    }
    return generatedCount
  }

  @Transaction
  suspend fun clearAllFinanceData(
    accountDao: FinanceAccountDao,
    budgetDao: MonthlyBudgetDao,
    txDao: FinanceTransactionDao,
    recurringDao: RecurringTransactionDao,
  ) {
    txDao.deleteAllTransactions()
    recurringDao.deleteAllRecurring()
    budgetDao.deleteAllBudgets()
    accountDao.deleteAllAccounts()
  }

  private suspend fun applyBalanceEffect(
    accountDao: FinanceAccountDao,
    tx: FinanceTransactionEntity,
    reverse: Boolean,
  ) {
    val factor = if (reverse) -1L else 1L
    val now = System.currentTimeMillis()
    val source = accountDao.getAccountBySyncId(tx.accountSyncId) ?: accountDao.getAccountById(tx.accountId)
    val txType = FinanceTxType.fromName(tx.txType)
    val dest =
      if (txType == FinanceTxType.TRANSFER) {
        tx.toAccountSyncId?.let { accountDao.getAccountBySyncId(it) }
          ?: tx.toAccountId?.let { accountDao.getAccountById(it) }
      } else {
        null
      }

    when (txType) {
      FinanceTxType.INCOME -> {
        source?.let {
          accountDao.updateAccount(
            it.copy(balanceCents = it.balanceCents + (tx.amountCents * factor), updatedAt = now)
          )
        }
      }
      FinanceTxType.EXPENSE -> {
        source?.let {
          accountDao.updateAccount(
            it.copy(balanceCents = it.balanceCents - (tx.amountCents * factor), updatedAt = now)
          )
        }
      }
      FinanceTxType.TRANSFER -> {
        source?.let {
          accountDao.updateAccount(
            it.copy(balanceCents = it.balanceCents - (tx.amountCents * factor), updatedAt = now)
          )
        }
        dest?.let {
          accountDao.updateAccount(
            it.copy(balanceCents = it.balanceCents + (tx.amountCents * factor), updatedAt = now)
          )
        }
      }
    }
  }
}
