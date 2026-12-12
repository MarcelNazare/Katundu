package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import java.util.UUID

@Entity(
  tableName = "finance_accounts",
  indices = [Index(value = ["syncId"], unique = true)],
)
data class FinanceAccountEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val syncId: String = UUID.randomUUID().toString(),
  val name: String,
  val accountType: String,
  val balanceCents: Long,
  val archived: Boolean = false,
  val createdAt: Long = System.currentTimeMillis(),
  val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(
  tableName = "finance_budgets",
)
data class MonthlyBudgetEntity(
  @PrimaryKey val monthKey: String,
  val monthlyIncomeCents: Long,
  val needsPercent: Int = 50,
  val wantsPercent: Int = 30,
  val savingsPercent: Int = 20,
  val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(
  tableName = "finance_transactions",
  indices = [
    Index(value = ["syncId"], unique = true),
    Index(value = ["dateMillis"]),
    Index(value = ["accountId"]),
    Index(value = ["bucket"]),
  ],
)
data class FinanceTransactionEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val syncId: String = UUID.randomUUID().toString(),
  val amountCents: Long,
  val dateMillis: Long,
  val txType: String,
  val category: String,
  val bucket: String,
  val accountId: Long,
  val accountSyncId: String,
  val toAccountId: Long? = null,
  val toAccountSyncId: String? = null,
  val notes: String = "",
  val receiptPath: String? = null,
  val recurringRuleSyncId: String? = null,
  val createdAt: Long = System.currentTimeMillis(),
  val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(
  tableName = "finance_recurring_rules",
  indices = [
    Index(value = ["syncId"], unique = true),
    Index(value = ["nextDueDateMillis"]),
  ],
)
data class RecurringTransactionEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val syncId: String = UUID.randomUUID().toString(),
  val title: String,
  val amountCents: Long,
  val txType: String,
  val category: String,
  val bucket: String,
  val accountId: Long,
  val accountSyncId: String,
  val toAccountId: Long? = null,
  val toAccountSyncId: String? = null,
  val frequency: String,
  val nextDueDateMillis: Long,
  val lastGeneratedMillis: Long? = null,
  val active: Boolean = true,
  val notes: String = "",
  val createdAt: Long = System.currentTimeMillis(),
  val updatedAt: Long = System.currentTimeMillis(),
)
