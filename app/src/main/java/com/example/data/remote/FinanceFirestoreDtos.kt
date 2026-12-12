package com.example.data.remote

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class FinanceAccountDto(
  @DocumentId val id: String = "",
  val name: String = "",
  val accountType: String = "CASH",
  val balanceCents: Long = 0L,
  val archived: Boolean = false,
  val clientUpdatedAt: Long = 0L,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
) {
  fun toCreateMap(): Map<String, Any> =
    mapOf(
      "name" to name.take(60),
      "accountType" to accountType,
      "balanceCents" to balanceCents,
      "archived" to archived,
      "clientUpdatedAt" to clientUpdatedAt.coerceAtLeast(0L),
      "createdAt" to FieldValue.serverTimestamp(),
      "updatedAt" to FieldValue.serverTimestamp(),
    )

  fun toUpdateMap(): Map<String, Any> =
    mapOf(
      "name" to name.take(60),
      "accountType" to accountType,
      "balanceCents" to balanceCents,
      "archived" to archived,
      "clientUpdatedAt" to clientUpdatedAt.coerceAtLeast(0L),
      "updatedAt" to FieldValue.serverTimestamp(),
    )
}

@Keep
@IgnoreExtraProperties
data class FinanceBudgetDto(
  @DocumentId val id: String = "",
  val monthlyIncomeCents: Long = 0L,
  val needsPercent: Int = 50,
  val wantsPercent: Int = 30,
  val savingsPercent: Int = 20,
  val clientUpdatedAt: Long = 0L,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
) {
  fun toCreateMap(): Map<String, Any> =
    mapOf(
      "monthlyIncomeCents" to monthlyIncomeCents.coerceAtLeast(0L),
      "needsPercent" to needsPercent,
      "wantsPercent" to wantsPercent,
      "savingsPercent" to savingsPercent,
      "clientUpdatedAt" to clientUpdatedAt.coerceAtLeast(0L),
      "createdAt" to FieldValue.serverTimestamp(),
      "updatedAt" to FieldValue.serverTimestamp(),
    )

  fun toUpdateMap(): Map<String, Any> =
    mapOf(
      "monthlyIncomeCents" to monthlyIncomeCents.coerceAtLeast(0L),
      "needsPercent" to needsPercent,
      "wantsPercent" to wantsPercent,
      "savingsPercent" to savingsPercent,
      "clientUpdatedAt" to clientUpdatedAt.coerceAtLeast(0L),
      "updatedAt" to FieldValue.serverTimestamp(),
    )
}

@Keep
@IgnoreExtraProperties
data class FinanceTransactionDto(
  @DocumentId val id: String = "",
  val amountCents: Long = 0L,
  val dateMillis: Long = 0L,
  val txType: String = "EXPENSE",
  val category: String = "",
  val bucket: String = "NEEDS",
  val accountSyncId: String = "",
  val toAccountSyncId: String? = null,
  val notes: String = "",
  val hasReceipt: Boolean = false,
  val recurringRuleSyncId: String? = null,
  val clientUpdatedAt: Long = 0L,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
) {
  fun toCreateMap(): Map<String, Any> =
    mapOf(
      "amountCents" to amountCents.coerceAtLeast(1L),
      "dateMillis" to dateMillis.coerceAtLeast(1L),
      "txType" to txType,
      "category" to category.take(60).ifBlank { "Other" },
      "bucket" to bucket,
      "accountSyncId" to accountSyncId,
      "toAccountSyncId" to toAccountSyncId?.takeIf { it.isNotBlank() },
      "notes" to notes.take(300),
      "hasReceipt" to hasReceipt,
      "recurringRuleSyncId" to recurringRuleSyncId?.takeIf { it.isNotBlank() },
      "clientUpdatedAt" to clientUpdatedAt.coerceAtLeast(0L),
      "createdAt" to FieldValue.serverTimestamp(),
      "updatedAt" to FieldValue.serverTimestamp(),
    ).filterValues { it != null }.mapValues { it.value!! }

  fun toUpdateMap(): Map<String, Any> =
    mapOf(
      "amountCents" to amountCents.coerceAtLeast(1L),
      "dateMillis" to dateMillis.coerceAtLeast(1L),
      "txType" to txType,
      "category" to category.take(60).ifBlank { "Other" },
      "bucket" to bucket,
      "accountSyncId" to accountSyncId,
      "toAccountSyncId" to toAccountSyncId?.takeIf { it.isNotBlank() },
      "notes" to notes.take(300),
      "hasReceipt" to hasReceipt,
      "recurringRuleSyncId" to recurringRuleSyncId?.takeIf { it.isNotBlank() },
      "clientUpdatedAt" to clientUpdatedAt.coerceAtLeast(0L),
      "updatedAt" to FieldValue.serverTimestamp(),
    ).filterValues { it != null }.mapValues { it.value!! }
}

@Keep
@IgnoreExtraProperties
data class FinanceRecurringDto(
  @DocumentId val id: String = "",
  val title: String = "",
  val amountCents: Long = 0L,
  val txType: String = "EXPENSE",
  val category: String = "",
  val bucket: String = "NEEDS",
  val accountSyncId: String = "",
  val toAccountSyncId: String? = null,
  val frequency: String = "MONTHLY",
  val nextDueDateMillis: Long = 0L,
  val lastGeneratedMillis: Long? = null,
  val active: Boolean = true,
  val notes: String = "",
  val clientUpdatedAt: Long = 0L,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
) {
  fun toCreateMap(): Map<String, Any> =
    mapOf(
      "title" to title.take(80).ifBlank { "Recurring" },
      "amountCents" to amountCents.coerceAtLeast(1L),
      "txType" to txType,
      "category" to category.take(60).ifBlank { "Other" },
      "bucket" to bucket,
      "accountSyncId" to accountSyncId,
      "toAccountSyncId" to toAccountSyncId?.takeIf { it.isNotBlank() },
      "frequency" to frequency,
      "nextDueDateMillis" to nextDueDateMillis.coerceAtLeast(1L),
      "lastGeneratedMillis" to lastGeneratedMillis?.takeIf { it > 0L },
      "active" to active,
      "notes" to notes.take(300),
      "clientUpdatedAt" to clientUpdatedAt.coerceAtLeast(0L),
      "createdAt" to FieldValue.serverTimestamp(),
      "updatedAt" to FieldValue.serverTimestamp(),
    ).filterValues { it != null }.mapValues { it.value!! }

  fun toUpdateMap(): Map<String, Any> =
    mapOf(
      "title" to title.take(80).ifBlank { "Recurring" },
      "amountCents" to amountCents.coerceAtLeast(1L),
      "txType" to txType,
      "category" to category.take(60).ifBlank { "Other" },
      "bucket" to bucket,
      "accountSyncId" to accountSyncId,
      "toAccountSyncId" to toAccountSyncId?.takeIf { it.isNotBlank() },
      "frequency" to frequency,
      "nextDueDateMillis" to nextDueDateMillis.coerceAtLeast(1L),
      "lastGeneratedMillis" to lastGeneratedMillis?.takeIf { it > 0L },
      "active" to active,
      "notes" to notes.take(300),
      "clientUpdatedAt" to clientUpdatedAt.coerceAtLeast(0L),
      "updatedAt" to FieldValue.serverTimestamp(),
    ).filterValues { it != null }.mapValues { it.value!! }
}
